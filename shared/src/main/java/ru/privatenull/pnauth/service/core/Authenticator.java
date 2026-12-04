package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.security.password.PasswordHasher;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.util.Objects;
import java.util.UUID;

/**
 * Общие шаги входа: проверка пароля, штраф за ошибку, перевод сессии в «вошёл».
 * Ими пользуются вход по паролю, по TOTP, принудительный вход и продолжение после проверки.
 */
public class Authenticator {
    private final AuthState state;

    public Authenticator(AuthState state) {
        this.state = state;
    }

    /** Пароль подходит по длине и совпадает с хешем записи. */
    public boolean passwordMatches(String password, AuthRecord record) {
        return password.length() <= state.settings.PASSWORD.MAX_LENGTH
                && PasswordHasher.matches(password, record.passwordHash());
    }

    public boolean isLocked(UUID attemptKey) {
        return state.failedAttempts.isLocked(attemptKey);
    }

    public boolean isTotpLocked(UUID attemptKey) {
        return state.failedTotpAttempts.isLocked(attemptKey);
    }

    /** Засчитывает неверный пароль; после лимита блокирует вход и, если включено, банит IP. */
    public AuthResult failedLogin(UUID attemptKey, Session session) {
        return penalize(state.failedAttempts, attemptKey, session) ? AuthResult.LOCKED_OUT : AuthResult.INVALID_PASSWORD;
    }

    /** Засчитывает неверный код TOTP по тем же правилам, что и {@link #failedLogin}. */
    public AuthResult failedTotp(UUID attemptKey, Session session) {
        return penalize(state.failedTotpAttempts, attemptKey, session) ? AuthResult.LOCKED_OUT : AuthResult.TOTP_INVALID;
    }

    /** Переводит сессию в «вошёл», обновляет время входа и IP, сообщает событием. */
    public AuthResult authenticate(UUID uniqueId, Session session, UserAuthenticatedEvent.Cause cause) {
        if (state.closed.get() || state.sessions.get(uniqueId) != session) {
            return AuthResult.NOT_JOINED;
        }
        AuthRecord stored = session.record();
        if (stored == null) {
            throw new IllegalArgumentException("Session has no account");
        }
        // Заморозить могли, пока ждали подтверждения, и на другом прокси.
        if (cause != UserAuthenticatedEvent.Cause.ADMIN && state.protection.frozen(stored.uniqueId())) {
            return AuthResult.LOCKED_OUT;
        }
        state.failedAttempts.reset(session.attemptKey(uniqueId));
        AuthRecord identity = Objects.equals(stored.uniqueId(), uniqueId) ? stored : reassignIdentity(stored, uniqueId);
        long now = state.clock.millis();
        state.repository.updateLastLogin(uniqueId, now);
        if (session.ip() != null) {
            state.repository.updateLastIp(uniqueId, session.ip());
        }
        var authority = state.credentialAuthority;
        if (authority != null) {
            authority.recordLogin(uniqueId, session.ip()).exceptionally(error -> {
                System.getLogger("pnAuth").log(System.Logger.Level.WARNING, "Hub не запомнил вход", error);
                return null;
            });
        }
        AuthRecord record = identity.withLogin(now, session.ip());
        state.replaceSession(uniqueId, session, session.with(record, AuthStatus.AUTHENTICATED));
        state.rejoin.authenticated(uniqueId);
        state.events.callEvent(new UserAuthenticatedEvent(uniqueId, record.realName(), cause));
        return AuthResult.SUCCESS;
    }

    /** Привязывает аккаунт к новому UUID игрока, например при смене лицензионного режима. */
    public AuthRecord reassignIdentity(AuthRecord record, UUID uniqueId) {
        var authority = state.credentialAuthority;
        boolean moved = authority != null
            ? Credentials.await(authority.reassign(uniqueId, record.username()))
            : state.repository.reassignUniqueId(record.uniqueId(), uniqueId);
        if (!moved) {
            throw new IllegalStateException("Could not bind account to the current player UUID");
        }
        return record.withUniqueId(uniqueId);
    }

    /** Перехеширует пароль, если настройки хеширования стали строже. */
    public Session upgradePasswordHash(UUID uniqueId, Session session, String password) {
        AuthRecord record = session.record();
        if (record == null) {
            throw new IllegalArgumentException("Session has no account");
        }
        if (!PasswordHasher.needsRehash(record.passwordHash(), state.settings)) {
            return session;
        }
        PasswordHash upgraded = PasswordHasher.hash(password, state.settings);
        state.repository.updatePassword(record.uniqueId(), upgraded);
        Session replacement = session.with(record.withPasswordHash(upgraded));
        return state.sessions.replace(uniqueId, session, replacement) ? replacement : session;
    }

    private boolean penalize(AuthAttempts attempts, UUID attemptKey, Session session) {
        if (!attempts.fail(attemptKey, session.ip())) {
            return false;
        }
        if (state.settings.ATTEMPTS.IP_BAN) {
            state.bans.ban(session.ip(), state.settings.ATTEMPTS.IP_BAN_TIME);
        }
        return true;
    }
}
