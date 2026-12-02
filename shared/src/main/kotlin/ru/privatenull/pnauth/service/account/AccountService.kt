package ru.privatenull.pnauth.service.account

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.event.PasswordChangedEvent
import ru.privatenull.pnauth.event.PremiumStateChangedEvent
import ru.privatenull.pnauth.event.UserAuthenticatedEvent
import ru.privatenull.pnauth.event.UserRegisteredEvent
import ru.privatenull.pnauth.event.UserUnregisteredEvent
import ru.privatenull.pnauth.extension.AuthOperation
import ru.privatenull.pnauth.extension.AuthOperationContext
import ru.privatenull.pnauth.security.authority.CredentialAuthority
import ru.privatenull.pnauth.security.password.PasswordHasher
import ru.privatenull.pnauth.service.core.AuthState
import ru.privatenull.pnauth.service.core.Authenticator
import ru.privatenull.pnauth.service.core.OperationGuard
import ru.privatenull.pnauth.service.core.Session
import ru.privatenull.pnauth.service.core.await
import ru.privatenull.pnauth.service.core.normalizeUsername
import ru.privatenull.pnauth.service.core.toAuthResult
import ru.privatenull.pnauth.service.core.toRemoteRecord
import ru.privatenull.pnauth.storage.AuthRecord
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * Регистрация, смена пароля, удаление аккаунта и команды администратора.
 *
 * Каждая операция работает либо с внешним источником (Hub), либо со своей базой:
 * ветки разнесены по методам `...Remote` и `...Local`.
 */
internal class AccountService(private val state: AuthState, private val guard: OperationGuard, private val authenticator: Authenticator) {
    fun register(uniqueId: UUID, username: String, password: String, confirmation: String): CompletableFuture<AuthResult> {
        val context = AuthOperationContext(AuthOperation.REGISTER, uniqueId, username, state.sessions[uniqueId]?.ip, emptyMap())
        return guard.guarded(context) {
            val session = state.sessions[uniqueId] ?: return@guarded AuthResult.NOT_JOINED
            if (session.record != null) return@guarded AuthResult.ALREADY_REGISTERED
            if (!state.settings.isPasswordValid(password)) return@guarded AuthResult.INVALID_PASSWORD_FORMAT
            if (password != confirmation) return@guarded AuthResult.PASSWORDS_DO_NOT_MATCH
            val normalizedUsername = normalizeUsername(username)
            if (!state.settings.isUsernameValid(normalizedUsername)) return@guarded AuthResult.INVALID_USERNAME
            val authority = state.credentialAuthority
            if (authority != null) {
                registerRemote(authority, uniqueId, username, password, session)
            } else {
                registerLocal(uniqueId, username, normalizedUsername, password, session)
            }
        }
    }

    fun changePassword(uniqueId: UUID, oldPassword: String, newPassword: String): CompletableFuture<AuthResult> =
        guard.guarded(AuthOperation.CHANGE_PASSWORD, uniqueId) {
            val session = state.sessions[uniqueId] ?: return@guarded AuthResult.NOT_JOINED
            val record = session.record
            if (session.status != AuthStatus.AUTHENTICATED || record == null) return@guarded AuthResult.NOT_AUTHENTICATED
            val authority = state.credentialAuthority
            if (authority != null) {
                if (!state.settings.isPasswordValid(newPassword)) return@guarded AuthResult.INVALID_PASSWORD_FORMAT
                val result = authority.changePassword(uniqueId, oldPassword, newPassword).await().status.toAuthResult()
                if (result == AuthResult.SUCCESS) {
                    state.revokeClusterSession(uniqueId)
                    state.events.callEvent(PasswordChangedEvent(uniqueId, record.realName, false))
                }
                return@guarded result
            }
            if (!PasswordHasher.matches(oldPassword, record.passwordHash)) return@guarded AuthResult.INVALID_PASSWORD
            if (!state.settings.isPasswordValid(newPassword)) return@guarded AuthResult.INVALID_PASSWORD_FORMAT
            val passwordHash = PasswordHasher.hash(newPassword, state.settings)
            state.repository.updatePassword(uniqueId, passwordHash)
            state.repository.updateLastIp(uniqueId, null)
            val updated = record.copy(passwordHash = passwordHash, lastIp = null)
            // Смена пароля отзывает текущую сессию: следующий вход уже по новому паролю.
            state.replaceSession(uniqueId, session, session.with(updated, AuthStatus.UNAUTHENTICATED))
            state.events.callEvent(PasswordChangedEvent(uniqueId, updated.realName, false))
            AuthResult.SUCCESS
        }

