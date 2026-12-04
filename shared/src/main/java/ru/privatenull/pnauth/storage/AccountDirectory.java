package ru.privatenull.pnauth.storage;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Что нужно командам администратора и уведомлениям: найти аккаунт и общие записи.
 * Своя база или, в режиме HUB, Hub. Вызовы могут ждать сеть: не из игрового потока.
 */
public interface AccountDirectory extends AddonStore {
    Optional<AuthRecord> findByUniqueId(UUID uniqueId);

    Optional<AuthRecord> findByUsername(String username);

    /** Аккаунты, зарегистрированные или последний раз входившие с этого IP. */
    List<AuthRecord> findByIp(String ip);
}
