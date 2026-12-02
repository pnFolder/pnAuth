package ru.privatenull.pnauth.command;

import net.kyori.adventure.identity.Identity;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.commands.CommandContext;
import org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.event.BroadcastRequestedEvent;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.storage.AuthMigrationService;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

/** Platform-independent command implementation used by both proxy adapters. */
public class AuthCommandService implements AutoCloseable {
    private static final List<String> ADMIN_SUBCOMMANDS = List.of(
        "reload",
        "unregister",
        "changepassword",
        "forcelogin",
        "forceregister",
        "forcepremium",
        "broadcast",
        "migrate"
    );

    private final AuthApi api;
    private final AuthMessages messages;
    private final AuthMigrationService migration;
    private final FeatureSettings features;
    private final AuthPlatformEventAdapter platformEvents;

    public AuthCommandService(AuthApi api, AuthMessages messages) {
        this(api, messages, AuthPlatformBridge.NONE, null, FeatureSettings.defaults());
    }

    public AuthCommandService(AuthApi api, AuthMessages messages, AuthPlatformBridge actions) {
        this(api, messages, actions, null, FeatureSettings.defaults());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration
    ) {
        this(api, messages, actions, migration, FeatureSettings.defaults());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration,
        FeatureSettings features
    ) {
        this.api = api;
        this.messages = messages;
        this.migration = migration;
        this.features = features != null ? features : FeatureSettings.defaults();
        this.platformEvents = (actions == null || actions == AuthPlatformBridge.NONE)
            ? null
            : new AuthPlatformEventAdapter(api.events(), actions);
    }

    public List<CommandDefinition> definitions() {
        return List.of(
            CommandDefinition.command("auth", builder -> builder.aliases("pnauth")),
            CommandDefinition.command("register", builder -> builder.aliases("reg")),
            CommandDefinition.command("login", builder -> builder.aliases("l")),
            CommandDefinition.command("logout", builder -> {
            }),
            CommandDefinition.command("changepassword", builder -> builder.aliases("changepass")),
            CommandDefinition.command("totp", builder -> builder.aliases("2fa")),
            CommandDefinition.command("unregister", builder -> builder.aliases("unreg")),
            CommandDefinition.command("status", builder -> {
            })
        );
    }

    public List<CommandDefinition> commands() {
        return definitions();
    }

    public CompletionStage<List<String>> execute(CommandContext context) {
        return execute(
            new AuthCommandRequest(
                context.getSender().get(Identity.UUID).orElse(null),
                AudienceExtensions.name(context.getSender()),
                context.getInvokedAlias(),
                context.getArguments(),
                permission -> AudienceExtensions.hasPermission(context.getSender(), permission)
            )
        );
    }

