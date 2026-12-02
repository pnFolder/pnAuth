package ru.privatenull.pnauth.cluster.transport.redis;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Redis Streams transport с отдельной позицией чтения каждого узла и без credential-данных. */
public class RedisClusterTransport implements ClusterTransport {
    private static final List<String> SENSITIVE = List.of("password", "secret", "token", "recovery", "credential", "hash");

    private final RedisEndpoint endpoint;
    private final String stream;
    private final String nodeId;
    private final PnLogger logger;
    private final ObjectMapper json = new ObjectMapper();
    private final List<Consumer<ClusterEvent>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean healthy = new AtomicBoolean(false);
    private final ExecutorService executor;

    private volatile String lastId = System.currentTimeMillis() + "-0";

    public RedisClusterTransport(String redisUri, String stream, String nodeId) {
        this(redisUri, stream, nodeId, null, null);
    }

    public RedisClusterTransport(String redisUri, String stream, String nodeId, ExecutorService providedExecutor) {
        this(redisUri, stream, nodeId, providedExecutor, null);
    }

    public RedisClusterTransport(
            String redisUri,
            String stream,
            String nodeId,
            ExecutorService providedExecutor,
            PnLogger logger
    ) {
        this.endpoint = RedisEndpoint.parse(redisUri);
        this.stream = stream;
        this.nodeId = nodeId;
        this.logger = logger;
        this.executor = providedExecutor != null
                ? providedExecutor
                : Executors.newSingleThreadExecutor(task -> {
                    Thread thread = new Thread(task, "pnauth-cluster-redis-" + nodeId);
                    thread.setDaemon(true);
                    return thread;
                });
        this.executor.execute(this::readLoop);
    }

    @Override
    public void publish(ClusterEvent event) {
        if (!Objects.equals(event.sourceNode(), nodeId)) {
            throw new IllegalArgumentException("Cluster event source does not match this node");
        }
        rejectSensitive(event.attributes());
        try (RedisRespConnection connection = new RedisRespConnection(endpoint)) {
            connection.command(
                    "XADD", stream, "MAXLEN", "~", "100000", "*",
                    "event_id", event.id().toString(),
                    "event_type", event.type().name(),
                    "source_node", event.sourceNode(),
                    "player_id", event.playerId() != null ? event.playerId().toString() : "",
                    "ticket_id", event.ticketId() != null ? event.ticketId() : "",
                    "occurred_at", Long.toString(event.occurredAt().toEpochMilli()),
                    "attributes", json.writeValueAsString(event.attributes())
            ).throwIfError();
            healthy.set(true);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    private void readLoop() {
        while (running.get()) {
            try (RedisRespConnection connection = new RedisRespConnection(endpoint)) {
                while (running.get()) {
                    RespValue response = connection.command(
                            "XREAD", "BLOCK", "5000", "COUNT", "100", "STREAMS", stream, lastId
                    );
                    response.throwIfError();
                    List<StreamEntry> entries = parseRead(response);
                    if (entries != null) {
                        for (StreamEntry entry : entries) {
                            lastId = entry.redisId();
                            ClusterEvent event = entry.event();
                            if (!Objects.equals(event.sourceNode(), nodeId)) {
                                for (Consumer<ClusterEvent> listener : listeners) {
                                    try {
                                        listener.accept(event);
                                    } catch (Throwable failure) {
                                        if (logger != null) {
                                            logger.error("Cluster event listener failed", failure);
                                        }
                                    }
                                }
                            }
                        }
                    }
                    healthy.set(true);
                }
            } catch (Exception failure) {
                healthy.set(false);
                if (running.get() && logger != null) {
                    logger.warning("Cluster polling failed", failure);
                }
                if (running.get()) {
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
    }

    private List<StreamEntry> parseRead(RespValue response) throws JsonProcessingException {
        if (!(response instanceof RespValue.Array streamsArray)) {
            return null;
        }
        List<StreamEntry> result = new ArrayList<>();
        for (RespValue streamEntry : streamsArray.values()) {
            if (!(streamEntry instanceof RespValue.Array streamPartsArray)) {
                continue;
            }
            List<RespValue> streamParts = streamPartsArray.values();
            if (streamParts.size() <= 1 || !(streamParts.get(1) instanceof RespValue.Array entriesArray)) {
                continue;
            }
            for (RespValue entry : entriesArray.values()) {
                if (!(entry instanceof RespValue.Array partsArray)) {
                    continue;
                }
                List<RespValue> parts = partsArray.values();
                if (parts.isEmpty()) {
                    continue;
                }
                String redisId = parts.get(0).text();
                if (parts.size() <= 1 || !(parts.get(1) instanceof RespValue.Array fieldsArray)) {
                    continue;
                }
                List<RespValue> fields = fieldsArray.values();
                Map<String, String> map = new LinkedHashMap<>();
                int index = 0;
                while (index + 1 < fields.size()) {
                    map.put(fields.get(index).text(), fields.get(index + 1).text());
                    index += 2;
                }
                String rawAttributes = map.get("attributes");
                Map<String, String> attributes = json.readValue(
                        rawAttributes != null ? rawAttributes : "{}",
                        new TypeReference<Map<String, String>>() {}
                );
                rejectSensitive(attributes);
                String rawPlayerId = map.get("player_id");
                UUID playerId = (rawPlayerId != null && !rawPlayerId.isBlank()) ? UUID.fromString(rawPlayerId) : null;
                String rawTicketId = map.get("ticket_id");
                String ticketId = (rawTicketId != null && !rawTicketId.isBlank()) ? rawTicketId : null;
                ClusterEvent event = new ClusterEvent(
                        UUID.fromString(requireField(map, "event_id")),
                        ClusterEvent.Type.valueOf(requireField(map, "event_type")),
                        requireField(map, "source_node"),
                        playerId,
                        ticketId,
                        Instant.ofEpochMilli(Long.parseLong(requireField(map, "occurred_at"))),
                        attributes
                );
                result.add(new StreamEntry(redisId, event));
            }
        }
        return result;
    }

    private static String requireField(Map<String, String> map, String key) {
        String value = map.get(key);
        if (value == null) {
            throw new NoSuchElementException("Key " + key + " is missing in the map.");
        }
        return value;
    }

    private static void rejectSensitive(Map<String, String> attributes) {
        for (String key : attributes.keySet()) {
            String lower = key.toLowerCase(Locale.ROOT);
            for (String sensitive : SENSITIVE) {
                if (lower.contains(sensitive)) {
                    throw new IllegalArgumentException("Sensitive attributes are forbidden in Redis cluster events");
                }
            }
        }
    }

    @Override
    public boolean healthy() {
        return healthy.get();
    }

    @Override
    public void close() {
        running.set(false);
        executor.shutdownNow();
        listeners.clear();
    }

    private record StreamEntry(String redisId, ClusterEvent event) {
    }
}
