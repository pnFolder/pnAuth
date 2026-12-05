package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.flow.LoginHistory;
import ru.privatenull.pnauth.flow.MultiAccountAlerts;
import ru.privatenull.pnauth.message.AuthMessages;

/** /security: кто пытался войти в аккаунт. */
final class SecurityCommand {
    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final AccountLookup accounts;

    SecurityCommand(CommandSupport support, AccountLookup accounts) {
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.accounts = accounts;
    }

    /** /pnauth security [ok | show | hide | <ник>]: кто пытался войти в аккаунт. Чужой — только с правом на уведомления. */
    CompletionStage<List<String>> run(AuthCommandRequest request, List<String> args) {
        var repo = accounts.directory();
        if (repo == null) {
            return completed(Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text());
        }
        UUID own = request.uniqueId();
        if (!api.isAuthenticated(own)) {
            return completed(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text());
        }
        String argument = args.isEmpty() ? "" : args.get(0);
        boolean show = "show".equalsIgnoreCase(argument);
        boolean toggle = show || "hide".equalsIgnoreCase(argument);
        if (!argument.isEmpty() && !"ok".equalsIgnoreCase(argument) && !toggle
                && !request.permissionChecker().test(MultiAccountAlerts.PERMISSION)) {
            return completed(Config.TEXTS.COMMANDS.NO_PERMISSION.text());
        }
        return CompletableFuture.supplyAsync(() -> {
            long now = System.currentTimeMillis();
            if ("ok".equalsIgnoreCase(argument)) {
                LoginHistory.acknowledge(repo, own, now);
                return List.of(Config.TEXTS.COMMANDS.SECURITY.ACKNOWLEDGED.text());
            }
            if (toggle) {
                messages.views().revealSecurity(own, show);
            }
            UUID target = argument.isEmpty() || toggle ? own : accounts.accountId(argument).orElse(null);
            if (target == null) {
                return List.of(Config.TEXTS.COMMANDS.SECURITY.UNKNOWN_PLAYER.text());
            }
            List<String> lines = new ArrayList<>(LoginHistory.describe(
                LoginHistory.read(repo, target, now), messages,
                messages.views().revealsSecurity(own)));
            if (toggle) {
                // Сразу показываем список в новом виде и подтверждаем, что выбор запомнен.
                lines.add((show ? Config.TEXTS.COMMANDS.SECURITY.SHOWN : Config.TEXTS.COMMANDS.SECURITY.HIDDEN).text());
            }
            return lines;
        }, accounts.executor()).exceptionally(error -> {
            support.logFailure("security", error);
            return List.of(Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        });
    }
}