    public CompletionStage<List<String>> execute(AuthCommandRequest request) {
        String command = normalize(request.command());
        List<String> args = request.arguments();
        boolean adminRoot = "auth".equals(command) || "pnauth".equals(command);
        if (adminRoot) {
            if (args.isEmpty()) {
                return completed(request.isPlayer() ? help() : adminHelp(request));
            }
            command = normalize(args.get(0));
            args = args.subList(1, args.size());
        }

        if (adminRoot && isAdminCommand(command)) {
            return executeAdmin(request, command, args);
        }
        if (!request.isPlayer()) {
            return completed(messages.text("only-player"));
        }

        UUID uniqueId = request.uniqueId();
        String username = request.username() != null ? request.username() : "";
        String executedCommand = command;
        CompletionStage<AuthResult> operation;
        switch (command) {
            case "register", "reg" -> {
                int expectedArguments = features.repeatPasswordWhenRegister() ? 2 : 1;
                if (args.size() != expectedArguments) {
                    return completed(
                        messages.text(
                            features.repeatPasswordWhenRegister() ? "usage.register" : "usage.register-single"
                        )
                    );
                }
                operation = api.register(
                    uniqueId,
                    username,
                    args.get(0),
                    features.repeatPasswordWhenRegister() ? args.get(1) : args.get(0)
                );
            }
            case "login", "l" -> {
                if (args.size() != 1) {
                    return completed(messages.text("usage.login"));
                }
                operation = api.login(uniqueId, args.get(0));
            }
            case "logout" -> {
                if (!args.isEmpty()) {
                    return completed(messages.text("usage.logout"));
                }
                operation = api.logout(uniqueId);
            }
            case "changepassword", "changepass" -> {
                if (args.size() != 2) {
                    return completed(messages.text("usage.changepassword"));
                }
                operation = api.changePassword(uniqueId, args.get(0), args.get(1));
            }
            case "unregister", "unreg" -> {
                if (args.size() != 1) {
                    return completed(messages.text("usage.unregister"));
                }
                operation = api.unregister(uniqueId, args.get(0));
            }
            case "premium" -> {
                return completed(messages.text("no-permission"));
            }
            case "ui", "dialogs" -> {
                if (args.size() != 1) {
                    return completed(messages.text("usage.ui"));
                }
                DialogPreference preference = switch (normalize(args.get(0))) {
                    case "auto" -> DialogPreference.AUTO;
                    case "on", "enable", "enabled" -> DialogPreference.ENABLED;
                    case "off", "disable", "disabled", "command", "commands" -> DialogPreference.DISABLED;
                    default -> null;
                };
                if (preference == null) {
                    return completed(messages.text("usage.ui"));
                }
                operation = api.setDialogPreference(uniqueId, preference);
            }
            case "totp", "2fa" -> {
                if (args.isEmpty()) {
                    return completed(messages.text("usage.totp"));
                }
                String action = normalize(args.get(0));
                if ("enable".equals(action)) {
                    if (args.size() != 2) {
                        return completed(messages.text("usage.totp"));
                    }
                    String password = args.get(1);
                    return api.beginTotpSetup(uniqueId, password, features.totpIssuer())
                        .thenApply(this::totpSetupMessages)
                        .exceptionally(error -> {
                            Throwable cause = (error instanceof CompletionException) ? error.getCause() : error;
                            if (cause instanceof AuthOperationRejectedException rejected) {
                                return List.of(resultMessage(rejected.result()));
                            }
                            logFailure("totp", error);
                            return List.of(messages.text("operation-error"));
                        });
                }
                if ("verify".equals(action) && args.size() == 2) {
                    operation = api.verifyTotp(uniqueId, args.get(1));
                } else if ("disable".equals(action) && args.size() == 3) {
                    operation = api.disableTotp(uniqueId, args.get(1), args.get(2));
                } else {
                    return completed(messages.text("usage.totp"));
                }
            }
            case "status" -> {
                if (!args.isEmpty()) {
                    return completed(messages.text("usage.status"));
                }
                return completed(statusMessage(api.status(uniqueId)));
            }
            default -> {
                return completed(help());
            }
        }

        return operation.handle((result, error) -> {
            if (error != null) {
                logFailure(executedCommand, error);
                return List.of(messages.text("operation-error"));
            }
            if (result == AuthResult.SUCCESS && api.isAuthenticated(uniqueId)) {
                return List.of(messages.text("auth.success"));
            }
            return List.of(resultMessage(result));
        });
    }

    public List<String> suggest(CommandContext context) {
        return suggest(context.getInvokedAlias(), context.getArguments());
    }