    fun isPremium(username: String): CompletableFuture<Boolean> {
        state.centralAccountAuthority?.let { return it.isPremium(username).toCompletableFuture() }
        return state.async {
            state.repository.findByUsername(normalizeUsername(username)).map { it.premium }.orElse(false)
        }
    }

    /** Удаление аккаунта самим игроком: нужен пароль. */
    fun unregister(uniqueId: UUID, password: String): CompletableFuture<AuthResult> = guard.guarded(AuthOperation.UNREGISTER, uniqueId) {
        val session = state.sessions[uniqueId] ?: return@guarded AuthResult.NOT_JOINED
        val record = session.record ?: return@guarded AuthResult.NOT_JOINED
        if (session.status != AuthStatus.AUTHENTICATED) return@guarded AuthResult.NOT_AUTHENTICATED
        state.centralAccountAuthority?.let { authority ->
            val result = authority.unregister(uniqueId, password).await().status.toAuthResult()
            if (result == AuthResult.SUCCESS) {
                state.invalidateClusterSession(uniqueId)
                state.events.callEvent(UserUnregisteredEvent(uniqueId, record.realName, false))
            }
            return@guarded result
        }
        val attemptKey = session.attemptKey(uniqueId)
        if (authenticator.isLocked(attemptKey)) return@guarded AuthResult.LOCKED_OUT
        if (!authenticator.passwordMatches(password, record)) return@guarded authenticator.failedLogin(attemptKey, session)
        state.repository.deleteByUniqueId(uniqueId)
        state.forget(uniqueId)
        state.events.callEvent(UserUnregisteredEvent(uniqueId, record.realName, false))
        AuthResult.SUCCESS
    }

    /** Удаление аккаунта администратором по имени. */
    fun unregister(username: String): CompletableFuture<AuthResult> = guard.guarded(guard.adminContext(AuthOperation.ADMIN_UNREGISTER, username)) {
        state.centralAccountAuthority?.let { authority ->
            val decision = authority.adminUnregister(username).await()
            val result = decision.status.toAuthResult()
            if (result == AuthResult.SUCCESS && decision.uniqueId != null) {
                state.invalidateClusterSession(decision.uniqueId)
                state.events.callEvent(UserUnregisteredEvent(decision.uniqueId, decision.username, true))
            }
            return@guarded result
        }
        val record = findByName(username) ?: return@guarded AuthResult.PLAYER_NOT_FOUND
        state.repository.deleteByUniqueId(record.uniqueId)
        state.forget(record.uniqueId)
        state.events.callEvent(UserUnregisteredEvent(record.uniqueId, record.realName, true))
        AuthResult.SUCCESS
    }

