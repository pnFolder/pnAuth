package ru.privatenull.pnauth.api;

import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Namespace-scoped asynchronous key-value storage for external pnAuth addons.
 *
 * <p>Values are persisted transparently either in the configured database (for standalone, shared-database,
 * and Redis clusters) or through the central pnAuth Hub in {@code HUB} cluster mode.
 */
public interface AddonStorage {
    /** Returns the namespace identifying this addon storage partition. */
    String namespace();

    /** Reads a value stored under the specified owner and key. */
    CompletableFuture<Optional<String>> get(String owner, String key);

    /** Reads a value stored for the given player UUID and key. */
    default CompletableFuture<Optional<String>> get(UUID owner, String key) {
        return get(owner.toString(), key);
    }

    /** Reads a global (non-owner-scoped) value stored under the given key. */
    default CompletableFuture<Optional<String>> get(String key) {
        return get("", key);
    }

    /** Reads all non-expired key-value pairs stored for the specified owner. */
    CompletableFuture<Map<String, String>> entries(String owner);

    /** Reads all non-expired key-value pairs stored for the given player UUID. */
    default CompletableFuture<Map<String, String>> entries(UUID owner) {
        return entries(owner.toString());
    }

    /**
     * Stores or replaces a value under the given owner and key with an optional time-to-live.
     *
     * @param ttl expiration duration, or {@code null} for persistent entries without expiration
     */
    CompletableFuture<Void> put(String owner, String key, String value, Duration ttl);

    /** Stores or replaces a persistent value under the specified owner and key. */
    default CompletableFuture<Void> put(String owner, String key, String value) {
        return put(owner, key, value, null);
    }

    /** Stores or replaces a value for the given player UUID and key with an optional time-to-live. */
    default CompletableFuture<Void> put(UUID owner, String key, String value, Duration ttl) {
        return put(owner.toString(), key, value, ttl);
    }

    /** Stores or replaces a persistent value for the given player UUID and key. */
    default CompletableFuture<Void> put(UUID owner, String key, String value) {
        return put(owner.toString(), key, value, null);
    }

    /** Stores or replaces a global (non-owner-scoped) value with an optional time-to-live. */
    default CompletableFuture<Void> put(String key, String value, Duration ttl) {
        return put("", key, value, ttl);
    }

    /** Stores or replaces a global (non-owner-scoped) persistent value. */
    default CompletableFuture<Void> put(String key, String value) {
        return put("", key, value, null);
    }

    /** Deletes the value stored under the specified owner and key, returning {@code true} if an entry existed. */
    CompletableFuture<Boolean> delete(String owner, String key);

    /** Deletes the value stored for the given player UUID and key. */
    default CompletableFuture<Boolean> delete(UUID owner, String key) {
        return delete(owner.toString(), key);
    }

    /** Deletes a global (non-owner-scoped) value stored under the given key. */
    default CompletableFuture<Boolean> delete(String key) {
        return delete("", key);
    }

    /** Encodes and stores raw bytes under the given owner and key with an optional time-to-live. */
    default CompletableFuture<Void> putBytes(String owner, String key, byte[] value, Duration ttl) {
        Objects.requireNonNull(value, "value");
        return put(owner, key, Base64.getEncoder().encodeToString(value), ttl);
    }

    /** Encodes and stores persistent raw bytes under the given owner and key. */
    default CompletableFuture<Void> putBytes(String owner, String key, byte[] value) {
        return putBytes(owner, key, value, null);
    }

    /** Encodes and stores raw bytes for the given player UUID and key with an optional time-to-live. */
    default CompletableFuture<Void> putBytes(UUID owner, String key, byte[] value, Duration ttl) {
        return putBytes(owner.toString(), key, value, ttl);
    }

    /** Encodes and stores persistent raw bytes for the given player UUID and key. */
    default CompletableFuture<Void> putBytes(UUID owner, String key, byte[] value) {
        return putBytes(owner.toString(), key, value, null);
    }

    /** Encodes and stores global raw bytes under the given key with an optional time-to-live. */
    default CompletableFuture<Void> putBytes(String key, byte[] value, Duration ttl) {
        return putBytes("", key, value, ttl);
    }

    /** Encodes and stores persistent global raw bytes under the given key. */
    default CompletableFuture<Void> putBytes(String key, byte[] value) {
        return putBytes("", key, value, null);
    }

    /** Reads and decodes raw bytes stored under the specified owner and key. */
    default CompletableFuture<Optional<byte[]>> getBytes(String owner, String key) {
        return get(owner, key).thenApply(opt -> opt.map(raw -> Base64.getDecoder().decode(raw)));
    }

    /** Reads and decodes raw bytes stored for the given player UUID and key. */
    default CompletableFuture<Optional<byte[]>> getBytes(UUID owner, String key) {
        return getBytes(owner.toString(), key);
    }

    /** Reads and decodes global raw bytes stored under the given key. */
    default CompletableFuture<Optional<byte[]>> getBytes(String key) {
        return getBytes("", key);
    }
}
