package ru.privatenull.pnauth.service.core

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.event.UserAuthenticatedEvent
import ru.privatenull.pnauth.security.password.PasswordHasher
import ru.privatenull.pnauth.storage.AuthRecord
import java.util.UUID

/**
 * Общие шаги входа: проверка пароля, штраф за ошибку, перевод сессии в «вошёл».
 * Ими пользуются вход по паролю, по TOTP, принудительный вход и продолжение после проверки.
 */
internal class Authenticator(private val state: AuthState) {
    /** Пароль подходит по длине и совпадает с хешем записи. */
    fun passwordMatches(password: String, record: AuthRecord): Boolean =
        password.length <= state.settings.maxPasswordLength && PasswordHasher.matches(password, record.passwordHash)

    fun isLocked(attemptKey: UUID): Boolean = state.failedAttempts.isLocked(attemptKey)

    fun isTotpLocked(attemptKey: UUID): Boolean = state.failedTotpAttempts.isLocked(attemptKey)

    /** Засчитывает неверный пароль; после лимита блокирует вход и, если включено, банит IP. */
    fun failedLogin(attemptKey: UUID, session: Session): AuthResult =
        if (penalize(state.failedAttempts, attemptKey, session)) AuthResult.LOCKED_OUT else AuthResult.INVALID_PASSWORD

    /** Засчитывает неверный код TOTP по тем же правилам, что и [failedLogin]. */
    fun failedTotp(attemptKey: UUID, session: Session): AuthResult =
        if (penalize(state.failedTotpAttempts, attemptKey, session)) AuthResult.LOCKED_OUT else AuthResult.TOTP_INVALID

    /** Переводит сессию в «вошёл», обновляет время входа и IP, сообщает событием. */
    fun authenticate(uniqueId: UUID, session: Session, cause: UserAuthenticatedEvent.Cause): AuthResult {
        if (state.closed.get() || state.sessions[uniqueId] !== session) return AuthResult.NOT_JOINED
        val stored = requireNotNull(session.record) { "Session has no account" }
        state.failedAttempts.remove(session.attemptKey(uniqueId))
        val identity = if (stored.uniqueId == uniqueId) stored else reassignIdentity(stored, uniqueId)
        val now = state.clock.millis()
        state.repository.updateLastLogin(uniqueId, now)
        if (session.ip != null) state.repository.updateLastIp(uniqueId, session.ip)
        val record = identity.withLogin(now, session.ip)
        state.replaceSession(uniqueId, session, session.with(record, AuthStatus.AUTHENTICATED))
        state.events.callEvent(UserAuthenticatedEvent(uniqueId, record.realName, cause))
        return AuthResult.SUCCESS
    }

    /** Привязывает аккаунт к новому UUID игрока, например при смене лицензионного режима. */
    fun reassignIdentity(record: AuthRecord, uniqueId: UUID): AuthRecord {
        check(state.repository.reassignUniqueId(record.uniqueId, uniqueId)) {
            "Could not bind account to the current player UUID"
        }
        return record.copy(uniqueId = uniqueId)
    }

    /** Перехеширует пароль, если настройки хеширования стали строже. */
    fun upgradePasswordHash(uniqueId: UUID, session: Session, password: String): Session {
        val record = requireNotNull(session.record) { "Session has no account" }
        if (!PasswordHasher.needsRehash(record.passwordHash, state.settings)) return session
        val upgraded = PasswordHasher.hash(password, state.settings)
        state.repository.updatePassword(record.uniqueId, upgraded)
        val replacement = session.with(record.withPasswordHash(upgraded))
        return if (state.sessions.replace(uniqueId, session, replacement)) replacement else session
    }

    private fun penalize(attempts: AuthAttempts, attemptKey: UUID, session: Session): Boolean {
        if (!attempts.fail(attemptKey)) return false
        if (state.features.banOnFailedLogin) state.bans.ban(session.ip, state.features.banDuration)
        return true
    }
}