    fun adminChangePassword(username: String, newPassword: String): CompletableFuture<AuthResult> =
        guard.guarded(guard.adminContext(AuthOperation.ADMIN_CHANGE_PASSWORD, username)) {
            state.centralAccountAuthority?.let { authority ->
                val decision = authority.adminChangePassword(username, newPassword).await()
                val result = decision.status.toAuthResult()
                if (result == AuthResult.SUCCESS && decision.uniqueId != null) {
                    state.events.callEvent(PasswordChangedEvent(decision.uniqueId, decision.username, true))
                }
                return@guarded result
            }
            val record = findByName(username) ?: return@guarded AuthResult.PLAYER_NOT_FOUND
            if (!state.settings.isPasswordValid(newPassword)) return@guarded AuthResult.INVALID_PASSWORD_FORMAT
            val passwordHash = PasswordHasher.hash(newPassword, state.settings)
            state.repository.updatePassword(record.uniqueId, passwordHash)
            state.repository.updateLastIp(record.uniqueId, null)
            updateOnlineRecord(record.copy(passwordHash = passwordHash, lastIp = null))
            state.events.callEvent(PasswordChangedEvent(record.uniqueId, record.realName, true))
            AuthResult.SUCCESS
        }

    fun forceRegister(username: String, password: String): CompletableFuture<AuthResult> =
        guard.guarded(guard.adminContext(AuthOperation.ADMIN_FORCE_REGISTER, username)) {
            state.centralAccountAuthority?.let { authority ->
                val decision = authority.forceRegister(username, password).await()
                val result = decision.status.toAuthResult()
                if (result == AuthResult.SUCCESS && decision.uniqueId != null) {
                    state.events.callEvent(UserRegisteredEvent(decision.uniqueId, decision.username, "", true))
                }
                return@guarded result
            }
            val normalizedUsername = normalizeUsername(username)
            if (!state.settings.isUsernameValid(normalizedUsername)) return@guarded AuthResult.INVALID_USERNAME
            if (!state.settings.isPasswordValid(password)) return@guarded AuthResult.INVALID_PASSWORD_FORMAT
            if (state.repository.findByUsername(normalizedUsername).isPresent) return@guarded AuthResult.ALREADY_REGISTERED
            val uniqueId = offlineUniqueId(username)
            if (state.repository.findByUniqueId(uniqueId).isPresent) return@guarded AuthResult.ALREADY_REGISTERED
            val record = AuthRecord(
                uniqueId = uniqueId,
                username = normalizedUsername,
                realName = username,
                passwordHash = PasswordHasher.hash(password, state.settings),
                registeredAt = state.clock.millis(),
                lastLoginAt = null,
            )
            if (!state.repository.create(record)) return@guarded AuthResult.ALREADY_REGISTERED
            val ip = state.sessions[uniqueId]?.ip ?: ""
            state.events.callEvent(UserRegisteredEvent(uniqueId, record.realName, ip, true))
            AuthResult.SUCCESS
        }

    /** Пускает подключённого игрока без пароля. */
    fun forceLogin(username: String): CompletableFuture<AuthResult> = guard.guarded(guard.adminContext(AuthOperation.ADMIN_FORCE_LOGIN, username)) {
        val entry = state.sessions.entries.firstOrNull { (_, session) ->
            session.record?.username.equals(username, ignoreCase = true)
        } ?: return@guarded AuthResult.PLAYER_NOT_FOUND
        if (entry.value.status == AuthStatus.AUTHENTICATED) {
            AuthResult.ALREADY_AUTHENTICATED
        } else {
            authenticator.authenticate(entry.key, entry.value, UserAuthenticatedEvent.Cause.ADMIN)
        }
    }

    /** Переключает лицензионный режим аккаунта по имени (команда администратора). */
    fun togglePremium(username: String): CompletableFuture<AuthResult> = guard.guarded(guard.adminContext(AuthOperation.PREMIUM_CHANGE, username)) {
        state.centralAccountAuthority?.let { authority ->
            val decision = authority.togglePremium(username).await()
            val result = decision.status.toAuthResult()
            if (result == AuthResult.SUCCESS && decision.uniqueId != null) {
                state.events.callEvent(PremiumStateChangedEvent(decision.uniqueId, decision.username, decision.premium))
            }
            return@guarded result
        }
        findByName(username)?.let(::togglePremiumLocal) ?: AuthResult.PLAYER_NOT_FOUND
    }

