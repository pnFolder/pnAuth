package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.Predicate;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.Messages;

/** Команды самого игрока: регистрация, вход, выход, пароль, 2FA, статус. */
final class PlayerCommands {
    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final PnAuthYamlConfig files;
    private final LinkCommand links;
    private final SecurityCommand securityCommand;
    private volatile Predicate<UUID> passwordGate = id -> true;

    PlayerCommands(CommandSupport support, PnAuthYamlConfig files, LinkCommand links, SecurityCommand securityCommand) {
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.files = files;
        this.links = links;
        this.securityCommand = securityCommand;
    }

    void passwordGate(Predicate<UUID> gate) {
        this.passwordGate = gate;
    }

    CompletionStage<List<String>> run(AuthCommandRequest request, String command, List<String> args) {
        UUID uniqueId = request.uniqueId();
        if (("register".equals(command) || "reg".equals(command) || "login".equals(command) || "l".equals(command))
            && !passwordGate.test(uniqueId)) {
            return completed(List.of());
        }
        String username = request.username() != null ? request.username() : "";
        String executedCommand = command;
        boolean waitingBefore = api.verification() != null && api.verification().findPlayerRequest(uniqueId).isPresent();
        CompletionStage<AuthResult> operation;
        switch (command) {
            case "register", "reg" -> {
                int expectedArguments = files.security.PASSWORD.REPEAT_ON_REGISTER ? 2 : 1;
                if (args.size() != expectedArguments) {
                    return completed(
                        (files.security.PASSWORD.REPEAT_ON_REGISTER ? Messages.USAGE.REGISTER : Messages.USAGE.REGISTER_SINGLE).text()
                    );
                }
                operation = api.register(
                    uniqueId,
                    username,
                    args.get(0),
                    files.security.PASSWORD.REPEAT_ON_REGISTER ? args.get(1) : args.get(0)
                );
            }
            case "login", "l" -> {
                if (args.size() != 1) {
                    return completed(Messages.USAGE.LOGIN.text());
                }
                operation = api.login(uniqueId, args.get(0));
            }
            case "logout" -> {
                if (!args.isEmpty()) {
                    return completed(Messages.USAGE.LOGOUT.text());
                }
                operation = api.logout(uniqueId);
            }
            case "changepassword", "changepass" -> {
                if (args.size() != 2) {
                    return completed(Messages.USAGE.CHANGEPASSWORD.text());
                }
                operation = api.changePassword(uniqueId, args.get(0), args.get(1));
            }
            case "unregister", "unreg" -> {
                if (args.size() != 1) {
                    return completed(Messages.USAGE.UNREGISTER.text());
                }
                operation = api.unregister(uniqueId, args.get(0));
            }
            case "link" -> {
                return links.run(uniqueId, args, request.permissionChecker());
            }
            case "premium" -> {
                return completed(Messages.NO_PERMISSION.text());
            }
            case "ui", "dialogs" -> {
                if (args.size() != 1) {
                    return completed(Messages.USAGE.UI.text());
                }
                DialogPreference preference = switch (normalize(args.get(0))) {
                    case "auto" -> DialogPreference.AUTO;
                    case "on", "enable", "enabled" -> DialogPreference.ENABLED;
                    case "off", "disable", "disabled", "command", "commands" -> DialogPreference.DISABLED;
                    default -> null;
                };
                if (preference == null) {
                    return completed(Messages.USAGE.UI.text());
                }
                operation = api.setDialogPreference(uniqueId, preference);
            }
            case "totp", "2fa" -> {
                if (args.isEmpty()) {
                    return completed(Messages.USAGE.TOTP.text());
                }
                String action = normalize(args.get(0));
                if ("enable".equals(action)) {
                    if (args.size() != 2) {
                        return completed(Messages.USAGE.TOTP.text());
                    }
                    String password = args.get(1);
                    return api.beginTotpSetup(uniqueId, password, files.methods.TOTP.ISSUER)
                        .thenApply(this::totpSetupMessages)
                        .exceptionally(error -> {
                            Throwable cause = (error instanceof CompletionException) ? error.getCause() : error;
                            if (cause instanceof AuthOperationRejectedException rejected) {
                                return List.of(support.resultMessage(rejected.result()));
                            }
                            support.logFailure("totp", error);
                            return List.of(Messages.OPERATION_ERROR.text());
                        });
                }
                if ("verify".equals(action) && args.size() == 2) {
                    operation = api.verifyTotp(uniqueId, args.get(1));
                } else if ("disable".equals(action) && args.size() == 3) {
                    operation = api.disableTotp(uniqueId, args.get(1), args.get(2));
                } else {
                    return completed(Messages.USAGE.TOTP.text());
                }
            }
            case "security" -> {
                return securityCommand.run(request, args);
            }
            case "status" -> {
                if (!args.isEmpty()) {
                    return completed(Messages.USAGE.STATUS.text());
                }
                return completed(messages.text("status." + api.status(uniqueId).name().toLowerCase(Locale.ROOT)));
            }
            default -> {
                return completed(Messages.HELP.lines());
            }
        }

        String registeredPassword = "register".equals(command) || "reg".equals(command) ? args.get(0) : null;
        return operation.handle((result, error) -> {
            if (error != null) {
                support.logFailure(executedCommand, error);
                return List.of(Messages.OPERATION_ERROR.text());
            }
            if (result == AuthResult.ADDITIONAL_VERIFICATION_REQUIRED && messages.formats().steps().waiting().enabled()) {
                var pending = api.verification().findPlayerRequest(uniqueId);
                if (pending.isPresent()) {
                    // Первый раз экран ожидания уже показан; на повтор отвечаем коротко.
                    return waitingBefore ? List.of(Messages.VERIFICATION.STILL_WAITING.text(Map.of("service", AuthDeadlines.serviceName(api, pending.get().binding().providerId())))) : List.<String>of();
                }
            }
            boolean entered = result == AuthResult.SUCCESS && api.isAuthenticated(uniqueId);
            messages.play(uniqueId, entered
                ? registeredPassword != null ? "auth.registered" : "auth.success"
                : "result." + result.name().toLowerCase(Locale.ROOT), Map.of("player", username));
            if (entered) {
                String done = messages.steps().done(registeredPassword != null, username, uniqueId);
                if (done != null) {
                    return List.of(done);
                }
                return List.of(registeredPassword != null
                    ? messages.registered(username, registeredPassword, uniqueId)
                    : Messages.AUTH.SUCCESS.text());
            }
            return List.of(support.resultMessage(result));
        });
    }

    private List<String> totpSetupMessages(TotpSetup setup) {
        return List.of(
            Messages.TOTP.SECRET.text(Map.of("secret", setup.secret())),
            Messages.TOTP.URI.text(Map.of("uri", setup.provisioningUri())),
            Messages.TOTP.RECOVERY.text(Map.of("codes", String.join(", ", setup.recoveryCodes()))),
            Messages.TOTP.CONFIRM.text()
        );
    }
}
