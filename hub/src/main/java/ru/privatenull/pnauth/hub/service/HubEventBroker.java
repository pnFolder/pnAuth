package ru.privatenull.pnauth.hub.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.hub.client.wire.HubEventBatch;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class HubEventBroker implements AutoCloseable {
    private static final System.Logger LOG = System.getLogger(HubEventBroker.class.getName());
    private static final Duration DEFAULT_RETENTION = Duration.ofHours(24);
    private static final long CLEANUP_INTERVAL_MILLIS = 60_000L;

    private final ObjectMapper json = new ObjectMapper();
    private final String jdbcUrl;
    private final String dbUsername;
    private final String dbPassword;
    private final int capacity;
    private final Duration retention;
    private final Clock clock;
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicLong lastCleanup = new AtomicLong();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final ArrayDeque<HubEventWire> memoryEvents = new ArrayDeque<>();
    private final List<Consumer<ClusterEvent>> listeners = new CopyOnWriteArrayList<>();
    private final Object monitor = new Object();

    public HubEventBroker() {
        this(100_000);
    }

    public HubEventBroker(int capacity) {
        this.jdbcUrl = null;
        this.dbUsername = "";
        this.dbPassword = "";
        this.capacity = capacity;
        this.retention = DEFAULT_RETENTION;
        this.clock = Clock.systemUTC();
    }

    public HubEventBroker(String jdbcUrl, String dbUsername, String dbPassword) {
        this(jdbcUrl, dbUsername, dbPassword, DEFAULT_RETENTION, Clock.systemUTC());
    }

    public HubEventBroker(
            String jdbcUrl,
            String dbUsername,
            String dbPassword,
            Duration retention,
            Clock clock
    ) {
        this.jdbcUrl = jdbcUrl;
        this.dbUsername = dbUsername != null ? dbUsername : "";
        this.dbPassword = dbPassword != null ? dbPassword : "";
        this.capacity = 0;
        this.retention = (retention != null && !retention.isNegative() && !retention.isZero())
                ? retention
                : DEFAULT_RETENTION;
        this.clock = clock != null ? clock : Clock.systemUTC();
        if (jdbcUrl != null && !jdbcUrl.isBlank()) {
            initializeSql();
        }
    }

    public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    public long publish(HubEventWire value) {
        ClusterEvent.rejectSensitiveAttributes(value.attributes);
        long assignedSequence;
        HubEventWire stored;
        synchronized (monitor) {
            if (isSqlBacked()) {
                assignedSequence = publishSql(value);
                stored = HubEventWire.from(value.event(), assignedSequence);
            } else {
                assignedSequence = sequence.incrementAndGet();
                stored = HubEventWire.from(value.event(), assignedSequence);
                memoryEvents.addLast(stored);
                while (memoryEvents.size() > capacity) {
                    memoryEvents.removeFirst();
                }
            }
            monitor.notifyAll();
        }
        ClusterEvent event = stored.event();
        for (Consumer<ClusterEvent> listener : listeners) {
            try {
                listener.accept(event);
            } catch (Throwable failure) {
                LOG.log(System.Logger.Level.ERROR, "Обработчик события Hub упал: " + event.type(), failure);
            }
        }
        return assignedSequence;
    }

    public HubEventBatch poll(long after) {
        return poll(null, null, after, 20_000L);
    }

    public HubEventBatch poll(long after, long waitMillis) {
        return poll(null, null, after, waitMillis);
    }

    public HubEventBatch poll(String clientId, String nodeId, long after) {
        return poll(clientId, nodeId, after, 20_000L);
    }

    public HubEventBatch poll(String clientId, String nodeId, long after, long waitMillis) {
        String cursorKey = cursorKey(clientId, nodeId);
        String targetFilter = firstNonBlank(nodeId, clientId);
        long now = clock.millis();
        synchronized (monitor) {
            long effectiveAfter = resolveAndAdvanceCursorLocked(cursorKey, after, now);
            List<HubEventWire> selected = selectLocked(effectiveAfter, targetFilter, now);
            if (selected.isEmpty() && !closed.get()) {
                long clampedWait = Math.max(0L, Math.min(25_000L, waitMillis));
                if (clampedWait > 0L) {
                    try {
                        monitor.wait(clampedWait);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    selected = selectLocked(effectiveAfter, targetFilter, clock.millis());
                }
            }
            HubEventBatch batch = new HubEventBatch();
            batch.events = selected;
            batch.lastSequence = selected.isEmpty()
                    ? Math.max(effectiveAfter, sequence.get())
                    : selected.get(selected.size() - 1).sequence;
            return batch;
        }
    }

    public long currentSequence() {
        return sequence.get();
    }

    @Override
    public void close() {
        closed.set(true);
        synchronized (monitor) {
            monitor.notifyAll();
        }
        listeners.clear();
    }

    private boolean isSqlBacked() {
        return jdbcUrl != null && !jdbcUrl.isBlank();
    }

    private long resolveAndAdvanceCursorLocked(String cursorKey, long after, long now) {
        if (!isSqlBacked() || cursorKey == null) {
            return Math.max(0L, after);
        }
        if (after >= 0L) {
            long capped = Math.min(after, sequence.get());
            saveCursorSql(cursorKey, capped, now);
            return capped;
        }
        return loadCursorSql(cursorKey);
    }

    private List<HubEventWire> selectLocked(long after, String targetFilter, long now) {
        if (isSqlBacked()) {
            cleanupExpiredSql(now);
            return selectSql(after, targetFilter);
        }
        List<HubEventWire> selected = new ArrayList<>();
        for (HubEventWire wire : memoryEvents) {
            if (wire.sequence > after && matchesTarget(wire.targetNode, targetFilter)) {
                selected.add(wire);
                if (selected.size() >= 500) {
                    break;
                }
            }
        }
        return selected;
    }

    private static boolean matchesTarget(String targetNode, String targetFilter) {
        if (targetNode == null || targetNode.isBlank()) {
            return true;
        }
        return targetFilter == null || Objects.equals(targetNode, targetFilter);
    }

    private static String cursorKey(String clientId, String nodeId) {
        boolean hasClient = clientId != null && !clientId.isBlank();
        boolean hasNode = nodeId != null && !nodeId.isBlank();
        if (!hasClient && !hasNode) {
            return null;
        }
        if (hasClient && hasNode) {
            return clientId + ":" + nodeId;
        }
        return hasClient ? clientId : nodeId;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return (second != null && !second.isBlank()) ? second : null;
    }

    private void initializeSql() {
        try (Connection connection = open();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pnauth_hub_events ("
                            + "seq BIGINT PRIMARY KEY, "
                            + "event_id VARCHAR(36) NOT NULL UNIQUE, "
                            + "event_type VARCHAR(64) NOT NULL, "
                            + "source_node VARCHAR(64) NOT NULL, "
                            + "target_node VARCHAR(64) NULL, "
                            + "player_id VARCHAR(36) NULL, "
                            + "ticket_id VARCHAR(64) NULL, "
                            + "occurred_at BIGINT NOT NULL, "
                            + "attributes_json TEXT NOT NULL)"
            );
            try {
                statement.executeUpdate("CREATE INDEX pnauth_hub_events_time_idx ON pnauth_hub_events (occurred_at)");
            } catch (SQLException ignored) {
            }
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pnauth_hub_cursors ("
                            + "cursor_key VARCHAR(128) PRIMARY KEY, "
                            + "last_seq BIGINT NOT NULL, "
                            + "updated_at BIGINT NOT NULL)"
            );
            long maxSeq = 0L;
            try (ResultSet result = statement.executeQuery("SELECT COALESCE(MAX(seq), 0) FROM pnauth_hub_events")) {
                if (result.next()) {
                    maxSeq = Math.max(maxSeq, result.getLong(1));
                }
            }
            try (ResultSet result = statement.executeQuery("SELECT COALESCE(MAX(last_seq), 0) FROM pnauth_hub_cursors")) {
                if (result.next()) {
                    maxSeq = Math.max(maxSeq, result.getLong(1));
                }
            }
            sequence.set(maxSeq);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not initialize Hub event database", exception);
        }
    }

    private long publishSql(HubEventWire value) {
        try (Connection connection = open()) {
            Long existing = findSequenceByEventId(connection, value.id);
            if (existing != null) {
                return existing;
            }
            long next = sequence.incrementAndGet();
            String sql = "INSERT INTO pnauth_hub_events "
                    + "(seq, event_id, event_type, source_node, target_node, player_id, ticket_id, occurred_at, attributes_json) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, next);
                statement.setString(2, value.id);
                statement.setString(3, value.type);
                statement.setString(4, value.sourceNode);
                statement.setString(5, (value.targetNode != null && !value.targetNode.isBlank()) ? value.targetNode : null);
                statement.setString(6, value.playerId);
                statement.setString(7, value.ticketId);
                statement.setLong(8, value.occurredAt);
                statement.setString(9, json.writeValueAsString(value.attributes != null ? value.attributes : Map.of()));
                statement.executeUpdate();
                return next;
            } catch (SQLException duplicateCheck) {
                if (isConstraintViolation(duplicateCheck)) {
                    Long concurrentExisting = findSequenceByEventId(connection, value.id);
                    if (concurrentExisting != null) {
                        return concurrentExisting;
                    }
                }
                throw duplicateCheck;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not persist Hub event", exception);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize Hub event attributes", exception);
        }
    }

    private Long findSequenceByEventId(Connection connection, String eventId) throws SQLException {
        if (eventId == null || eventId.isBlank()) {
            return null;
        }
        try (PreparedStatement statement = connection.prepareStatement("SELECT seq FROM pnauth_hub_events WHERE event_id = ?")) {
            statement.setString(1, eventId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong(1) : null;
            }
        }
    }

    private List<HubEventWire> selectSql(long after, String targetFilter) {
        String sql = targetFilter != null
                ? "SELECT seq, event_id, event_type, source_node, target_node, player_id, ticket_id, occurred_at, attributes_json "
                  + "FROM pnauth_hub_events WHERE seq > ? AND (target_node IS NULL OR target_node = ?) ORDER BY seq"
                : "SELECT seq, event_id, event_type, source_node, target_node, player_id, ticket_id, occurred_at, attributes_json "
                  + "FROM pnauth_hub_events WHERE seq > ? ORDER BY seq";
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, after);
            if (targetFilter != null) {
                statement.setString(2, targetFilter);
            }
            statement.setMaxRows(500);
            try (ResultSet result = statement.executeQuery()) {
                List<HubEventWire> wires = new ArrayList<>();
                while (result.next()) {
                    Map<String, String> attributes = json.readValue(
                            result.getString("attributes_json"),
                            new TypeReference<Map<String, String>>() {}
                    );
                    String rawPlayer = result.getString("player_id");
                    ClusterEvent event = new ClusterEvent(
                            UUID.fromString(result.getString("event_id")),
                            ClusterEvent.Type.valueOf(result.getString("event_type")),
                            result.getString("source_node"),
                            result.getString("target_node"),
                            (rawPlayer != null && !rawPlayer.isBlank()) ? UUID.fromString(rawPlayer) : null,
                            result.getString("ticket_id"),
                            Instant.ofEpochMilli(result.getLong("occurred_at")),
                            attributes
                    );
                    wires.add(HubEventWire.from(event, result.getLong("seq")));
                }
                return wires;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not poll Hub events", exception);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not deserialize Hub event attributes", exception);
        }
    }

    private long loadCursorSql(String cursorKey) {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("SELECT last_seq FROM pnauth_hub_cursors WHERE cursor_key = ?")) {
            statement.setString(1, cursorKey);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong(1) : 0L;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not load Hub client cursor", exception);
        }
    }

    private void saveCursorSql(String cursorKey, long lastSeq, long now) {
        String updateSql = "UPDATE pnauth_hub_cursors SET last_seq = ?, updated_at = ? WHERE cursor_key = ? AND last_seq < ?";
        String insertSql = "INSERT INTO pnauth_hub_cursors (cursor_key, last_seq, updated_at) VALUES (?, ?, ?)";
        try (Connection connection = open()) {
            try (PreparedStatement check = connection.prepareStatement("SELECT last_seq FROM pnauth_hub_cursors WHERE cursor_key = ?")) {
                check.setString(1, cursorKey);
                try (ResultSet result = check.executeQuery()) {
                    if (result.next()) {
                        if (result.getLong(1) >= lastSeq) {
                            return;
                        }
                        try (PreparedStatement update = connection.prepareStatement(updateSql)) {
                            update.setLong(1, lastSeq);
                            update.setLong(2, now);
                            update.setString(3, cursorKey);
                            update.setLong(4, lastSeq);
                            update.executeUpdate();
                        }
                        return;
                    }
                }
            }
            try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                insert.setString(1, cursorKey);
                insert.setLong(2, lastSeq);
                insert.setLong(3, now);
                insert.executeUpdate();
            } catch (SQLException race) {
                if (!isConstraintViolation(race)) {
                    throw race;
                }
                try (PreparedStatement update = connection.prepareStatement(updateSql)) {
                    update.setLong(1, lastSeq);
                    update.setLong(2, now);
                    update.setString(3, cursorKey);
                    update.setLong(4, lastSeq);
                    update.executeUpdate();
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not save Hub client cursor", exception);
        }
    }

    private void cleanupExpiredSql(long now) {
        long previous = lastCleanup.get();
        if (now - previous < CLEANUP_INTERVAL_MILLIS || !lastCleanup.compareAndSet(previous, now)) {
            return;
        }
        long cutoff = now - retention.toMillis();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM pnauth_hub_events WHERE occurred_at < ?")) {
            statement.setLong(1, cutoff);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not clean up expired Hub events", exception);
        }
    }

    private Connection open() throws SQLException {
        if (dbUsername.isBlank()) {
            return DriverManager.getConnection(jdbcUrl);
        }
        return DriverManager.getConnection(jdbcUrl, dbUsername, dbPassword);
    }

    private static boolean isConstraintViolation(SQLException exception) {
        String state = exception.getSQLState();
        return "23000".equals(state) || "23505".equals(state) || exception.getErrorCode() == 19;
    }
}
