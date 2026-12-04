package ru.privatenull.pnauth.command;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.GhastCard;

/** Заменяет строку частой ошибки входа, регистрации и кода на карточку с фигурой. */
final class ErrorCards {
    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final AuthSettings security;

    ErrorCards(CommandSupport support, AuthSettings security) {
        this.support = support;
        this.api = support.api;
        this.messages = support.messages;
        this.security = security;
    }

    /** Заменяет строку частой ошибки входа или регистрации на карточку с гастом. */
    List<String> apply(String alias, UUID uniqueId, String player, List<String> output) {
        boolean login = "login".equals(alias) || "l".equals(alias);
        boolean register = "register".equals(alias) || "reg".equals(alias);
        boolean totp = "totp".equals(alias) || "2fa".equals(alias);
        if (uniqueId == null || output.size() != 1 || !login && !register && !totp) {
            return output;
        }
        String line = output.get(0);
        String key = null;
        GhastCard.Mood mood = GhastCard.Mood.ERROR;
        if (totp && is(line, AuthResult.TOTP_INVALID)) {
            key = "auth.totp_invalid";
        } else if (login && is(line, AuthResult.INVALID_PASSWORD)) {
            key = "auth.wrong_password";
        } else if (login && (is(line, AuthResult.TOO_MANY_ATTEMPTS) || is(line, AuthResult.LOCKED_OUT))) {
            key = "auth.locked";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORDS_DO_NOT_MATCH)) {
            key = "auth.passwords_mismatch";
        } else if (register && is(line, AuthResult.INVALID_PASSWORD_FORMAT)) {
            key = "auth.password_format";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_CONTAINS_USERNAME)) {
            key = "auth.password_name";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_TOO_COMMON)) {
            key = "auth.password_common";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_LEAKED)) {
            key = "auth.password_leaked";
        } else if (register && is(line, AuthResult.PASSWORD_ONLY_DIGITS)) {
            key = "auth.password_only_digits";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_NEEDS_DIGITS)) {
            key = "auth.password_needs_digits";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_NEEDS_LETTERS)) {
            key = "auth.password_needs_letters";
            mood = GhastCard.Mood.URGENT;
        }
        if (key == null) {
            // Своё сообщение не должно сразу уехать под повторную карточку этапов.
            messages.steps().postpone(uniqueId);
            return output;
        }
        messages.play(uniqueId, key, Map.of());
        Map<String, String> values = Map.of(
            "min", Integer.toString(security.minPasswordLength()),
            "max", Integer.toString(security.maxPasswordLength()),
            "digits", Integer.toString(security.passwordRules().minDigits()),
            "letters", Integer.toString(security.passwordRules().minLetters()));
        String column = messages.steps().enabled()
            ? messages.steps().error(key.substring("auth.".length()), api.status(uniqueId), player, uniqueId, values)
            : null;
        if (column != null) {
            return List.of(column);
        }
        // Для кода 2FA отдельной карточки нет: вне этапов остаётся обычная строка.
        return totp ? output : List.of(messages.card(key, uniqueId, mood, values));
    }

    private boolean is(String line, AuthResult result) {
        return line.equals(support.resultMessage(result));
    }
}
