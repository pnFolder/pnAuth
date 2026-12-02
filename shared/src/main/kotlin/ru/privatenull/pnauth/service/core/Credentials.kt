package ru.privatenull.pnauth.service.core

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.DialogPreference
import ru.privatenull.pnauth.security.authority.CredentialDecision
import ru.privatenull.pnauth.storage.AuthRecord
import ru.privatenull.pnauth.storage.PasswordHash
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CompletionStage

/** Имя аккаунта в базе: без пробелов по краям и в нижнем регистре. */
internal fun normalizeUsername(username: String?): String = username?.trim()?.lowercase(Locale.ROOT) ?: ""

/** Случайный 256-битный ключ для шифрования секретов TOTP, если свой ключ не задан. */
internal fun randomKey(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }

/** Ждёт ответ внешнего источника; вызывается только из рабочих потоков pnAuth. */
internal fun <T> CompletionStage<T>.await(): T = toCompletableFuture().join()

/** Перевод ответа внешнего источника учётных данных в результат pnAuth. */
internal fun CredentialDecision.Status.toAuthResult(): AuthResult = when (this) {
    CredentialDecision.Status.SUCCESS -> AuthResult.SUCCESS

    CredentialDecision.Status.TOTP_REQUIRED -> AuthResult.TOTP_REQUIRED

    CredentialDecision.Status.NOT_REGISTERED -> AuthResult.NOT_REGISTERED

    CredentialDecision.Status.ALREADY_REGISTERED,
    CredentialDecision.Status.REGISTERED,
    -> AuthResult.ALREADY_REGISTERED

    CredentialDecision.Status.INVALID_CREDENTIALS -> AuthResult.INVALID_PASSWORD

    CredentialDecision.Status.INVALID_NEW_PASSWORD -> AuthResult.INVALID_PASSWORD_FORMAT

    CredentialDecision.Status.LOCKED_OUT -> AuthResult.LOCKED_OUT

    CredentialDecision.Status.TOTP_INVALID -> AuthResult.TOTP_INVALID

    CredentialDecision.Status.TOTP_NOT_ENABLED -> AuthResult.TOTP_NOT_ENABLED

    CredentialDecision.Status.TOTP_ALREADY_ENABLED -> AuthResult.TOTP_ALREADY_ENABLED

    CredentialDecision.Status.TOTP_SETUP_REQUIRED -> AuthResult.TOTP_SETUP_REQUIRED

    CredentialDecision.Status.PLAYER_NOT_FOUND -> AuthResult.PLAYER_NOT_FOUND

    CredentialDecision.Status.INVALID_REQUEST,
    CredentialDecision.Status.UNAVAILABLE,
    -> AuthResult.OPERATION_DENIED
}

/**
 * Локальная копия аккаунта, который хранит внешний источник.
 * Пароля в ней нет: проверяет его сам источник. `null`, если источник не подтвердил аккаунт.
 */
internal fun CredentialDecision.toRemoteRecord(uniqueId: UUID, fallbackUsername: String, now: Long): AuthRecord? {
    if (status != CredentialDecision.Status.SUCCESS &&
        status != CredentialDecision.Status.REGISTERED &&
        status != CredentialDecision.Status.TOTP_REQUIRED
    ) {
        return null
    }
    val name = username.ifBlank { fallbackUsername }
    return AuthRecord(
        uniqueId = this.uniqueId ?: uniqueId,
        username = normalizeUsername(name),
        realName = name,
        passwordHash = REMOTE_PASSWORD,
        registeredAt = now,
        lastLoginAt = null,
        premium = premium,
        totpSecret = if (totpEnabled) REMOTE_MARKER else null,
        dialogPreference = DialogPreference.AUTO,
    )
}

private const val REMOTE_MARKER = "REMOTE"
private val REMOTE_PASSWORD = PasswordHash(REMOTE_MARKER, "", "", 0)
