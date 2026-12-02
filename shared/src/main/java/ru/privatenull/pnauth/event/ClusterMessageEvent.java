package ru.privatenull.pnauth.event;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Fired when another cluster node or the central Hub publishes a custom addon message via
 * {@link ru.privatenull.pnauth.api.AuthClusterApi#publishClusterEvent}.
 */
public final class ClusterMessageEvent extends AuthEvent {
    private final String sourceNode;
    private final String targetNode;
    private final String channel;
    private final UUID playerId;
    private final Map<String, String> payload;
    private final Instant occurredAt;

    public ClusterMessageEvent(
            String sourceNode,
            String channel,
            UUID playerId,
            Map<String, String> payload,
            Instant occurredAt
    ) {
        this(sourceNode, null, channel, playerId, payload, occurredAt);
    }

    public ClusterMessageEvent(
            String sourceNode,
            String targetNode,
            String channel,
            UUID playerId,
            Map<String, String> payload,
            Instant occurredAt
    ) {
        this.sourceNode = sourceNode;
        this.targetNode = (targetNode != null && !targetNode.isBlank()) ? targetNode : null;
        this.channel = channel;
        this.playerId = playerId;
        this.payload = payload != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(payload))
                : Map.of();
        this.occurredAt = occurredAt;
    }

    /** Returns the identifier of the node that published this message. */
    public String sourceNode() {
        return sourceNode;
    }

    /** Returns the optional target node identifier, or {@code null} when broadcast. */
    public String targetNode() {
        return targetNode;
    }

    /** Returns the custom channel name specified by the publisher. */
    public String channel() {
        return channel;
    }

    /** Returns the optional player UUID associated with this message, or {@code null}. */
    public UUID playerId() {
        return playerId;
    }

    /** Returns the unmodifiable key-value payload attached to this message. */
    public Map<String, String> payload() {
        return payload;
    }

    /** Returns the timestamp when the publisher created this message. */
    public Instant occurredAt() {
        return occurredAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ClusterMessageEvent that)) {
            return false;
        }
        return Objects.equals(sourceNode, that.sourceNode)
                && Objects.equals(targetNode, that.targetNode)
                && Objects.equals(channel, that.channel)
                && Objects.equals(playerId, that.playerId)
                && Objects.equals(payload, that.payload)
                && Objects.equals(occurredAt, that.occurredAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sourceNode, targetNode, channel, playerId, payload, occurredAt);
    }

    @Override
    public String toString() {
        return "ClusterMessageEvent[sourceNode=" + sourceNode
                + ", targetNode=" + targetNode
                + ", channel=" + channel
                + ", playerId=" + playerId
                + ", payload=" + payload
                + ", occurredAt=" + occurredAt + "]";
    }
}
