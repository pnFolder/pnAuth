package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.UUID;

/**
 * Состояние одного подключения игрока.
 *
 * {@code generation} растёт при каждом входе на сервер: операция, начатая для старого подключения,
 * не может изменить сессию нового.
 */
public record Session(long generation, AuthRecord record, AuthStatus status, String ip) {
    public Session(long generation, AuthRecord record, AuthStatus status) {
        this(generation, record, status, null);
    }

    /** Ключ счётчика неудачных попыток: аккаунт, а если его нет, то подключение. */
    public UUID attemptKey(UUID uniqueId) {
        return record != null ? record.uniqueId() : uniqueId;
    }

    public Session with(AuthRecord record, AuthStatus status) {
        return new Session(generation, record, status, ip);
    }

    public Session with(AuthRecord record) {
        return with(record, status);
    }
}
