package ru.privatenull.pnauth.command;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.commands.CommandRegistration;
import org.pnfolder.pnlibrary.api.commands.definition.CommandBuilder;
import org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition;
import org.pnfolder.pnlibrary.api.commands.definition.CommandNode;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.message.AuthMessages;

import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.UUID;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthCommandsTest {
    @Test
    void registersAliasesAndPermissionNodesThroughTheProvidedModuleAndReleasesThemOnReload() throws Exception {
        List<CommandDefinition> definitions = new ArrayList<>();
        AtomicInteger closed = new AtomicInteger();
        ModuleContext module = (ModuleContext) Proxy.newProxyInstance(
                ModuleContext.class.getClassLoader(),
                new Class<?>[]{ModuleContext.class},
                (proxy, method, args) -> {
                    if (!"registerCommand".equals(method.getName())) {
                        throw new IllegalStateException("Unexpected method: " + method.getName());
                    }
                    @SuppressWarnings("unchecked")
                    Consumer<CommandBuilder> builder = (Consumer<CommandBuilder>) args[1];
                    CommandDefinition definition = CommandDefinition.command((String) args[0], builder);
                    definitions.add(definition);
                    return Proxy.newProxyInstance(
                            CommandRegistration.class.getClassLoader(),
                            new Class<?>[]{CommandRegistration.class},
                            (regProxy, operation, regArgs) -> switch (operation.getName()) {
                                case "getCommand" -> definition;
                                case "close" -> {
                                    closed.incrementAndGet();
                                    yield null;
                                }
                                case "isClosed" -> false;
                                default -> null;
                            }
                    );
                }
        );
        AuthApi api = (AuthApi) Proxy.newProxyInstance(
                AuthApi.class.getClassLoader(),
                new Class<?>[]{AuthApi.class},
                (proxy, method, args) -> null
        );
        AuthCommands registrations = new AuthCommands(
                module,
                new AuthCommandService(api, AuthMessages.load("en")),
                AuthMessages.load("en"),
                () -> "reloaded"
        );
        assertEquals(9, definitions.size());
        assertEquals(Set.of("pnauth"), singleCommand(definitions, "auth").getAliases());
        assertEquals(Set.of("reg"), singleCommand(definitions, "register").getAliases());
        Map<String, CommandNode> nodes = new LinkedHashMap<>();
        for (CommandNode child : singleCommand(definitions, "auth").getRoot().getChildren()) {
            nodes.put(child.getName(), child);
        }
        assertEquals("pnauth.admin.reload", nodes.get("reload").getPermission());
        assertEquals("pnauth.admin.commands.forcelogin", nodes.get("forcelogin").getPermission());
        assertEquals("pnauth.admin.commands.changepassword", nodes.get("changepassword").getPermission());
        assertEquals("pnauth.admin.commands.info", nodes.get("info").getPermission());
        assertEquals("pnauth.admin.commands.ip", nodes.get("ip").getPermission());
        assertEquals("pnauth.admin.commands.backup", nodes.get("backup").getPermission());
        assertEquals("pnauth.admin.commands.alerts", nodes.get("alerts").getPermission());
        assertEquals("pnauth.admin.commands.unlock", nodes.get("unlock").getPermission());
        assertEquals("pnauth.admin.commands.config", nodes.get("config").getPermission());
        registrations.close();
        assertEquals(definitions.size(), closed.get());
    }

    @Test
    void adminCommandsWaitForLogin() {
        AuthApi api = (AuthApi) Proxy.newProxyInstance(
                AuthApi.class.getClassLoader(),
                new Class<?>[]{AuthApi.class},
                (proxy, method, args) -> "isAuthenticated".equals(method.getName()) ? Boolean.FALSE : null
        );
        AuthMessages messages = AuthMessages.load("en");
        AuthCommandService service = new AuthCommandService(api, messages);
        for (String command : List.of("forcelogin", "changepassword", "unregister", "backup", "migrate")) {
            assertEquals(List.of(messages.text("result.not_authenticated")),
                    service.execute(new AuthCommandRequest(UUID.randomUUID(), "Admin", "auth",
                            List.of(command, "Admin"), permission -> true)).toCompletableFuture().join());
        }
    }

    @Test
    void findsAccountsByIpAndMakesBackupsFromConsole(@TempDir Path dir) throws Exception {
        AuthApi api = (AuthApi) Proxy.newProxyInstance(
                AuthApi.class.getClassLoader(),
                new Class<?>[]{AuthApi.class},
                (proxy, method, args) -> "isAuthenticated".equals(method.getName()) ? Boolean.TRUE : null
        );
        AuthMessages messages = AuthMessages.load("en");
        AuthCommandService service = new AuthCommandService(api, messages);
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            repository.create(new AuthRecord(UUID.randomUUID(), "steve", "Steve", new PasswordHash("s", "h", 1),
                    1000L, null, false, "1.1.1.1", "1.1.1.1", null, DialogPreference.AUTO));
            repository.create(new AuthRecord(UUID.randomUUID(), "alex", "Alex", new PasswordHash("s", "h", 1),
                    1000L, null, false, "2.2.2.2", "1.1.1.1", null, DialogPreference.AUTO));
            service.admin(repository, new AuthBackupService(repository, dir.resolve("backups"), null, Runnable::run),
                    Runnable::run);

            List<String> denied = run(service, permission -> false, "ip", "1.1.1.1");
            assertEquals(List.of(messages.text("no-permission")), denied);

            String byIp = String.join(" | ", run(service, permission -> true, "ip", "1.1.1.1"));
            assertTrue(byIp.contains("Steve") && byIp.contains("Alex"), byIp);
            String byName = String.join(" | ", run(service, permission -> true, "ip", "Alex"));
            assertEquals(byIp, byName);

            run(service, permission -> true, "backup");
            String list = String.join(" | ", run(service, permission -> true, "backup", "list"));
            assertTrue(list.contains("pnauth-"), list);

            assertEquals(List.of(messages.text("only-player")), run(service, permission -> true, "alerts"));
            UUID admin = UUID.randomUUID();
            assertEquals(List.of(messages.text("admin.alts.off")), runAs(service, admin, "alerts"));
            assertEquals(List.of(messages.text("admin.alts.on")), runAs(service, admin, "alerts"));
        }
    }

    @Test
    void configListsEveryFileAndMarksMissing(@TempDir Path dir) throws Exception {
        AuthApi api = (AuthApi) Proxy.newProxyInstance(
                AuthApi.class.getClassLoader(),
                new Class<?>[]{AuthApi.class},
                (proxy, method, args) -> "isAuthenticated".equals(method.getName()) ? Boolean.TRUE : null
        );
        AuthMessages messages = AuthMessages.load("en");
        AuthCommandService service = new AuthCommandService(api, messages);
        service.configFolder(dir);
        java.nio.file.Files.writeString(dir.resolve("config.yml"), "locale: en\n");

        assertEquals(List.of(messages.text("no-permission")), run(service, permission -> false, "config"));
        List<String> lines = run(service, permission -> true, "config");
        String all = String.join(" | ", lines);
        assertTrue(all.contains("config.yml") && all.contains("texts/login.yml") && all.contains("texts/discord.yml") && all.contains("limbo.yml"), all);
        assertTrue(!all.contains("paper.yml"), "paper.yml не показывается, пока его нет");
        assertEquals(messages.text("admin.files.line", Map.of("file", "config.yml",
                "description", ru.privatenull.pnauth.config.ConfigLayout.FILES.get(0).description())), lines.get(1));
        assertTrue(lines.get(2).equals(messages.text("admin.files.missing", Map.of("file", "database.yml",
                "description", ru.privatenull.pnauth.config.ConfigLayout.FILES.get(1).description()))), lines.get(2));

        java.nio.file.Files.writeString(dir.resolve("paper.yml"), "");
        assertTrue(String.join(" | ", run(service, permission -> true, "config")).contains("paper.yml"));
    }

    @Test
    void unlockReportsWhatWasLifted() throws Exception {
        AuthApi api = (AuthApi) Proxy.newProxyInstance(
                AuthApi.class.getClassLoader(),
                new Class<?>[]{AuthApi.class},
                (proxy, method, args) -> "unlock".equals(method.getName())
                    ? java.util.concurrent.CompletableFuture.completedFuture("Steve".equals(args[0])
                        ? new ru.privatenull.pnauth.api.AccessBlocks(4, 0, 30)
                        : ru.privatenull.pnauth.api.AccessBlocks.NONE)
                    : null
        );
        AuthMessages messages = AuthMessages.load("en");
        AuthCommandService service = new AuthCommandService(api, messages);
        assertEquals(List.of(messages.text("admin.commands.unlock")), run(service, permission -> true, "unlock"));
        assertEquals(List.of(messages.text("no-permission")), run(service, permission -> false, "unlock", "Steve"));
        String lifted = run(service, permission -> true, "unlock", "Steve").get(0);
        assertTrue(lifted.contains("rejoin 4 s") && lifted.contains("IP 30 s") && !lifted.contains("login"), lifted);
        assertEquals(List.of(messages.text("admin.unlock.nothing", java.util.Map.of("target", "Alex"))),
                run(service, permission -> true, "unlock", "Alex"));
    }

    @Test
    void commandsFollowAliasesCooldownsPermissionsAndShortcuts() throws Exception {
        AuthApi api = (AuthApi) Proxy.newProxyInstance(
                AuthApi.class.getClassLoader(),
                new Class<?>[]{AuthApi.class},
                (proxy, method, args) -> java.util.concurrent.CompletionStage.class.isAssignableFrom(method.getReturnType())
                    ? java.util.concurrent.CompletableFuture.completedFuture(ru.privatenull.pnauth.api.AuthResult.SUCCESS)
                    : method.getReturnType() == boolean.class ? Boolean.FALSE : null
        );
        AuthMessages messages = AuthMessages.load("en");
        Map<String, ru.privatenull.pnauth.config.settings.CommandSettings.Command> commands = new LinkedHashMap<>();
        commands.put("logout", new ru.privatenull.pnauth.config.settings.CommandSettings.Command(true, List.of("leave"),
            java.time.Duration.ofSeconds(10), ""));
        commands.put("unregister", new ru.privatenull.pnauth.config.settings.CommandSettings.Command(true, List.of(),
            java.time.Duration.ZERO, "server.unregister"));
        commands.put("status", new ru.privatenull.pnauth.config.settings.CommandSettings.Command(false, List.of(),
            java.time.Duration.ZERO, ""));
        ru.privatenull.pnauth.config.settings.CommandSettings settings = new ru.privatenull.pnauth.config.settings.CommandSettings(
            commands, Map.of("bye", "logout", "login", "status", "web", "server web"));
        AuthCommandService service = new AuthCommandService(api, messages).commands(settings);

        List<String> names = service.definitions().stream().map(CommandDefinition::getName).toList();
        assertTrue(names.contains("bye") && names.contains("register") && !names.contains("status"), names.toString());
        assertTrue(!names.contains("web"), "shortcuts only lead to pnAuth commands");
        assertEquals(Set.of("leave"), Set.copyOf(singleCommand(service.definitions(), "logout").getAliases()));
        assertEquals(1, names.stream().filter("login"::equals).count(), "a shortcut never hides a command");

        UUID player = UUID.randomUUID();
        List<String> first = player(service, player, "leave");
        assertTrue(!first.get(0).contains("Not so fast"), first.toString());
        String second = player(service, player, "bye").get(0);
        assertTrue(second.contains("Not so fast") && second.contains("10 sec"), second);
        assertTrue(!player(service, UUID.randomUUID(), "logout").get(0).contains("Not so fast"), "cooldown is per player");
        assertEquals(List.of(messages.text("no-permission")), player(service, player, "unregister", "pass"));
    }

    private static List<String> player(AuthCommandService service, UUID player, String command, String... args)
            throws Exception {
        return service.execute(new AuthCommandRequest(player, "Steve", command, List.of(args), permission -> false))
                .toCompletableFuture().get();
    }

    private static List<String> run(AuthCommandService service, java.util.function.Predicate<String> permissions,
                                    String... args) throws Exception {
        return service.execute(new AuthCommandRequest(null, "CONSOLE", "pnauth", List.of(args), permissions))
                .toCompletableFuture().get();
    }

    private static List<String> runAs(AuthCommandService service, UUID player, String... args) throws Exception {
        return service.execute(new AuthCommandRequest(player, "Admin", "pnauth", List.of(args), permission -> true))
                .toCompletableFuture().get();
    }

    private static CommandDefinition singleCommand(List<CommandDefinition> definitions, String name) {
        List<CommandDefinition> matches = definitions.stream()
                .filter(definition -> name.equals(definition.getName()))
                .toList();
        if (matches.size() != 1) {
            throw new IllegalStateException("Expected 1 command named " + name + ", found " + matches.size());
        }
        return matches.get(0);
    }
}
