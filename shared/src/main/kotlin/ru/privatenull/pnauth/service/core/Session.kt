package ru.privatenull.pnauth.service.core

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.api.TotpSetup
import ru.privatenull.pnauth.storage.AuthRecord
import java.util.UUID

/**
 * Состояние одного подключения игрока.
 *
 * [generation] растёт при каждом входе на сервер: операция, начатая для старого подключения,
 * не может изменить сессию нового.
 */
internal data class Session(val generation: Long, val record: AuthRecord?, val status: AuthStatus, val ip: String? = null) {
    /** Ключ счётчика неудачных попыток: аккаунт, а если его нет, то подключение. */
    fun attemptKey(uniqueId: UUID): UUID = record?.uniqueId ?: uniqueId

    fun with(record: AuthRecord?, status: AuthStatus = this.status): Session = copy(record = record, status = status)
}

/** Начатая, но ещё не подтверждённая настройка TOTP. */
internal data class PendingTotpSetup(val generation: Long, val setup: TotpSetup, val expiresAt: Long)

/**
 * Итог первой фазы входа (проверка пароля или кода).
 * Либо готовая [session] для второй фазы, либо окончательный [result].
 */
internal data class Prepared(val session: Session?, val result: AuthResult?) {
    companion object {
        fun ready(session: Session): Prepared = Prepared(session, null)

        fun done(result: AuthResult): Prepared = Prepared(null, result)
    }
}
