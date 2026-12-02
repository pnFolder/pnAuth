package ru.privatenull.pnauth.service.session;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserJoinedEvent;
import ru.privatenull.pnauth.event.UserLoggedOutEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.security.authority.CredentialAuthority;
import ru.privatenull.pnauth.security.authority.CredentialDecision;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Authenticator;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.service.core.OperationGuard;
import ru.privatenull.pnauth.service.core.Prepared;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Подключение, выход и вход по паролю. */
public class SessionService {
    private final AuthState state;
    private final OperationGuard guard;
    private final Authenticator authenticator;

    public SessionService(AuthState state, OperationGuard guard, Authenticator authenticator) {
        this.state = state;
        this.guard = guard;
        this.authenticator = authenticator;
    }

    public AuthStatus status(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        return session != null ? session.status() : AuthStatus.NOT_LOADED;
    }

    public Optional<AuthUser> user(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        AuthRecord record = session != null ? session.record() : null;
        return Optional.ofNullable(record != null ? record.toApiUser() : null);
    }

    public boolean isAuthenticated(UUID uniqueId) {
        return status(uniqueId) == AuthStatus.AUTHENTICATED;
    }

    /**
     * Загружает аккаунт игрока при входе на сервер и решает, нужен ли вход:
     * лицензионный игрок и игрок с того же IP в пределах срока сессии входят сразу.
     */
    public CompletableFuture<AuthStatus> onJoin(UUID uniqueId, String username, String ip) {
        if (state.closed.get()) {
            return CompletableFuture.failedFuture(new IllegalStateException("pnAuth is closed"));
        }
        long generation = state.withSession(uniqueId, () -> {
            long next = state.generations.incrementAndGet();
            state.joining.put(uniqueId, next);
            state.sessions.remove(uniqueId);
            state.pendingTotpSetups.remove(uniqueId);
            return next;
        });
        String normalizedUsername = Credentials.normalizeUsername(username);
        return state.async(() -> {
            AuthRecord record = loadRecord(uniqueId, username, normalizedUsername);
            boolean trustedPremium = record != null && record.premium() && state.features.premiumEnabled();
            boolean restored = trustedPremium || (record != null && canRestoreByIp(record, ip));
            AuthStatus status;
            if (record == null) {
                status = AuthStatus.UNREGISTERED;
            } else if (!restored) {
                status = AuthStatus.UNAUTHENTICATED;
            } else if (state.features.totpEnabled() && record.totpSecret() != null && !record.totpSecret().isBlank()) {
                status = AuthStatus.TOTP_PENDING;
            } else {
                status = AuthStatus.AUTHENTICATED;
            }
            if (restored && !Objects.equals(record.uniqueId(), uniqueId)) {
                record = authenticator.reassignIdentity(record, uniqueId);
            }
            UserAuthenticatedEvent.Cause cause = trustedPremium
                    ? UserAuthenticatedEvent.Cause.PREMIUM
                    : UserAuthenticatedEvent.Cause.SESSION;
            if (install(uniqueId, generation, new Session(generation, record, status, ip), username, cause)) {
                return status;
            } else {
                return AuthStatus.NOT_LOADED;
            }
        });
    }

    public void onQuit(UUID uniqueId) {
        Session departed = state.withSession(uniqueId, () -> {
            state.joining.remove(uniqueId);
            state.pendingTotpSetups.remove(uniqueId);
            state.closeChallenge(uniqueId);
            return state.sessions.remove(uniqueId);
        });
        state.display.clear(uniqueId);
        AuthEnvironment env = state.platform;
        if (env != null) {
            env.getDialogs().closeAll(uniqueId);
        }
        String username = (departed != null && departed.record() != null) ? departed.record().realName() : "";
        state.events.callEvent(new UserQuitEvent(uniqueId, username));
    }

    public CompletableFuture<AuthResult> login(UUID uniqueId, String password) {
        Session initial = state.sessions.get(uniqueId);
        AuthOperationContext request = new AuthOperationContext(
                AuthOperation.LOGIN,
                AuthPhase.REQUEST,
                uniqueId,
                (initial != null && initial.record() != null) ? initial.record().realName() : "",
                initial != null ? initial.ip() : null,
                Map.of()
        );
        return guard.authenticateInTwoPhases(request, UserAuthenticatedEvent.Cause.PASSWORD, () -> prepareLogin(uniqueId, initial, password));
    }

    public CompletableFuture<AuthResult> logout(UUID uniqueId) {
        return guard.guarded(AuthOperation.LOGOUT, uniqueId, () -> {
            Session session = state.sessions.get(uniqueId);
            if (session == null) {
                return AuthResult.NOT_JOINED;
            }
            AuthRecord record = session.record();
            if (session.status() != AuthStatus.AUTHENTICATED || record == null) {
                return AuthResult.NOT_AUTHENTICATED;
            }
            state.pendingTotpSetups.remove(uniqueId);
            state.repository.updateLastIp(record.uniqueId(), null);
            AuthRecord loggedOut = record.withLastIp(null);
            state.replaceSession(uniqueId, session, session.with(loggedOut, AuthStatus.UNAUTHENTICATED));
            state.events.callEvent(new UserLoggedOutEvent(uniqueId, loggedOut.realName()));
            return AuthResult.SUCCESS;
        });
    }

