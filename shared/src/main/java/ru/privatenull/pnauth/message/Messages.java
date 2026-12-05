package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.texts.Texts;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;

/**
 * Какими текстами сейчас отвечать и какой текст соответствует статусу или результату. Сами тексты — в {@code Config.TEXTS}.
 */
public final class Messages {
    private static volatile AuthMessages current;

    private Messages() {
    }

    /** Какими текстами отвечать: ставится при запуске и после перезагрузки. */
    public static void use(AuthMessages messages) {
        current = messages;
        if (messages != null) {
            Config.TEXTS = messages.texts();
        }
    }

    static AuthMessages current() {
        AuthMessages messages = current;
        if (messages == null) {
            throw new IllegalStateException("Тексты pnAuth ещё не загружены");
        }
        return messages;
    }

    /** Подсказка по статусу игрока. */
    public static Message prompt(AuthStatus status) {
        return switch (status) {
            case NOT_LOADED -> Config.TEXTS.LOGIN.PROMPT.NOT_LOADED;
            case UNREGISTERED -> Config.TEXTS.LOGIN.PROMPT.UNREGISTERED;
            case UNAUTHENTICATED -> Config.TEXTS.LOGIN.PROMPT.UNAUTHENTICATED;
            case TOTP_PENDING -> Config.TEXTS.TWO_FACTOR.PROMPT.TOTP_PENDING;
            case AUTHENTICATED -> Config.TEXTS.LOGIN.PROMPT.AUTHENTICATED;
        };
    }

    /** Ответ команды {@code /status}. */
    public static Message status(AuthStatus status) {
        return switch (status) {
            case NOT_LOADED -> Config.TEXTS.COMMANDS.STATUS.NOT_LOADED;
            case UNREGISTERED -> Config.TEXTS.COMMANDS.STATUS.UNREGISTERED;
            case UNAUTHENTICATED -> Config.TEXTS.COMMANDS.STATUS.UNAUTHENTICATED;
            case TOTP_PENDING -> Config.TEXTS.TWO_FACTOR.PROMPT.TOTP_PENDING;
            case AUTHENTICATED -> Config.TEXTS.COMMANDS.STATUS.AUTHENTICATED;
        };
    }

    /** Ответ на результат операции: новый {@link AuthResult} без текста не соберётся. */
    public static Message result(AuthResult result) {
        return switch (result) {
            case SUCCESS -> Config.TEXTS.COMMANDS.RESULT.SUCCESS;
            case ALREADY_REGISTERED -> Config.TEXTS.COMMANDS.RESULT.ALREADY_REGISTERED;
            case USERNAME_TAKEN -> Config.TEXTS.SECURITY.RESULT.USERNAME_TAKEN;
            case INVALID_USERNAME -> Config.TEXTS.SECURITY.RESULT.INVALID_USERNAME;
            case NOT_REGISTERED -> Config.TEXTS.COMMANDS.RESULT.NOT_REGISTERED;
            case ALREADY_AUTHENTICATED -> Config.TEXTS.COMMANDS.RESULT.ALREADY_AUTHENTICATED;
            case NOT_AUTHENTICATED -> Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED;
            case NOT_JOINED -> Config.TEXTS.COMMANDS.RESULT.NOT_JOINED;
            case INVALID_PASSWORD -> Config.TEXTS.SECURITY.RESULT.INVALID_PASSWORD;
            case PASSWORDS_DO_NOT_MATCH -> Config.TEXTS.SECURITY.RESULT.PASSWORDS_DO_NOT_MATCH;
            case INVALID_PASSWORD_FORMAT -> Config.TEXTS.SECURITY.RESULT.INVALID_PASSWORD_FORMAT;
            case PASSWORD_CONTAINS_USERNAME -> Config.TEXTS.SECURITY.RESULT.PASSWORD_CONTAINS_USERNAME;
            case PASSWORD_TOO_COMMON -> Config.TEXTS.SECURITY.RESULT.PASSWORD_TOO_COMMON;
            case PASSWORD_LEAKED -> Config.TEXTS.SECURITY.RESULT.PASSWORD_LEAKED;
            case PASSWORD_ONLY_DIGITS -> Config.TEXTS.SECURITY.RESULT.PASSWORD_ONLY_DIGITS;
            case PASSWORD_NEEDS_DIGITS -> Config.TEXTS.SECURITY.RESULT.PASSWORD_NEEDS_DIGITS;
            case PASSWORD_NEEDS_LETTERS -> Config.TEXTS.SECURITY.RESULT.PASSWORD_NEEDS_LETTERS;
            case TOO_MANY_ATTEMPTS -> Config.TEXTS.SECURITY.RESULT.TOO_MANY_ATTEMPTS;
            case LOCKED_OUT -> Config.TEXTS.SECURITY.RESULT.LOCKED_OUT;
            case TOTP_REQUIRED -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_REQUIRED;
            case TOTP_INVALID -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_INVALID;
            case TOTP_ALREADY_ENABLED -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_ALREADY_ENABLED;
            case TOTP_NOT_ENABLED -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_NOT_ENABLED;
            case TOTP_ENABLED -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_ENABLED;
            case TOTP_DISABLED -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_DISABLED;
            case TOTP_SETUP_REQUIRED -> Config.TEXTS.TWO_FACTOR.RESULT.TOTP_SETUP_REQUIRED;
            case RECOVERY_CODE_INVALID -> Config.TEXTS.TWO_FACTOR.RESULT.RECOVERY_CODE_INVALID;
            case PLAYER_NOT_FOUND -> Config.TEXTS.COMMANDS.PLAYER_NOT_FOUND;
            case DIALOG_PREFERENCE_UPDATED -> Config.TEXTS.LOGIN.RESULT.DIALOG_PREFERENCE_UPDATED;
            case DIALOG_PREFERENCE_DISABLED -> Config.TEXTS.LOGIN.RESULT.DIALOG_PREFERENCE_DISABLED;
            case OPERATION_DENIED -> Config.TEXTS.COMMANDS.RESULT.OPERATION_DENIED;
            case ADDITIONAL_VERIFICATION_REQUIRED -> Config.TEXTS.MESSENGERS.RESULT.ADDITIONAL_VERIFICATION_REQUIRED;
        };
    }
}
