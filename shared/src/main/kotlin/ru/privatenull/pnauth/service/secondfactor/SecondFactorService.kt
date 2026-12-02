package ru.privatenull.pnauth.service.secondfactor

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.api.TotpSetup
import ru.privatenull.pnauth.event.TotpSetupStartedEvent
import ru.privatenull.pnauth.event.TotpStateChangedEvent
import ru.privatenull.pnauth.event.UserAuthenticatedEvent
import ru.privatenull.pnauth.extension.AuthOperation
import ru.privatenull.pnauth.extension.AuthOperationContext
import ru.privatenull.pnauth.extension.AuthPhase
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority
import ru.privatenull.pnauth.service.core.AuthState
import ru.privatenull.pnauth.service.core.Authenticator
import ru.privatenull.pnauth.service.core.OperationGuard
import ru.privatenull.pnauth.service.core.PendingTotpSetup
import ru.privatenull.pnauth.service.core.Prepared
import ru.privatenull.pnauth.service.core.Session
import ru.privatenull.pnauth.service.core.await
import ru.privatenull.pnauth.service.core.toAuthResult
import ru.privatenull.pnauth.storage.AuthRecord
import java.util.UUID
import java.util.concurrent.CompletableFuture

/** Второй фактор (TOTP): настройка, проверка кода при входе и отключение. */
internal class SecondFactorService(private val state: AuthState, private val guard: OperationGuard, private val authenticator: Authenticator) {
    /** Выдаёт секрет и коды восстановления; TOTP включится после [confirmTotpSetup]. */
    fun beginTotpSetup(uniqueId: UUID, password: String, issuer: String): CompletableFuture<TotpSetup> {
        val context = guard.context(AuthOperation.TOTP_SETUP, uniqueId)
        val remote = state.secondFactorAuthority
        if (remote != null) {
            return guard.guardedValue(context) {
                check(state.sessions[uniqueId]?.status == AuthStatus.AUTHENTICATED) { "Player is not authenticated" }
                remote.beginSetup(uniqueId, password, issuer).await()
            }
        }
        return guard.guardedValue(context) {
            val session = state.sessions[uniqueId]
            val record = session?.record
            check(session != null && record != null && session.status == AuthStatus.AUTHENTICATED) { "Player is not authenticated" }
            check(state.features.totpEnabled) { "TOTP is disabled" }
            check(record.totpSecret.isNullOrBlank()) { "TOTP is already enabled" }
            check(password.isNotBlank() && authenticator.passwordMatches(password, record)) { "Invalid password" }
            val secret = state.totp.generateSecret()
            val setup = TotpSetup(
                secret,
                state.totp.provisioningUri(issuer, record.realName, secret),
                state.totp.generateRecoveryCodes(state.features.recoveryCodesAmount),
            )
            val expiresAt = state.clock.millis() + state.features.totpSetupLifetime.toMillis()
            state.pendingTotpSetups[uniqueId] = PendingTotpSetup(session.generation, setup, expiresAt)
            state.events.callEvent(TotpSetupStartedEvent(uniqueId, record.realName))
            setup
        }
    }

    fun confirmTotpSetup(uniqueId: UUID, code: String): CompletableFuture<AuthResult> {
        val remote = state.secondFactorAuthority
        return guard.guarded(AuthOperation.TOTP_VERIFY, uniqueId) {
            if (remote != null) {
                val result = remote.confirmSetup(uniqueId, code).await().status.toAuthResult()
                if (result == AuthResult.SUCCESS) AuthResult.TOTP_ENABLED else result
            } else {
                confirmPendingSetup(uniqueId, code)
            }
        }
    }

    /** Код при входе. Если идёт настройка TOTP, код подтверждает её. */
    fun verifyTotp(uniqueId: UUID, code: String): CompletableFuture<AuthResult> {
        val remote = state.secondFactorAuthority
        if (remote != null) {
            return guard.guarded(AuthOperation.TOTP_VERIFY, uniqueId) {
                val session = state.sessions[uniqueId] ?: return@guarded AuthResult.NOT_JOINED
                if (session.status != AuthStatus.TOTP_PENDING || session.record == null) return@guarded AuthResult.TOTP_NOT_ENABLED
                val result = remote.verify(uniqueId, code).await().status.toAuthResult()
                if (result != AuthResult.SUCCESS) return@guarded result.asTotpFailure()
                authenticator.authenticate(uniqueId, session, UserAuthenticatedEvent.Cause.TOTP)
            }
        }
        if (state.pendingTotpSetups.containsKey(uniqueId)) return confirmTotpSetup(uniqueId, code)
        val initial = state.sessions[uniqueId]
        val request = AuthOperationContext(
            AuthOperation.TOTP_VERIFY,
            AuthPhase.REQUEST,
            uniqueId,
            initial?.record?.realName ?: "",
            initial?.ip,
            emptyMap(),
        )
        return guard.authenticateInTwoPhases(request, UserAuthenticatedEvent.Cause.TOTP) {
            prepareVerification(uniqueId, initial, code)
        }
    }

