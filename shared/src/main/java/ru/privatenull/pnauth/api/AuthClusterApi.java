package ru.privatenull.pnauth.api;

import java.util.Map;
import java.util.UUID;

/**
 * Exposes addon-oriented cluster messaging and shared addon storage across proxy nodes.
 */
public interface AuthClusterApi {
    /**
     * Returns an {@link AddonStorage} view isolated to the given addon namespace.
     *
     * @param namespace non-blank identifier up to 64 characters (for example {@code "my-2fa"})
     */
    AddonStorage addonStorage(String namespace);

    /**
     * Publishes a custom message to all other proxy nodes in the cluster.
     *
     * <p>Receiving nodes dispatch {@link ru.privatenull.pnauth.event.ClusterMessageEvent} on {@link ru.privatenull.pnauth.api.AuthEventApi#events()}.
     * Sensitive attribute keys containing {@code password}, {@code secret}, {@code token}, {@code recovery},
     * {@code credential}, or {@code hash} are rejected by cluster transports.
     *
     * @param channel non-blank logical channel identifier up to 64 characters
     * @param playerId optional related player UUID, or {@code null}
     * @param payload immutable string key-value attributes (must not contain secrets)
     */
    void publishClusterEvent(String channel, UUID playerId, Map<String, String> payload);

    /** Publishes a custom cluster message without a bound player UUID. */
    default void publishClusterEvent(String channel, Map<String, String> payload) {
        publishClusterEvent(channel, null, payload);
    }

    /** Publishes a custom cluster message bound to a player UUID with an empty payload. */
    default void publishClusterEvent(String channel, UUID playerId) {
        publishClusterEvent(channel, playerId, Map.of());
    }
}
