package ru.privatenull.pnauth.command;

import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.Messages;

/** Разбор /auth <команда> администратора: права и выбор исполнителя. */
final class AdminCommands {
    private static final Set<String> NAMES = Set.of(
        "unregister", "unreg", "changepassword", "changepass", "forcelogin", "forceregister", "forcereg", "forcepremium",
        "premium", "register", "broadcast", "migrate", "info", "ip", "alerts", "figures", "unlink", "unlock", "freeze",
        "unfreeze", "limbo", "config", "backup", "backups");

    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final AccountAdminCommands accountCommands;
    private final ServerAdminCommands serverCommands;

    AdminCommands(CommandSupport support, AccountAdminCommands accountCommands, ServerAdminCommands serverCommands) {
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.accountCommands = accountCommands;
        this.serverCommands = serverCommands;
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
            return completed(Messages.NO_PERMISSION.text());
        }
        // Права достаются по нику: на пиратском сервере зайти под ником админа может кто угодно.
        if (!allowed(request.uniqueId())) {
            return completed(Messages.RESULT.NOT_AUTHENTICATED.text());
        }
        return switch (command) {
            case "info" -> args.size() == 1 ? accountCommands.info(args.get(0)) : usage("info");
            case "ip" -> args.size() == 1 ? accountCommands.ip(args.get(0)) : usage("ip");
            case "unlink" -> accountCommands.adminUnlink(args);
            case "unlock" -> accountCommands.unlock(args);
            case "alerts" -> accountCommands.alerts(request);
            case "freeze", "unfreeze" -> accountCommands.freeze(command, args);
            case "backup", "backups" -> serverCommands.backup(args);
            case "config" -> serverCommands.configFiles();
            case "limbo" -> serverCommands.limbo(args);
            case "broadcast" -> serverCommands.broadcast(args);
            case "migrate" -> serverCommands.migrate(args);
            case "figures" -> completed(messages.steps().figures(args.isEmpty() ? null : args.get(0)));
            case "unregister", "unreg" -> unregister(args);
            case "changepassword", "changepass" -> changePassword(args);
            case "forcelogin" -> forceLogin(args);
            case "forcepremium", "premium" -> forcePremium(args);
            case "forceregister", "forcereg", "register" -> forceRegister(args);
            default -> completed(Messages.HELP.lines());
        };
    }

    private CompletionStage<List<String>> usage(String command) {
        return completed(messages.text("admin.commands." + command));
    }

    private CompletionStage<List<String>> unregister(List<String> args) {
        if (args.size() != 1) {
            return completed(Messages.ADMIN.COMMANDS.UNREGISTER.text());
        }
        String username = args.get(0);
        return api.unregister(username).thenApply(result ->
            List.of(adminResult("unregister", result, username))
        );
    }

    private CompletionStage<List<String>> changePassword(List<String> args) {
        if (args.size() != 2) {
            return completed(Messages.ADMIN.COMMANDS.CHANGEPASSWORD.text());
        }
        return api.adminChangePassword(args.get(0), args.get(1))
            .thenApply(result -> List.of(adminResult("changepassword", result, args.get(0))));
    }

    private CompletionStage<List<String>> forceLogin(List<String> args) {
        if (args.size() != 1) {
            return completed(Messages.ADMIN.COMMANDS.FORCELOGIN.text());
        }
        String username = args.get(0);
        return api.forceLogin(username).thenApply(result ->
            List.of(adminResult("forcelogin", result, username))
        );
    }

    private CompletionStage<List<String>> forcePremium(List<String> args) {
        if (args.size() != 1) {
            return completed(Messages.ADMIN.COMMANDS.FORCEPREMIUM.text());
        }
        return api.togglePremium(args.get(0))
            .thenApply(result -> List.of(adminResult("forcepremium", result, args.get(0))));
    }

    private CompletionStage<List<String>> forceRegister(List<String> args) {
        if (args.size() != 2) {
            return completed(Messages.ADMIN.COMMANDS.FORCEREGISTER.text());
        }
        return api.forceRegister(args.get(0), args.get(1))
            .thenApply(result -> List.of(adminResult("forceregister", result, args.get(0))));
    }

    private String adminResult(String command, AuthResult result, String player) {
        if (result == AuthResult.SUCCESS) {
            return messages.text("admin." + command + ".success", Map.of("player", player));
        }
        if (result == AuthResult.PLAYER_NOT_FOUND) {
            return Messages.PLAYER_NOT_FOUND.text();
        }
        return support.resultMessage(result);
    }
}
