package ru.privatenull.pnauth.service.session

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.api.AuthUser
import ru.privatenull.pnauth.event.UserAuthenticatedEvent
import ru.privatenull.pnauth.event.UserJoinedEvent
import ru.privatenull.pnauth.event.UserLoggedOutEvent
import ru.privatenull.pnauth.event.UserQuitEvent
import ru.privatenull.pnauth.extension.AuthOperation
import ru.privatenull.pnauth.extension.AuthOperationContext
import ru.privatenull.pnauth.extension.AuthPhase
import ru.privatenull.pnauth.security.authority.CredentialAuthority
import ru.privatenull.pnauth.security.authority.CredentialDecision
import ru.privatenull.pnauth.service.core.AuthState
import ru.privatenull.pnauth.service.core.Authenticator
import ru.privatenull.pnauth.service.core.OperationGuard
import ru.privatenull.pnauth.service.core.Prepared
import ru.privatenull.pnauth.service.core.Session
import ru.privatenull.pnauth.service.core.await
import ru.privatenull.pnauth.service.core.normalizeUsername
import ru.privatenull.pnauth.service.core.toAuthResult
import ru.privatenull.pnauth.service.core.toRemoteRecord
import ru.privatenull.pnauth.storage.AuthRecord
import java.util.Optional
import java.util.UUID
import java.util.concurrent.CompletableFuture

/** Подключение, выход и вход по паролю. */
internal class SessionService(private val state: AuthState, private val guard: OperationGuard, private val authenticator: Authenticator) {
    fun status(uniqueId: UUID): AuthStatus = state.sessions[uniqueId]?.status ?: AuthStatus.NOT_LOADED

    fun user(uniqueId: UUID): Optional<AuthUser> = Optional.ofNullable(state.sessions[uniqueId]?.record?.toApiUser())

    fun isAuthenticated(uniqueId: UUID): Boolean = status(uniqueId) == AuthStatus.AUTHENTICATED

    /**
     * Загружает аккаунт игрока при входе на сервер и решает, нужен ли вход:
     * лицензионный игрок и игрок с того же IP в пределах срока сессии входят сразу.
     */
    fun onJoin(uniqueId: UUID, username: String, ip: String?): CompletableFuture<AuthStatus> {
        if (state.closed.get()) return CompletableFuture.failedFuture(IllegalStateException("pnAuth is closed"))
        val generation = state.withSession(uniqueId) {
            val next = state.generations.incrementAndGet()
            state.joining[uniqueId] = next
            state.sessions.remove(uniqueId)
            state.pendingTotpSetups.remove(uniqueId)
            next
        }
        val normalizedUsername = normalizeUsername(username)
        return state.async {
            var record = loadRecord(uniqueId, username, normalizedUsername)
            val trustedPremium = record != null && record.premium && state.features.premiumEnabled
            val restored = trustedPremium || (record != null && canRestoreByIp(record, ip))
            val status = when {
                record == null -> AuthStatus.UNREGISTERED
                !restored -> AuthStatus.UNAUTHENTICATED
                state.features.totpEnabled && !record.totpSecret.isNullOrBlank() -> AuthStatus.TOTP_PENDING
                else -> AuthStatus.AUTHENTICATED
            }
            if (restored && record!!.uniqueId != uniqueId) {
                record = authenticator.reassignIdentity(record, uniqueId)
            }
            val cause = if (trustedPremium) UserAuthenticatedEvent.Cause.PREMIUM else UserAuthenticatedEvent.Cause.SESSION
            if (install(uniqueId, generation, Session(generation, record, status, ip), username, cause)) {
                status
            } else {
                AuthStatus.NOT_LOADED
            }
        }
    }

    fun onQuit(uniqueId: UUID) {
        val departed = state.withSession(uniqueId) {
            state.joining.remove(uniqueId)
            state.pendingTotpSetups.remove(uniqueId)
            state.sessions.remove(uniqueId)
        }
        state.display.clear(uniqueId)
        state.platform?.dialogs?.closeAll(uniqueId)
        state.events.callEvent(UserQuitEvent(uniqueId, departed?.record?.realName ?: ""))
    }

    fun login(uniqueId: UUID, password: String): CompletableFuture<AuthResult> {
        val initial = state.sessions[uniqueId]
        val request = AuthOperationContext(
            AuthOperation.LOGIN,
            AuthPhase.REQUEST,
            uniqueId,
            initial?.record?.realName ?: "",
            initial?.ip,
            emptyMap(),
        )
        return guard.authenticateInTwoPhases(request, UserAuthenticatedEvent.Cause.PASSWORD) {
            prepareLogin(uniqueId, initial, password)
        }
    }

    fun logout(uniqueId: UUID): CompletableFuture<AuthResult> = guard.guarded(AuthOperation.LOGOUT, uniqueId) {
        val session = state.sessions[uniqueId] ?: return@guarded AuthResult.NOT_JOINED
        val record = session.record
        if (session.status != AuthStatus.AUTHENTICATED || record == null) return@guarded AuthResult.NOT_AUTHENTICATED
        state.pendingTotpSetups.remove(uniqueId)
        state.repository.updateLastIp(record.uniqueId, null)
        val loggedOut = record.copy(lastIp = null)
        state.replaceSession(uniqueId, session, session.with(loggedOut, AuthStatus.UNAUTHENTICATED))
        state.events.callEvent(UserLoggedOutEvent(uniqueId, loggedOut.realName))
        AuthResult.SUCCESS
    }

