package ru.privatenull.pnauth.service.secondfactor;

import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.event.TotpSetupStartedEvent;
import ru.privatenull.pnauth.event.TotpStateChangedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Authenticator;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.service.core.OperationGuard;
import ru.privatenull.pnauth.service.core.PendingTotpSetup;
import ru.privatenull.pnauth.service.core.Prepared;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Второй фактор (TOTP): настройка, проверка кода при входе и отключение. */
public class SecondFactorService {
    private final AuthState state;
    private final OperationGuard guard;
    private final Authenticator authenticator;

    public SecondFactorService(AuthState state, OperationGuard guard, Authenticator authenticator) {
        this.state = state;
        this.guard = guard;
        this.authenticator = authenticator;
    }

    /** Выдаёт секрет и коды восстановления; TOTP включится после {@link #confirmTotpSetup}. */
    public CompletableFuture<TotpSetup> beginTotpSetup(UUID uniqueId, String password, String issuer) {
        AuthOperationContext context = guard.context(AuthOperation.TOTP_SETUP, uniqueId);
        SecondFactorAuthority remote = state.secondFactorAuthority;
        if (remote != null) {
            return guard.guardedValue(context, () -> {
                Session session = state.sessions.get(uniqueId);
                if (session == null || session.status() != AuthStatus.AUTHENTICATED) {
                    throw new IllegalStateException("Player is not authenticated");
                }
                try {
                    return Credentials.await(remote.beginSetup(uniqueId, password, issuer));
                } catch (CompletionException failure) {
                    // Отказ Hub (неверный пароль, блокировка) должен дойти до игрока как отказ, а не как сбой.
                    if (failure.getCause() instanceof AuthOperationRejectedException rejected) {
                        throw rejected;
                    }
                    throw failure;
                }
            });
        }
        return guard.guardedValue(context, () -> {
            Session session = state.sessions.get(uniqueId);
            AuthRecord record = session != null ? session.record() : null;
            if (session == null || record == null || session.status() != AuthStatus.AUTHENTICATED) {
                throw new IllegalStateException("Player is not authenticated");
            }
            if (!state.files.methods.TOTP.ENABLED) {
                throw new IllegalStateException("TOTP is disabled");
            }
            if (record.totpSecret() != null && !record.totpSecret().isBlank()) {
                throw new IllegalStateException("TOTP is already enabled");
            }
            UUID attemptKey = session.attemptKey(uniqueId);
            if (authenticator.isLocked(attemptKey)) {
                throw new AuthOperationRejectedException(AuthResult.LOCKED_OUT, "Too many attempts");
            }
            if (password == null || password.isBlank() || !authenticator.passwordMatches(password, record)) {
                throw new AuthOperationRejectedException(authenticator.failedLogin(attemptKey, session), "Invalid password");
            }
            String secret = state.totp.generateSecret();
            TotpSetup setup = new TotpSetup(
                    secret,
                    state.totp.provisioningUri(issuer, record.realName(), secret),
                    state.totp.generateRecoveryCodes(state.files.methods.TOTP.RECOVERY_CODES)
            );
            long expiresAt = state.clock.millis() + state.files.methods.TOTP.SETUP_TIME.toMillis();
            state.pendingTotpSetups.put(uniqueId, new PendingTotpSetup(session.generation(), setup, expiresAt));
            state.events.callEvent(new TotpSetupStartedEvent(uniqueId, record.realName()));
            return setup;
        });
    }

    public CompletableFuture<AuthResult> confirmTotpSetup(UUID uniqueId, String code) {
        SecondFactorAuthority remote = state.secondFactorAuthority;
        return guard.guarded(AuthOperation.TOTP_VERIFY, uniqueId, () -> {
            if (remote != null) {
                AuthResult result = Credentials.toAuthResult(Credentials.await(remote.confirmSetup(uniqueId, code)).status());
                if (result != AuthResult.SUCCESS) {
                    return result;
                }
                Session session = state.sessions.get(uniqueId);
                AuthRecord record = session != null ? session.record() : null;
                if (record != null) {
                    state.replaceSession(uniqueId, session,
                        session.with(record.withTotpSecret(Credentials.REMOTE_MARKER)));
                    state.events.callEvent(new TotpStateChangedEvent(uniqueId, record.realName(), true));
                }
                return AuthResult.TOTP_ENABLED;
            } else {
                return confirmPendingSetup(uniqueId, code);
            }
        });
    }

