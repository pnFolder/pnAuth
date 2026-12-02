package ru.privatenull.pnauth.hub.client.wire;

import ru.privatenull.pnauth.cluster.ClusterEvent;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

public class HubEventWire {
    public long sequence;
    public String id = "";
    public String type = "";
    public String sourceNode = "";
    public String targetNode;
    public String playerId;
    public String ticketId;
    public long occurredAt;
    public Map<String, String> attributes = Collections.emptyMap();

    public ClusterEvent event() {
        return new ClusterEvent(
                UUID.fromString(id),
                ClusterEvent.Type.valueOf(type),
                sourceNode,
                targetNode,
                playerId != null ? UUID.fromString(playerId) : null,
                ticketId,
                Instant.ofEpochMilli(occurredAt),
                attributes != null ? attributes : Collections.emptyMap()
        );
    }

    public static HubEventWire from(ClusterEvent event) {
        return from(event, 0L);
    }

    public static HubEventWire from(ClusterEvent event, long sequence) {
        HubEventWire wire = new HubEventWire();
        wire.sequence = sequence;
        wire.id = event.id().toString();
        wire.type = event.type().name();
        wire.sourceNode = event.sourceNode();
        wire.targetNode = event.targetNode();
        wire.playerId = event.playerId() != null ? event.playerId().toString() : null;
        wire.ticketId = event.ticketId();
        wire.occurredAt = event.occurredAt().toEpochMilli();
        wire.attributes = event.attributes();
        return wire;
    }
}