    fun disableTotp(uniqueId: UUID, password: String, code: String): CompletableFuture<AuthResult> {
        val remote = state.secondFactorAuthority
        return guard.guarded(AuthOperation.TOTP_DISABLE, uniqueId) {
            if (remote != null) disableRemote(remote, uniqueId, password, code) else disableLocal(uniqueId, password, code)
        }
    }

    private fun disableRemote(remote: SecondFactorAuthority, uniqueId: UUID, password: String, code: String): AuthResult {
        val session = state.sessions[uniqueId] ?: return AuthResult.NOT_JOINED
        val record = session.record
        if (session.status != AuthStatus.AUTHENTICATED || record == null) return AuthResult.NOT_AUTHENTICATED
        val result = remote.disable(uniqueId, password, code).await().status.toAuthResult()
        if (result != AuthResult.SUCCESS) return result.asTotpFailure()
        return completeDisable(uniqueId, session, record)
    }

    private fun disableLocal(uniqueId: UUID, password: String, code: String): AuthResult {
        val session = state.sessions[uniqueId] ?: return AuthResult.NOT_JOINED
        val record = session.record ?: return AuthResult.NOT_JOINED
        if (session.status != AuthStatus.AUTHENTICATED) return AuthResult.NOT_AUTHENTICATED
        if (record.totpSecret.isNullOrBlank()) return AuthResult.TOTP_NOT_ENABLED
        val attemptKey = session.attemptKey(uniqueId)
        if (authenticator.isTotpLocked(attemptKey)) return AuthResult.LOCKED_OUT
        if (password.isBlank() || !authenticator.passwordMatches(password, record)) return AuthResult.INVALID_PASSWORD
        if (!verifyCodeOrRecovery(record, code)) return authenticator.failedTotp(attemptKey, session)
        state.totp.clearTotpData(record.uniqueId)
        state.failedTotpAttempts.remove(attemptKey)
        return completeDisable(uniqueId, session, record)
    }

    private fun completeDisable(uniqueId: UUID, session: Session, record: AuthRecord): AuthResult {
        state.replaceSession(uniqueId, session, session.with(record.withTotpSecret(null)))
        state.events.callEvent(TotpStateChangedEvent(uniqueId, record.realName, false))
        return AuthResult.TOTP_DISABLED
    }

    private fun prepareVerification(uniqueId: UUID, initial: Session?, code: String): Prepared {
        if (initial == null || state.sessions[uniqueId] !== initial) return Prepared.done(AuthResult.NOT_JOINED)
        val record = initial.record ?: return Prepared.done(AuthResult.NOT_JOINED)
        if (initial.status != AuthStatus.TOTP_PENDING) return Prepared.done(AuthResult.TOTP_NOT_ENABLED)
        val attemptKey = initial.attemptKey(uniqueId)
        if (authenticator.isTotpLocked(attemptKey)) return Prepared.done(AuthResult.LOCKED_OUT)
        if (!verifyCodeOrRecovery(record, code)) return Prepared.done(authenticator.failedTotp(attemptKey, initial))
        state.failedTotpAttempts.remove(attemptKey)
        return Prepared.ready(initial)
    }

    private fun confirmPendingSetup(uniqueId: UUID, code: String?): AuthResult {
        val pending = state.pendingTotpSetups[uniqueId]
        val session = state.sessions[uniqueId]
        val record = session?.record
        if (pending == null || session == null || record == null || session.status != AuthStatus.AUTHENTICATED ||
            pending.generation != session.generation || pending.expiresAt <= state.clock.millis()
        ) {
            if (pending != null) state.pendingTotpSetups.remove(uniqueId, pending)
            return AuthResult.TOTP_SETUP_REQUIRED
        }
        synchronized(pending) {
            if (state.pendingTotpSetups[uniqueId] !== pending) return AuthResult.TOTP_SETUP_REQUIRED
            if (code == null || !state.totp.verify(pending.setup.secret, code)) {
                return authenticator.failedTotp(session.attemptKey(uniqueId), session)
            }
            val encryptedSecret = state.totp.encrypt(pending.setup.secret)
            state.totp.replaceTotpData(uniqueId, encryptedSecret, pending.setup.recoveryCodes)
            val updated = record.withTotpSecret(encryptedSecret)
            state.replaceSession(uniqueId, session, session.with(updated, AuthStatus.AUTHENTICATED))
            state.pendingTotpSetups.remove(uniqueId, pending)
            state.events.callEvent(TotpStateChangedEvent(uniqueId, updated.realName, true))
            return AuthResult.TOTP_ENABLED
        }
    }

    /** Код TOTP или одноразовый код восстановления. */
    private fun verifyCodeOrRecovery(record: AuthRecord, code: String?): Boolean {
        if (code == null) return false
        val secret = record.totpSecret
        try {
            if (!secret.isNullOrBlank() && state.totp.verify(state.totp.decrypt(secret), code)) return true
        } catch (ignored: RuntimeException) {
            // Повреждённый зашифрованный секрет не должен закрывать путь через коды восстановления.
        }
        return state.totp.consumeRecoveryCode(record.uniqueId, code)
    }

    /** Внешний источник отвечает «неверный пароль» и на неверный код: для игрока это неверный код. */
    private fun AuthResult.asTotpFailure(): AuthResult = if (this == AuthResult.INVALID_PASSWORD) AuthResult.TOTP_INVALID else this
}
