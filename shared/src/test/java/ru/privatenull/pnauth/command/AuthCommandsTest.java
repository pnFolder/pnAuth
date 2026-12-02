package ru.privatenull.pnauth.command;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.commands.CommandRegistration;
import org.pnfolder.pnlibrary.api.commands.definition.CommandBuilder;
import org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition;
import org.pnfolder.pnlibrary.api.commands.definition.CommandNode;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.message.AuthMessages;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        assertEquals(8, definitions.size());
        assertEquals(Set.of("pnauth"), singleCommand(definitions, "auth").getAliases());
        assertEquals(Set.of("reg"), singleCommand(definitions, "register").getAliases());
        Map<String, CommandNode> nodes = new LinkedHashMap<>();
        for (CommandNode child : singleCommand(definitions, "auth").getRoot().getChildren()) {
            nodes.put(child.getName(), child);
        }
        assertEquals("pnauth.admin.reload", nodes.get("reload").getPermission());
        assertEquals("pnauth.admin.commands.forcelogin", nodes.get("forcelogin").getPermission());
        assertEquals("pnauth.admin.commands.changepassword", nodes.get("changepassword").getPermission());
        registrations.close();
        assertEquals(definitions.size(), closed.get());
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
