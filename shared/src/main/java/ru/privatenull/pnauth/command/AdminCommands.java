package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.limbo.LimboDownloads;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.flow.OnlinePresence;
import ru.privatenull.pnauth.message.Message;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.message.AuthMessages;

/** Разбор /auth <команда> администратора: права и выбор исполнителя. */
final class AdminCommands {
    private static final Set<String> NAMES = Set.of(
        "unregister", "unreg", "changepassword", "changepass", "forcelogin", "forceregister", "forcereg", "forcepremium",
        "premium", "register", "broadcast", "migrate", "info", "ip", "alerts", "figures", "bar", "unlink", "unlock", "freeze",
        "unfreeze", "limbo", "config", "backup", "backups", "scout", "presence", "release", "history", "sessionreset",
        "forcelink", "downloads");

    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final AccountAdminCommands accountCommands;
    private final ServerAdminCommands serverCommands;
    private final PresenceCommand presenceCommand = new PresenceCommand();
    private final AuditCommands auditCommands;

    AdminCommands(CommandSupport support, AccountAdminCommands accountCommands, ServerAdminCommands serverCommands,
                  AuditCommands auditCommands) {
        this.auditCommands = auditCommands;
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.accountCommands = accountCommands;
        this.serverCommands = serverCommands;
    }

    void presence(OnlinePresence value) {
        presenceCommand.presence(value);
    }

    static boolean handles(String command) {
        return NAMES.contains(command);
    }

    /** Консоль ({@code null}) может всегда, игрок — только после входа. */
    boolean allowed(UUID player) {
        return player == null || api.isAuthenticated(player);
    }

    CompletionStage<List<String>> run(AuthCommandRequest request, String command, List<String> args) {
        String permissionSuffix = switch (command) {
            case "unregister", "unreg" -> "unregister";
            case "changepassword", "changepass" -> "changepassword";
            case "forcelogin" -> "forcelogin";
            case "forceregister", "forcereg", "register" -> "forceregister";
            case "forcepremium", "premium" -> "forcepremium";
            case "backups" -> "backup";
            default -> command;
        };
        String permission = "pnauth.admin.commands." + permissionSuffix;
        if (!request.hasPermission(permission)) {
            return completed(Config.TEXTS.COMMANDS.NO_PERMISSION.text());
        }
        // Права достаются по нику: на пиратском сервере зайти под ником админа может кто угодно.
        if (!allowed(request.uniqueId())) {
            return completed(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text());
        }
        return switch (command) {
            case "info" -> args.size() == 1 ? accountCommands.info(args.get(0)) : usage(Config.TEXTS.ADMIN.ADMIN.COMMANDS.INFO);
            case "ip" -> args.size() == 1 || args.size() == 2
                ? accountCommands.ip(args.get(0), args.size() == 2 ? AuditCommands.page(args.get(1)) : 1)
                : usage(Config.TEXTS.ADMIN.ADMIN.COMMANDS.IP);
            case "history" -> auditCommands.history(args);
            case "sessionreset" -> auditCommands.sessionReset(args);
            case "forcelink" -> auditCommands.forceLink(args);
            case "unlink" -> accountCommands.adminUnlink(args);
            case "unlock" -> accountCommands.unlock(args);
            case "alerts" -> accountCommands.alerts(request);
            case "freeze", "unfreeze" -> accountCommands.freeze(command, args);
            case "backup", "backups" -> serverCommands.backup(args);
            case "config" -> serverCommands.configFiles();
            case "limbo" -> serverCommands.limbo(args);
            case "downloads" -> completed(LimboDownloads.report());
            case "broadcast" -> serverCommands.broadcast(args);
            case "migrate" -> serverCommands.migrate(args);
            case "scout" -> serverCommands.scout(request, args);
            case "presence", "release" -> presenceCommand.run(command, args);
            case "bar" -> completed(messages.steps().barPreview().stream()
                .map(line -> messages.text(Message.of(line))).toList());
            case "figures" -> completed(messages.steps().figures(args.isEmpty() ? null : args.get(0)));
            case "unregister", "unreg" -> unregister(args);
            case "changepassword", "changepass" -> changePassword(args);
            case "forcelogin" -> forceLogin(args);
            case "forcepremium", "premium" -> forcePremium(args);
            case "forceregister", "forcereg", "register" -> forceRegister(args);
            default -> completed(Config.TEXTS.COMMANDS.HELP.lines());
        };
    }

    private CompletionStage<List<String>> usage(Message usage) {
        return completed(messages.text(usage));
    }

    private CompletionStage<List<String>> unregister(List<String> args) {
        if (args.size() != 1) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.UNREGISTER.text());
        }
        String username = args.get(0);
        return api.unregister(username).thenApply(result ->
            List.of(adminResult(Config.TEXTS.ADMIN.ADMIN.UNREGISTER.SUCCESS, result, username))
        );
    }

    private CompletionStage<List<String>> changePassword(List<String> args) {
        if (args.size() != 2) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.CHANGEPASSWORD.text());
        }
        return api.adminChangePassword(args.get(0), args.get(1))
            .thenApply(result -> List.of(adminResult(Config.TEXTS.ADMIN.ADMIN.CHANGEPASSWORD.SUCCESS, result, args.get(0))));
    }

    private CompletionStage<List<String>> forceLogin(List<String> args) {
        if (args.size() != 1) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.FORCELOGIN.text());
        }
        String username = args.get(0);
        return api.forceLogin(username).thenApply(result ->
            List.of(adminResult(Config.TEXTS.ADMIN.ADMIN.FORCELOGIN.SUCCESS, result, username))
        );
    }

    private CompletionStage<List<String>> forcePremium(List<String> args) {
        if (args.size() != 1) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.FORCEPREMIUM.text());
        }
        return api.togglePremium(args.get(0))
            .thenApply(result -> List.of(adminResult(Config.TEXTS.ADMIN.ADMIN.FORCEPREMIUM.SUCCESS, result, args.get(0))));
    }

    private CompletionStage<List<String>> forceRegister(List<String> args) {
        if (args.size() != 2) {
            return completed(Config.TEXTS.ADMIN.ADMIN.COMMANDS.FORCEREGISTER.text());
        }
        return api.forceRegister(args.get(0), args.get(1))
            .thenApply(result -> List.of(adminResult(Config.TEXTS.ADMIN.ADMIN.FORCEREGISTER.SUCCESS, result, args.get(0))));
    }

    private String adminResult(Message success, AuthResult result, String player) {
        if (result == AuthResult.SUCCESS) {
            return messages.text(success, Map.of("player", player));
        }
        if (result == AuthResult.PLAYER_NOT_FOUND) {
            return Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND.text();
        }
        return support.resultMessage(result);
    }
}
