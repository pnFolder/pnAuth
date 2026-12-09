package ru.privatenull.pnauth.cluster.transport;

import ru.privatenull.pnauth.libs.Libraries;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.cluster.ClusterEvent;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Надёжная синхронизация небольшой сети через ту же SQL-базу, без секретов в событиях. */
public class DatabaseClusterTransport implements ClusterTransport {
    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final String nodeId;
    private final PnLogger logger;
    private final ObjectMapper json = new ObjectMapper();
    private final List<Consumer<ClusterEvent>> listeners = new CopyOnWriteArrayList<>();
    private final Set<UUID> seen = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean healthy = new AtomicBoolean(true);
    private final ScheduledExecutorService executor;

    private volatile long cursor = System.currentTimeMillis();
    private volatile long lastCleanup = 0L;

    public DatabaseClusterTransport(
            String jdbcUrl,
            String username,
            String password,
            String nodeId
    ) {
        this(jdbcUrl, username, password, nodeId, Duration.ofMillis(500), null, null);
    }

    public DatabaseClusterTransport(
            String jdbcUrl,
            String username,
            String password,
            String nodeId,
            Duration pollInterval
    ) {
        this(jdbcUrl, username, password, nodeId, pollInterval, null, null);
    }

    public DatabaseClusterTransport(
            String jdbcUrl,
            String username,
            String password,
            String nodeId,
            Duration pollInterval,
            ScheduledExecutorService providedExecutor
    ) {
        this(jdbcUrl, username, password, nodeId, pollInterval, providedExecutor, null);
    }

    public DatabaseClusterTransport(
            String jdbcUrl,
            String username,
            String password,
            String nodeId,
            Duration pollInterval,
            ScheduledExecutorService providedExecutor,
            PnLogger logger
    ) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
        this.nodeId = nodeId;
        this.logger = logger;
        Duration effectivePollInterval = pollInterval != null ? pollInterval : Duration.ofMillis(500);
        this.executor = providedExecutor != null
                ? providedExecutor
                : Executors.newSingleThreadScheduledExecutor(task -> {
                    Thread thread = new Thread(task, "pnauth-cluster-db-" + nodeId);
                    thread.setDaemon(true);
                    return thread;
                });
        initialize();
        this.executor.scheduleWithFixedDelay(this::pollSafely, 0, effectivePollInterval.toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void publish(ClusterEvent event) {
        if (!Objects.equals(event.sourceNode(), nodeId)) {
            throw new IllegalArgumentException("Cluster event source does not match this node");
        }
        ClusterEvent.rejectSensitiveAttributes(event.attributes());
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO pnauth_cluster_events "
                             + "(event_id, event_type, source_node, target_node, player_id, ticket_id, occurred_at, attributes_json) "
                             + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
             )) {
            statement.setString(1, event.id().toString());
            statement.setString(2, event.type().name());
            statement.setString(3, event.sourceNode());
            statement.setString(4, event.targetNode());
            statement.setString(5, event.playerId() != null ? event.playerId().toString() : null);
            statement.setString(6, event.ticketId());
            statement.setLong(7, event.occurredAt().toEpochMilli());
            statement.setString(8, json.writeValueAsString(event.attributes()));
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not publish cluster event", exception);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize cluster event attributes", exception);
        }
    }

    @Override
    public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    private void pollSafely() {
        if (!running.get()) {
            return;
        }
        try {
            poll();
            cleanupExpiredEvents();
            healthy.set(true);
        } catch (RuntimeException failure) {
            healthy.set(false);
            if (running.get() && logger != null) {
                logger.warning("Cluster database polling failed", failure);
            }
        }
    }

    private void cleanupExpiredEvents() {
        long now = System.currentTimeMillis();
        if (now - lastCleanup < Duration.ofHours(1).toMillis()) {
            return;
        }
        lastCleanup = now;
        long cutoff = now - Duration.ofDays(7).toMillis();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM pnauth_cluster_events WHERE occurred_at < ?")) {
            statement.setLong(1, cutoff);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not clean up expired cluster events", exception);
        }
    }

    private void poll() {
        long nextCursor = cursor;
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT event_id, event_type, source_node, target_node, player_id, ticket_id, occurred_at, attributes_json "
                             + "FROM pnauth_cluster_events WHERE occurred_at >= ? ORDER BY occurred_at, event_id"
             )) {
            statement.setLong(1, cursor);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    UUID id = UUID.fromString(result.getString("event_id"));
                    long occurred = result.getLong("occurred_at");
                    if (occurred > nextCursor) {
                        nextCursor = occurred;
                    }
                    if (!seen.add(id)) {
                        continue;
                    }
                    String source = result.getString("source_node");
                    if (Objects.equals(source, nodeId)) {
                        continue;
                    }
                    String target = result.getString("target_node");
                    if (target != null && !target.isBlank() && !Objects.equals(target, nodeId)) {
                        continue;
                    }
                    String rawPlayer = result.getString("player_id");
                    UUID player = (rawPlayer != null && !rawPlayer.isBlank()) ? UUID.fromString(rawPlayer) : null;
                    Map<String, String> attributes = json.readValue(
                            result.getString("attributes_json"),
                            new TypeReference<Map<String, String>>() {}
                    );
                    ClusterEvent event = new ClusterEvent(
                            id,
                            ClusterEvent.Type.valueOf(result.getString("event_type")),
                            source,
                            target,
                            player,
                            result.getString("ticket_id"),
                            Instant.ofEpochMilli(occurred),
                            attributes
                    );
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
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not poll shared cluster database", exception);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not deserialize cluster event attributes", exception);
        }
        cursor = nextCursor;
        if (seen.size() > 10_000) {
            seen.clear();
        }
    }

    private void initialize() {
        try (Connection connection = open();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS pnauth_cluster_events ("
                            + "event_id VARCHAR(36) PRIMARY KEY, event_type VARCHAR(64) NOT NULL, "
                            + "source_node VARCHAR(64) NOT NULL, target_node VARCHAR(64), player_id VARCHAR(36), ticket_id VARCHAR(64), "
                            + "occurred_at BIGINT NOT NULL, attributes_json TEXT NOT NULL)"
            );
            try {
                statement.executeUpdate("ALTER TABLE pnauth_cluster_events ADD COLUMN target_node VARCHAR(64)");
            } catch (Throwable ignored) {
            }
            try {
                statement.executeUpdate("CREATE INDEX pnauth_cluster_time_idx ON pnauth_cluster_events (occurred_at)");
            } catch (Throwable ignored) {
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not initialize shared cluster database", exception);
        }
    }

    private Connection open() {
        Libraries.ensureJdbc(jdbcUrl);
        try {
            return DriverManager.getConnection(jdbcUrl, username, password);
        } catch (SQLException error) {
            throw new IllegalStateException("Could not connect to shared cluster database", error);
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
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                healthy.set(false);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
            healthy.set(false);
        }
        listeners.clear();
        seen.clear();
    }
}
