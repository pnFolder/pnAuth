package ru.privatenull.pnauth.cluster;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public record ClusterEvent(
        UUID id,
        Type type,
        String sourceNode,
        String targetNode,
        UUID playerId,
        String ticketId,
        Instant occurredAt,
        Map<String, String> attributes
) {
    public static final List<String> SENSITIVE_ATTRIBUTE_KEYS = List.of(
            "password", "secret", "token", "recovery", "credential", "hash"
    );

    public ClusterEvent {
        targetNode = (targetNode != null && !targetNode.isBlank()) ? targetNode.trim() : null;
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
            Instant occurredAt,
            Map<String, String> attributes
    ) {
        this(id, type, sourceNode, null, playerId, ticketId, occurredAt, attributes);
    }

    public ClusterEvent(
            UUID id,
            Type type,
            String sourceNode,
            UUID playerId,
            String ticketId,
            Instant occurredAt
    ) {
        this(id, type, sourceNode, null, playerId, ticketId, occurredAt, Map.of());
    }

    public static void rejectSensitiveAttributes(Map<String, String> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return;
        }
        for (String key : attributes.keySet()) {
            if (key == null) {
                throw new IllegalArgumentException("Cluster event attribute keys must not be null");
            }
            String lower = key.toLowerCase(Locale.ROOT);
            for (String sensitive : SENSITIVE_ATTRIBUTE_KEYS) {
                if (lower.contains(sensitive)) {
                    throw new IllegalArgumentException("Sensitive attributes are forbidden in cluster events");
                }
            }
        }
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