    /** Код при входе. Если идёт настройка TOTP, код подтверждает её. */
    public CompletableFuture<AuthResult> verifyTotp(UUID uniqueId, String code) {
        SecondFactorAuthority remote = state.secondFactorAuthority;
        if (remote != null) {
            Session current = state.sessions.get(uniqueId);
            // Вошедший игрок присылает код, только чтобы подтвердить включение 2FA.
            if (current != null && current.status() == AuthStatus.AUTHENTICATED) {
                return confirmTotpSetup(uniqueId, code);
            }
        }
        if (state.pendingTotpSetups.containsKey(uniqueId)) {
            return confirmTotpSetup(uniqueId, code);
        }
        Session initial = state.sessions.get(uniqueId);
        AuthOperationContext request = new AuthOperationContext(
                AuthOperation.TOTP_VERIFY,
                AuthPhase.REQUEST,
                uniqueId,
                (initial != null && initial.record() != null) ? initial.record().realName() : "",
                initial != null ? initial.ip() : null,
                Map.of()
        );
        // Обе ветки идут в два этапа: после кода ещё может быть подтверждение в боте.
        return guard.authenticateInTwoPhases(request, UserAuthenticatedEvent.Cause.TOTP, () -> remote != null
            ? prepareRemoteVerification(remote, uniqueId, initial, code)
            : prepareVerification(uniqueId, initial, code));
    }

    public CompletableFuture<AuthResult> disableTotp(UUID uniqueId, String password, String code) {
        SecondFactorAuthority remote = state.secondFactorAuthority;
        return guard.guarded(AuthOperation.TOTP_DISABLE, uniqueId, () ->
                remote != null ? disableRemote(remote, uniqueId, password, code) : disableLocal(uniqueId, password, code)
        );
    }

    private AuthResult disableRemote(SecondFactorAuthority remote, UUID uniqueId, String password, String code) {
        Session session = state.sessions.get(uniqueId);
        if (session == null) {
            return AuthResult.NOT_JOINED;
        }
        AuthRecord record = session.record();
        if (session.status() != AuthStatus.AUTHENTICATED || record == null) {
            return AuthResult.NOT_AUTHENTICATED;
        }
        AuthResult result = Credentials.toAuthResult(Credentials.await(remote.disable(uniqueId, password, code)).status());
        if (result != AuthResult.SUCCESS) {
            return asTotpFailure(result);
        }
        return completeDisable(uniqueId, session, record);
    }

    private AuthResult disableLocal(UUID uniqueId, String password, String code) {
        Session session = state.sessions.get(uniqueId);
        if (session == null) {
            return AuthResult.NOT_JOINED;
        }
        AuthRecord record = session.record();
        if (record == null) {
            return AuthResult.NOT_JOINED;
        }
        if (session.status() != AuthStatus.AUTHENTICATED) {
            return AuthResult.NOT_AUTHENTICATED;
        }
        if (record.totpSecret() == null || record.totpSecret().isBlank()) {
            return AuthResult.TOTP_NOT_ENABLED;
        }
        UUID attemptKey = session.attemptKey(uniqueId);
        if (authenticator.isTotpLocked(attemptKey)) {
            return AuthResult.LOCKED_OUT;
        }
        if (authenticator.isLocked(attemptKey)) {
            return AuthResult.LOCKED_OUT;
        }
        if (password == null || password.isBlank() || !authenticator.passwordMatches(password, record)) {
            return authenticator.failedLogin(attemptKey, session);
        }
        if (!verifyCodeOrRecovery(record, code)) {
            return authenticator.failedTotp(attemptKey, session);
        }
        state.totp.clearTotpData(record.uniqueId());
        state.failedTotpAttempts.reset(attemptKey);
        return completeDisable(uniqueId, session, record);
    }

    private AuthResult completeDisable(UUID uniqueId, Session session, AuthRecord record) {
        state.replaceSession(uniqueId, session, session.with(record.withTotpSecret(null)));
        state.events.callEvent(new TotpStateChangedEvent(uniqueId, record.realName(), false));
        return AuthResult.TOTP_DISABLED;
    }