    /** Переключает лицензионный режим своего аккаунта. */
    fun togglePremium(uniqueId: UUID): CompletableFuture<AuthResult> {
        val session = state.sessions[uniqueId]
        val username = session?.record?.realName ?: ""
        val context = AuthOperationContext(AuthOperation.PREMIUM_CHANGE, uniqueId, username, session?.ip, emptyMap())
        return guard.guarded(context) {
            state.centralAccountAuthority?.let { authority ->
                val decision = authority.togglePremium(username).await()
                val result = decision.status.toAuthResult()
                if (result == AuthResult.SUCCESS) {
                    state.events.callEvent(PremiumStateChangedEvent(uniqueId, username, decision.premium))
                }
                return@guarded result
            }
            state.repository.findByUniqueId(uniqueId).map(::togglePremiumLocal).orElse(AuthResult.PLAYER_NOT_FOUND)
        }
    }

    private fun registerRemote(authority: CredentialAuthority, uniqueId: UUID, username: String, password: String, session: Session): AuthResult {
        val decision = authority.register(uniqueId, username, password, session.ip).await()
        val result = decision.status.toAuthResult()
        if (result != AuthResult.SUCCESS) return result
        val record = decision.toRemoteRecord(uniqueId, username, state.clock.millis()) ?: return AuthResult.OPERATION_DENIED
        return completeRegistration(uniqueId, session, record)
    }

    private fun registerLocal(uniqueId: UUID, username: String, normalizedUsername: String, password: String, session: Session): AuthResult {
        if (state.repository.findByUsername(normalizedUsername).isPresent) return AuthResult.USERNAME_TAKEN
        val now = state.clock.millis()
        val record = AuthRecord(
            uniqueId = uniqueId,
            username = normalizedUsername,
            realName = username,
            passwordHash = PasswordHasher.hash(password, state.settings),
            registeredAt = now,
            lastLoginAt = now,
            registeredIp = session.ip,
            lastIp = session.ip,
        )
        if (!state.repository.create(record)) {
            val exists = state.repository.findByUniqueId(uniqueId).isPresent
            return if (exists) AuthResult.ALREADY_REGISTERED else AuthResult.USERNAME_TAKEN
        }
        return completeRegistration(uniqueId, session, record)
    }

    /** После регистрации игрок сразу считается вошедшим. */
    private fun completeRegistration(uniqueId: UUID, session: Session, record: AuthRecord): AuthResult {
        state.replaceSession(uniqueId, session, session.with(record, AuthStatus.AUTHENTICATED))
        state.events.callEvent(UserRegisteredEvent(uniqueId, record.realName, session.ip ?: "", false))
        state.events.callEvent(UserAuthenticatedEvent(uniqueId, record.realName, UserAuthenticatedEvent.Cause.REGISTER))
        return AuthResult.SUCCESS
    }

    private fun togglePremiumLocal(record: AuthRecord): AuthResult {
        val premium = !record.premium
        state.repository.updatePremium(record.uniqueId, premium)
        updateOnlineRecord(record.withPremium(premium))
        state.events.callEvent(PremiumStateChangedEvent(record.uniqueId, record.realName, premium))
        return AuthResult.SUCCESS
    }

    /** Если владелец аккаунта сейчас на сервере, подменяет запись в его сессии, не трогая статус. */
    private fun updateOnlineRecord(record: AuthRecord) {
        val session = state.sessions[record.uniqueId] ?: return
        state.replaceSession(record.uniqueId, session, session.with(record))
    }

    private fun findByName(username: String): AuthRecord? = state.repository.findByUsername(normalizeUsername(username)).orElse(null)

    private companion object {
        /** UUID, который Minecraft выдаёт игроку без лицензии. */
        fun offlineUniqueId(username: String): UUID = UUID.nameUUIDFromBytes("OfflinePlayer:$username".toByteArray(StandardCharsets.UTF_8))
    }
}
