package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.api.AuthResult;

/**
 * Итог первой фазы входа (проверка пароля или кода).
 * Либо готовая {@code session} для второй фазы, либо окончательный {@code result}.
 */
public record Prepared(Session session, AuthResult result) {
    public static Prepared ready(Session session) {
        return new Prepared(session, null);
    }

    public static Prepared done(AuthResult result) {
        return new Prepared(null, result);
    }
}
