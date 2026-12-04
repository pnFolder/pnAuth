package ru.privatenull.pnauth.storage;

import ru.privatenull.pnauth.api.DialogPreference;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface AuthRepository extends AccountDirectory, AutoCloseable {
    Optional<AuthRecord> findByUniqueId(UUID uniqueId);

    Optional<AuthRecord> findByUsername(String username);

    boolean create(AuthRecord record);

    boolean updateUsername(UUID uniqueId, String username);

    /** Moves an account to the UUID currently assigned by the proxy. */
    default boolean reassignUniqueId(UUID previousUniqueId, UUID currentUniqueId) {
        return previousUniqueId.equals(currentUniqueId);
    }

    void updateLastLogin(UUID uniqueId, long timestamp);

    void updatePassword(UUID uniqueId, PasswordHash passwordHash);

    default void updateLastIp(UUID uniqueId, String ip) {
    }

    default void updatePremium(UUID uniqueId, boolean premium) {
    }

    default void updateTotpSecret(UUID uniqueId, String encryptedSecret) {
    }

    default void updateDialogPreference(UUID uniqueId, DialogPreference preference) {
    }

    default long countRegisteredIp(String ip) {
        return 0;
    }

    default List<AuthRecord> findAll() {
        return Collections.emptyList();
    }

    /** Аккаунты, зарегистрированные или последний раз входившие с этого IP. */
    default List<AuthRecord> findByIp(String ip) {
        return findAll().stream()
                .filter(record -> ip.equals(record.registeredIp()) || ip.equals(record.lastIp()))
                .toList();
    }

    /** Хеши резервных 2FA-кодов всех аккаунтов: для резервной копии. */
    default Map<UUID, List<String>> findAllRecoveryCodes() {
        return Collections.emptyMap();
    }

    /** Строка данных дополнений (привязки ботов и т.п.). */
    record AddonRow(String namespace, String owner, String key, String value, Long expiresAt, long updatedAt) {
    }

    /** Все данные дополнений: для резервной копии. */
    default List<AddonRow> findAllAddonData() {
        return Collections.emptyList();
    }

    default void deleteByUniqueId(UUID uniqueId) {
    }

    default void clearRecoveryCodes(UUID uniqueId) {
    }

    default void addRecoveryCode(UUID uniqueId, String codeHash) {
    }

    default boolean consumeRecoveryCode(UUID uniqueId, String codeHash) {
        return false;
    }

    /** Replaces the encrypted TOTP secret and recovery-code hashes as one logical operation. */
    default void replaceTotpData(UUID uniqueId, String encryptedSecret, List<String> recoveryCodeHashes) {
        updateTotpSecret(uniqueId, encryptedSecret);
        clearRecoveryCodes(uniqueId);
        for (String thisCodeHash : recoveryCodeHashes) {
            addRecoveryCode(uniqueId, thisCodeHash);
        }
    }

    /** Removes the encrypted TOTP secret and all recovery-code hashes as one logical operation. */
    default void clearTotpData(UUID uniqueId) {
        updateTotpSecret(uniqueId, null);
        clearRecoveryCodes(uniqueId);
    }

    default Optional<String> findAddonData(String namespace, String owner, String key, long nowMillis) {
        return Optional.empty();
    }

    default Map<String, String> findAddonEntries(String namespace, String owner, long nowMillis) {
        return Collections.emptyMap();
    }

    default void putAddonData(
            String namespace,
            String owner,
            String key,
            String value,
            Long expiresAt,
            long updatedAt
    ) {
    }

    default boolean deleteAddonData(String namespace, String owner, String key) {
        return false;
    }

    default void pruneExpiredAddonData(long nowMillis) {
    }

    /**
     * Atomically takes the key when it is free, expired or already holds {@code value}.
     * Returns who holds it afterwards: {@code value} means the claim succeeded.
     */
    default String claimAddonData(String namespace, String owner, String key, String value, long expiresAt, long nowMillis) {
        synchronized (this) {
            Optional<String> held = findAddonData(namespace, owner, key, nowMillis);
            if (held.isPresent() && !held.get().equals(value)) {
                return held.get();
            }
            putAddonData(namespace, owner, key, value, expiresAt, nowMillis);
            return value;
        }
    }

    /** Deletes the key only while it still holds {@code value}. */
    default boolean releaseAddonData(String namespace, String owner, String key, String value, long nowMillis) {
        synchronized (this) {
            return findAddonData(namespace, owner, key, nowMillis).filter(value::equals).isPresent()
                && deleteAddonData(namespace, owner, key);
        }
    }

    @Override
    default void close() {
    }
}