    public List<String> suggest(String command, List<String> arguments) {
        String normalized = normalize(command);
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.isEmpty()) {
            return ADMIN_SUBCOMMANDS;
        }
        if ("auth".equals(normalized) || "pnauth".equals(normalized)) {
            String prefix = arguments.isEmpty() ? "" : normalize(arguments.get(arguments.size() - 1));
            return ADMIN_SUBCOMMANDS.stream()
                .filter(entry -> entry.startsWith(prefix))
                .toList();
        }
        return List.of();
    }

    public String prompt(AuthStatus status) {
        return messages.prompt(status);
    }

    private String resultMessage(AuthResult result) {
        return messages.text("result." + result.name().toLowerCase(Locale.ROOT));
    }

    private String statusMessage(AuthStatus status) {
        return messages.text("status." + status.name().toLowerCase(Locale.ROOT));
    }

    private List<String> help() {
        return messages.lines("help");
    }

    private List<String> totpSetupMessages(TotpSetup setup) {
        return List.of(
            messages.text("totp.secret", Map.of("secret", setup.secret())),
            messages.text("totp.uri", Map.of("uri", setup.provisioningUri())),
            messages.text("totp.recovery", Map.of("codes", String.join(", ", setup.recoveryCodes()))),
            messages.text("totp.confirm")
        );
    }

    private CompletionStage<List<String>> executeAdmin(AuthCommandRequest request, String command, List<String> args) {
        String permissionSuffix = switch (command) {
            case "unregister", "unreg" -> "unregister";
            case "changepassword", "changepass" -> "changepassword";
            case "forcelogin" -> "forcelogin";
            case "forceregister", "forcereg", "register" -> "forceregister";
            case "forcepremium", "premium" -> "forcepremium";
            default -> command;
        };
        String permission = "pnauth.admin.commands." + permissionSuffix;
        if (!request.hasPermission(permission)) {
            return completed(messages.text("no-permission"));
        }
        if ("broadcast".equals(command)) {
            if (args.isEmpty()) {
                return completed(messages.text("admin.commands.broadcast"));
            }
            api.events().callEvent(new BroadcastRequestedEvent(String.join(" ", args)));
            return completed(messages.text("admin.broadcast.success"));
        }
        if ("unregister".equals(command) || "unreg".equals(command)) {
            if (args.size() != 1) {
                return completed(messages.text("admin.commands.unregister"));
            }
            String username = args.get(0);
            return api.unregister(username).thenApply(result ->
                List.of(adminResult("unregister", result, username))
            );
        }
        if ("changepassword".equals(command) || "changepass".equals(command)) {
            if (args.size() != 2) {
                return completed(messages.text("admin.commands.changepassword"));
            }
            return api.adminChangePassword(args.get(0), args.get(1))
                .thenApply(result -> List.of(adminResult("changepassword", result, args.get(0))));
        }
        if ("forcelogin".equals(command)) {
            if (args.size() != 1) {
                return completed(messages.text("admin.commands.forcelogin"));
            }
            String username = args.get(0);
            return api.forceLogin(username).thenApply(result ->
                List.of(adminResult("forcelogin", result, username))
            );
        }
        if ("forcepremium".equals(command) || "premium".equals(command)) {
            if (args.size() != 1) {
                return completed(messages.text("admin.commands.forcepremium"));
            }
            return api.togglePremium(args.get(0))
                .thenApply(result -> List.of(adminResult("forcepremium", result, args.get(0))));
        }
        if ("forceregister".equals(command) || "forcereg".equals(command) || "register".equals(command)) {
            if (args.size() != 2) {
                return completed(messages.text("admin.commands.forceregister"));
            }
            return api.forceRegister(args.get(0), args.get(1))
                .thenApply(result -> List.of(adminResult("forceregister", result, args.get(0))));
        }
        if ("migrate".equals(command)) {
            if (migration == null || args.size() < 2) {
                return completed(messages.text("admin.commands.migrate"));
            }
            try {
                AuthMigrationService.Source source = AuthMigrationService.Source.valueOf(args.get(0).toUpperCase(Locale.ROOT));
                String user = args.size() > 2 ? args.get(2) : "";
                String password = args.size() > 3 ? args.get(3) : "";
                return migration.migrate(source, args.get(1), user, password)
                    .thenApply(count -> List.of(messages.text("admin.migrate.success", Map.of("count", count.toString()))))
                    .exceptionally(error -> {
                        logFailure("migrate", error);
                        return List.of(messages.text("admin.migrate.error"));
                    });
            } catch (IllegalArgumentException exception) {
                return completed(messages.text("admin.migrate.error"));
            }
        }
        return completed(help());
    }

    private void logFailure(String operation, Throwable error) {
        AuthEnvironment platform = api.platform();
        if (platform != null) {
            platform.getModule().getLogger()
                .with("component", "commands")
                .with("operation", operation)
                .error("Authentication command failed", error);
        }
    }

    private boolean isAdminCommand(String command) {
        return "unregister".equals(command)
            || "unreg".equals(command)
            || "changepassword".equals(command)
            || "changepass".equals(command)
            || "forcelogin".equals(command)
            || "forceregister".equals(command)
            || "forcereg".equals(command)
            || "forcepremium".equals(command)
            || "premium".equals(command)
            || "register".equals(command)
            || "broadcast".equals(command)
            || "migrate".equals(command);
    }

    private List<String> adminHelp(AuthCommandRequest request) {
        return List.of(messages.text("admin.usage"));
    }

    private String adminResult(String command, AuthResult result, String player) {
        if (result == AuthResult.SUCCESS) {
            return messages.text("admin." + command + ".success", Map.of("player", player));
        }
        if (result == AuthResult.PLAYER_NOT_FOUND) {
            return messages.text("player-not-found");
        }
        return resultMessage(result);
    }

    private static CompletionStage<List<String>> completed(String... messages) {
        return CompletableFuture.completedFuture(List.of(messages));
    }

    private static CompletionStage<List<String>> completed(List<String> messages) {
        return CompletableFuture.completedFuture(messages);
    }

    private static String normalize(String value) {
        String normalized = value != null ? value.trim().toLowerCase(Locale.ROOT) : "";
        return normalized.startsWith("/") ? normalized.substring(1) : normalized;
    }

    @Override
    public void close() {
        if (platformEvents != null) {
            platformEvents.close();
        }
    }
}