    /** Ищет аккаунт во внешнем источнике или в своей базе; заодно обновляет изменившееся имя. */
    private AuthRecord loadRecord(UUID uniqueId, String username, String normalizedUsername) {
        CredentialAuthority authority = state.credentialAuthority;
        if (authority != null) {
            CredentialDecision decision = Credentials.await(authority.lookup(uniqueId, normalizedUsername));
            if (decision.status() == CredentialDecision.Status.UNAVAILABLE) {
                throw new IllegalStateException("pnAuth Hub is unavailable");
            }
            return Credentials.toRemoteRecord(decision, uniqueId, username, state.clock.millis());
        }
        AuthRecord record = state.repository.findByUniqueId(uniqueId).orElse(null);
        if (record == null && !normalizedUsername.isEmpty()) {
            record = state.repository.findByUsername(normalizedUsername).orElse(null);
        }
        if (record != null && !Objects.equals(record.username(), normalizedUsername)) {
            state.repository.updateUsername(uniqueId, normalizedUsername);
            record = record.withUsername(normalizedUsername, username);
        }
        return record;
    }

    private boolean canRestoreByIp(AuthRecord record, String ip) {
        Long lastLoginAt = record.lastLoginAt();
        if (lastLoginAt == null) {
            return false;
        }
        if (!state.features.restoreSessionOnSameIp() || ip == null || !ip.equals(record.lastIp())) {
            return false;
        }
        long age = state.clock.millis() - lastLoginAt;
        return age >= 0 && age <= state.features.sessionLifetime().toMillis();
    }

    /** Ставит сессию, только если игрок не переподключился, пока грузился аккаунт. */
    private boolean install(UUID uniqueId, long generation, Session session, String username, UserAuthenticatedEvent.Cause cause) {
        return state.withSession(uniqueId, () -> {
            Long currentGeneration = state.joining.get(uniqueId);
            if (state.closed.get() || currentGeneration == null || currentGeneration != generation) {
                return false;
            }
            state.sessions.put(uniqueId, session);
            state.events.callEvent(new UserJoinedEvent(uniqueId, username, session.ip() != null ? session.ip() : "", session.status()));
            if (session.status() == AuthStatus.AUTHENTICATED) {
                state.events.callEvent(new UserAuthenticatedEvent(uniqueId, username, cause));
            }
            return true;
        });
    }

    private Prepared prepareLogin(UUID uniqueId, Session initial, String password) {
        if (initial == null || state.sessions.get(uniqueId) != initial) {
            return Prepared.done(AuthResult.NOT_JOINED);
        }
        AuthRecord record = initial.record();
        if (record == null) {
            return Prepared.done(AuthResult.NOT_REGISTERED);
        }
        if (initial.status() == AuthStatus.AUTHENTICATED) {
            return Prepared.done(AuthResult.ALREADY_AUTHENTICATED);
        }
        CredentialAuthority authority = state.credentialAuthority;
        if (authority != null) {
            return prepareRemoteLogin(authority, uniqueId, initial, record, password);
        } else {
            return prepareLocalLogin(uniqueId, initial, password);
        }
    }

    private Prepared prepareRemoteLogin(CredentialAuthority authority, UUID uniqueId, Session session, AuthRecord record, String password) {
        CredentialDecision decision = Credentials.await(authority.verify(uniqueId, record.realName(), password, session.ip()));
        AuthResult result = Credentials.toAuthResult(decision.status());
        if (result != AuthResult.SUCCESS && result != AuthResult.TOTP_REQUIRED) {
            return Prepared.done(result);
        }
        AuthRecord remote = Credentials.toRemoteRecord(decision, uniqueId, record.realName(), state.clock.millis());
        if (remote == null) {
            return Prepared.done(AuthResult.OPERATION_DENIED);
        }
        AuthStatus status = result == AuthResult.TOTP_REQUIRED ? AuthStatus.TOTP_PENDING : session.status();
        Session updated = session.with(remote, status);
        state.replaceSession(uniqueId, session, updated);
        return result == AuthResult.TOTP_REQUIRED ? Prepared.done(result) : Prepared.ready(updated);
    }

    private Prepared prepareLocalLogin(UUID uniqueId, Session initial, String password) {
        // Событие другого узла могло отозвать сессию после смены пароля,
        // поэтому перед проверкой всегда читаем свежую запись из общей базы.
        AuthRecord record = state.repository.findByUniqueId(uniqueId).orElse(null);
        if (record == null) {
            return Prepared.done(AuthResult.NOT_REGISTERED);
        }
        Session session = initial.with(record);
        state.replaceSession(uniqueId, initial, session);
        UUID attemptKey = session.attemptKey(uniqueId);
        if (authenticator.isLocked(attemptKey)) {
            return Prepared.done(AuthResult.LOCKED_OUT);
        }
        if (!authenticator.passwordMatches(password, record)) {
            return Prepared.done(authenticator.failedLogin(attemptKey, session));
        }
        session = authenticator.upgradePasswordHash(uniqueId, session, password);
        AuthRecord current = session.record() != null ? session.record() : record;
        if (state.features.totpEnabled() && current.totpSecret() != null && !current.totpSecret().isBlank()) {
            state.replaceSession(uniqueId, session, session.with(current, AuthStatus.TOTP_PENDING));
            return Prepared.done(AuthResult.TOTP_REQUIRED);
        }
        return Prepared.ready(session);
    }
}
