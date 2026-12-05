package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.message.LoginProblem;
import ru.privatenull.pnauth.message.Message;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.GhastCard;

/** Заменяет строку частой ошибки входа, регистрации и кода на карточку с фигурой. */
final class ErrorCards {
    private final CommandSupport support;
    private final AuthApi api;
    private final AuthMessages messages;
    private final SecurityFile security;

    ErrorCards(CommandSupport support, SecurityFile security) {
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
        Message card = null;
        LoginProblem problem = null;
        GhastCard.Mood mood = GhastCard.Mood.ERROR;
        if (totp && is(line, AuthResult.TOTP_INVALID)) {
            problem = LoginProblem.TOTP_INVALID;
        } else if (login && is(line, AuthResult.INVALID_PASSWORD)) {
            card = Config.TEXTS.SECURITY.AUTH.WRONG_PASSWORD;
            problem = LoginProblem.WRONG_PASSWORD;
        } else if (login && (is(line, AuthResult.TOO_MANY_ATTEMPTS) || is(line, AuthResult.LOCKED_OUT))) {
            card = Config.TEXTS.SECURITY.AUTH.LOCKED;
            problem = LoginProblem.LOCKED;
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORDS_DO_NOT_MATCH)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORDS_MISMATCH;
            problem = LoginProblem.PASSWORDS_MISMATCH;
        } else if (register && is(line, AuthResult.INVALID_PASSWORD_FORMAT)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_FORMAT;
            problem = LoginProblem.PASSWORD_FORMAT;
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_CONTAINS_USERNAME)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_NAME;
            problem = LoginProblem.PASSWORD_NAME;
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_TOO_COMMON)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_COMMON;
            problem = LoginProblem.PASSWORD_COMMON;
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_LEAKED)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_LEAKED;
            problem = LoginProblem.PASSWORD_LEAKED;
        } else if (register && is(line, AuthResult.PASSWORD_ONLY_DIGITS)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_ONLY_DIGITS;
            problem = LoginProblem.PASSWORD_ONLY_DIGITS;
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_NEEDS_DIGITS)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_NEEDS_DIGITS;
            problem = LoginProblem.PASSWORD_NEEDS_DIGITS;
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_NEEDS_LETTERS)) {
            card = Config.TEXTS.SECURITY.AUTH.PASSWORD_NEEDS_LETTERS;
            problem = LoginProblem.PASSWORD_NEEDS_LETTERS;
            mood = GhastCard.Mood.URGENT;
        }
        if (problem == null) {
            // Своё сообщение не должно сразу уехать под повторную карточку этапов.
            messages.steps().postpone(uniqueId);
            return output;
        }
        if (card != null) {
            messages.play(uniqueId, card, Map.of());
        }
        Map<String, String> values = Map.of(
            "min", Integer.toString(security.PASSWORD.MIN_LENGTH),
            "max", Integer.toString(security.PASSWORD.MAX_LENGTH),
            "digits", Integer.toString(security.PASSWORD.MIN_DIGITS),
            "letters", Integer.toString(security.PASSWORD.MIN_LETTERS));
        String column = messages.steps().enabled()
            ? messages.steps().error(problem, api.status(uniqueId), player, uniqueId, values)
            : null;
        if (column != null) {
            return List.of(column);
        }
        // Для кода 2FA отдельной карточки нет: вне этапов остаётся обычная строка.
        return card == null ? output : List.of(messages.card(card, uniqueId, mood, values));
    }

    private boolean is(String line, AuthResult result) {
        return line.equals(support.resultMessage(result));
    }
}