    /** Ищет аккаунт во внешнем источнике или в своей базе; заодно обновляет изменившееся имя. */
    private fun loadRecord(uniqueId: UUID, username: String, normalizedUsername: String): AuthRecord? {
        val authority = state.credentialAuthority
        if (authority != null) {
            val decision = authority.lookup(uniqueId, normalizedUsername).await()
            check(decision.status != CredentialDecision.Status.UNAVAILABLE) { "pnAuth Hub is unavailable" }
            return decision.toRemoteRecord(uniqueId, username, state.clock.millis())
        }
        var record = state.repository.findByUniqueId(uniqueId).orElse(null)
        if (record == null && normalizedUsername.isNotEmpty()) {
            record = state.repository.findByUsername(normalizedUsername).orElse(null)
        }
        if (record != null && record.username != normalizedUsername) {
            state.repository.updateUsername(uniqueId, normalizedUsername)
            record = record.withUsername(normalizedUsername, username)
        }
        return record
    }

    private fun canRestoreByIp(record: AuthRecord, ip: String?): Boolean {
        val lastLoginAt = record.lastLoginAt ?: return false
        if (!state.features.restoreSessionOnSameIp || ip == null || ip != record.lastIp) return false
        val age = state.clock.millis() - lastLoginAt
        return age >= 0 && age <= state.features.sessionLifetime.toMillis()
    }

    /** Ставит сессию, только если игрок не переподключился, пока грузился аккаунт. */
    private fun install(uniqueId: UUID, generation: Long, session: Session, username: String, cause: UserAuthenticatedEvent.Cause): Boolean =
        state.withSession(uniqueId) {
            if (state.closed.get() || state.joining[uniqueId] != generation) return@withSession false
            state.sessions[uniqueId] = session
            state.events.callEvent(UserJoinedEvent(uniqueId, username, session.ip ?: "", session.status))
            if (session.status == AuthStatus.AUTHENTICATED) {
                state.events.callEvent(UserAuthenticatedEvent(uniqueId, username, cause))
            }
            true
        }

    private fun prepareLogin(uniqueId: UUID, initial: Session?, password: String): Prepared {
        if (initial == null || state.sessions[uniqueId] !== initial) return Prepared.done(AuthResult.NOT_JOINED)
        val record = initial.record ?: return Prepared.done(AuthResult.NOT_REGISTERED)
        if (initial.status == AuthStatus.AUTHENTICATED) return Prepared.done(AuthResult.ALREADY_AUTHENTICATED)
        val authority = state.credentialAuthority
        return if (authority != null) {
            prepareRemoteLogin(authority, uniqueId, initial, record, password)
        } else {
            prepareLocalLogin(uniqueId, initial, password)
        }
    }

    private fun prepareRemoteLogin(authority: CredentialAuthority, uniqueId: UUID, session: Session, record: AuthRecord, password: String): Prepared {
        val decision = authority.verify(uniqueId, record.realName, password, session.ip).await()
        val result = decision.status.toAuthResult()
        if (result != AuthResult.SUCCESS && result != AuthResult.TOTP_REQUIRED) return Prepared.done(result)
        val remote = decision.toRemoteRecord(uniqueId, record.realName, state.clock.millis())
            ?: return Prepared.done(AuthResult.OPERATION_DENIED)
        val status = if (result == AuthResult.TOTP_REQUIRED) AuthStatus.TOTP_PENDING else session.status
        val updated = session.with(remote, status)
        state.replaceSession(uniqueId, session, updated)
        return if (result == AuthResult.TOTP_REQUIRED) Prepared.done(result) else Prepared.ready(updated)
    }

    private fun prepareLocalLogin(uniqueId: UUID, initial: Session, password: String): Prepared {
        // Событие другого узла могло отозвать сессию после смены пароля,
        // поэтому перед проверкой всегда читаем свежую запись из общей базы.
        val record = state.repository.findByUniqueId(uniqueId).orElse(null)
            ?: return Prepared.done(AuthResult.NOT_REGISTERED)
        var session = initial.with(record)
        state.replaceSession(uniqueId, initial, session)
        val attemptKey = session.attemptKey(uniqueId)
        if (authenticator.isLocked(attemptKey)) return Prepared.done(AuthResult.LOCKED_OUT)
        if (!authenticator.passwordMatches(password, record)) {
            return Prepared.done(authenticator.failedLogin(attemptKey, session))
        }
        session = authenticator.upgradePasswordHash(uniqueId, session, password)
        val current = session.record ?: record
        if (state.features.totpEnabled && !current.totpSecret.isNullOrBlank()) {
            state.replaceSession(uniqueId, session, session.with(current, AuthStatus.TOTP_PENDING))
            return Prepared.done(AuthResult.TOTP_REQUIRED)
        }
        return Prepared.ready(session)
    }
}
