package ru.privatenull.pnauth.cluster;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record ClusterEvent(
        UUID id,
        Type type,
        String sourceNode,
        UUID playerId,
        String ticketId,
        Instant occurredAt,
        Map<String, String> attributes
) {
    public ClusterEvent {
        attributes = attributes != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(attributes))
                : Map.of();
    }

    public ClusterEvent(
            UUID id,
            Type type,
            String sourceNode,
            UUID playerId,
            String ticketId,
            Instant occurredAt
    ) {
        this(id, type, sourceNode, playerId, ticketId, occurredAt, Map.of());
    }

    public enum Type {
        SESSION_AUTHENTICATED,
        SESSION_INVALIDATED,
        ACCOUNT_CHANGED,
        ACCOUNT_DELETED,
        VERIFICATION_REQUESTED,
        VERIFICATION_RESOLVED,
        NODE_HEARTBEAT,
        CUSTOM
    }
}