    private Prepared prepareRemoteVerification(SecondFactorAuthority remote, UUID uniqueId, Session initial,
                                               String code) {
        if (initial == null || state.sessions.get(uniqueId) != initial) {
            return Prepared.done(AuthResult.NOT_JOINED);
        }
        if (initial.status() != AuthStatus.TOTP_PENDING || initial.record() == null) {
            return Prepared.done(AuthResult.TOTP_NOT_ENABLED);
        }
        AuthResult result = Credentials.toAuthResult(
            Credentials.await(remote.verify(initial.record().uniqueId(), code)).status());
        return result == AuthResult.SUCCESS ? Prepared.ready(initial) : Prepared.done(asTotpFailure(result));
    }

    private Prepared prepareVerification(UUID uniqueId, Session initial, String code) {
        if (initial == null || state.sessions.get(uniqueId) != initial) {
            return Prepared.done(AuthResult.NOT_JOINED);
        }
        AuthRecord record = initial.record();
        if (record == null) {
            return Prepared.done(AuthResult.NOT_JOINED);
        }
        if (initial.status() != AuthStatus.TOTP_PENDING) {
            return Prepared.done(AuthResult.TOTP_NOT_ENABLED);
        }
        UUID attemptKey = initial.attemptKey(uniqueId);
        if (authenticator.isTotpLocked(attemptKey)) {
            return Prepared.done(AuthResult.LOCKED_OUT);
        }
        if (!verifyCodeOrRecovery(record, code)) {
            return Prepared.done(authenticator.failedTotp(attemptKey, initial));
        }
        state.failedTotpAttempts.reset(attemptKey);
        return Prepared.ready(initial);
    }

    private AuthResult confirmPendingSetup(UUID uniqueId, String code) {
        PendingTotpSetup pending = state.pendingTotpSetups.get(uniqueId);
        Session session = state.sessions.get(uniqueId);
        AuthRecord record = session != null ? session.record() : null;
        if (pending == null || session == null || record == null || session.status() != AuthStatus.AUTHENTICATED
                || pending.generation() != session.generation() || pending.expiresAt() <= state.clock.millis()) {
            if (pending != null) {
                state.pendingTotpSetups.remove(uniqueId, pending);
            }
            return AuthResult.TOTP_SETUP_REQUIRED;
        }
        synchronized (pending) {
            if (state.pendingTotpSetups.get(uniqueId) != pending) {
                return AuthResult.TOTP_SETUP_REQUIRED;
            }
            if (code == null || !state.totp.verify(pending.setup().secret(), code)) {
                return authenticator.failedTotp(session.attemptKey(uniqueId), session);
            }
            String encryptedSecret = state.totp.encrypt(pending.setup().secret());
            state.totp.replaceTotpData(uniqueId, encryptedSecret, pending.setup().recoveryCodes());
            AuthRecord updated = record.withTotpSecret(encryptedSecret);
            state.replaceSession(uniqueId, session, session.with(updated, AuthStatus.AUTHENTICATED));
            state.pendingTotpSetups.remove(uniqueId, pending);
            state.events.callEvent(new TotpStateChangedEvent(uniqueId, updated.realName(), true));
            return AuthResult.TOTP_ENABLED;
        }
    }

    /** Код TOTP или одноразовый код восстановления. */
    private boolean verifyCodeOrRecovery(AuthRecord record, String code) {
        if (code == null) {
            return false;
        }
        String secret = record.totpSecret();
        try {
            if (secret != null && !secret.isBlank() && state.totp.verify(state.totp.decrypt(secret), code)) {
                return true;
            }
        } catch (RuntimeException ignored) {
            // Повреждённый зашифрованный секрет не должен закрывать путь через коды восстановления.
        }
        return state.totp.consumeRecoveryCode(record.uniqueId(), code);
    }

    /** Внешний источник отвечает «неверный пароль» и на неверный код: для игрока это неверный код. */
    private static AuthResult asTotpFailure(AuthResult result) {
        return result == AuthResult.INVALID_PASSWORD ? AuthResult.TOTP_INVALID : result;
    }
}
