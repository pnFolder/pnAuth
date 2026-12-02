package ru.privatenull.pnauth.api;

import java.util.Map;
import java.util.UUID;

/**
 * Exposes addon-oriented cluster messaging and shared addon storage across proxy nodes.
 */
public interface AuthClusterApi {
    /** Well-known target identifier addressing the central pnAuth Hub node. */
    String HUB_TARGET = "hub";

    /**
     * Returns an {@link AddonStorage} view isolated to the given addon namespace.
     *
     * @param namespace non-blank identifier up to 64 characters (for example {@code "my-2fa"})
     */
    AddonStorage addonStorage(String namespace);

    /**
     * Publishes a targeted custom message to a specific cluster node (for example another proxy node ID
     * or {@link #HUB_TARGET}).
     *
     * <p>When {@code targetNode} is {@code null}, the message is broadcast to all other cluster nodes.
     * Sensitive attribute keys containing {@code password}, {@code secret}, {@code token}, {@code recovery},
     * {@code credential}, or {@code hash} are rejected by cluster transports.
     *
     * @param channel non-blank logical channel identifier up to 64 characters
     * @param targetNode target cluster node ID, {@link #HUB_TARGET}, or {@code null} for broadcast
     * @param playerId optional related player UUID, or {@code null}
     * @param payload immutable string key-value attributes (must not contain secrets)
     */
    void publishClusterEvent(String channel, String targetNode, UUID playerId, Map<String, String> payload);

    /** Broadcasts a custom message to all other proxy nodes in the cluster. */
    default void publishClusterEvent(String channel, UUID playerId, Map<String, String> payload) {
        publishClusterEvent(channel, null, playerId, payload);
    }

    /** Publishes a custom cluster message without a bound player UUID. */
    default void publishClusterEvent(String channel, Map<String, String> payload) {
        publishClusterEvent(channel, null, null, payload);
    }

    /** Publishes a custom cluster message bound to a player UUID with an empty payload. */
    default void publishClusterEvent(String channel, UUID playerId) {
        publishClusterEvent(channel, null, playerId, Map.of());
    }
}
