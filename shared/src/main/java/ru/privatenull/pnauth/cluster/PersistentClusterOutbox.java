package ru.privatenull.pnauth.cluster;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

/**
 * Долговечный at-least-once outbox для cluster-событий.
 *
 * Событие сначала атомарно сохраняется на диске, затем отправляется транспорту.
 * При ошибке оно остаётся в каталоге и повторяется после восстановления связи.
 */
final class PersistentClusterOutbox implements AutoCloseable {
    private final Path directory;
    private final ClusterTransport transport;
    private final PnLogger logger;
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final ScheduledExecutorService executor;

    PersistentClusterOutbox(Path directory, ClusterTransport transport) {
        this(directory, transport, null, null);
    }

    PersistentClusterOutbox(
            Path directory,
            ClusterTransport transport,
            ScheduledExecutorService providedExecutor
    ) {
        this(directory, transport, providedExecutor, null);
    }

    PersistentClusterOutbox(
            Path directory,
            ClusterTransport transport,
            ScheduledExecutorService providedExecutor,
            PnLogger logger
    ) {
        this.directory = directory;
        this.transport = transport;
        this.logger = logger;
        this.executor = providedExecutor != null
                ? providedExecutor
                : Executors.newSingleThreadScheduledExecutor(task -> {
                    Thread thread = new Thread(task, "pnauth-cluster-outbox");
                    thread.setDaemon(true);
                    return thread;
                });
        try {
            Files.createDirectories(directory);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        this.executor.scheduleWithFixedDelay(this::flushSafely, 0, 1, TimeUnit.SECONDS);
    }

    void enqueue(ClusterEvent event) {
        Path target = path(event.id());
        try {
            Path temporary = Files.createTempFile(directory, event.id().toString(), ".tmp");
            try {
                Files.write(temporary, json.writeValueAsBytes(StoredEvent.from(event)));
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, target);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        flush(target);
    }

    private void flushSafely() {
        if (!running.get()) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(file -> file.getFileName().toString().endsWith(".event"))
                    .sorted()
                    .forEach(this::flush);
        } catch (Throwable failure) {
            if (logger != null) {
                logger.warning("Could not read the cluster outbox", failure);
            }
        }
    }

    private void flush(Path file) {
        if (!Files.exists(file)) {
            return;
        }
        try {
            ClusterEvent event = json.readValue(file.toFile(), StoredEvent.class).event();
            transport.publish(event);
            Files.deleteIfExists(file);
        } catch (Throwable failure) {
            if (String.valueOf(failure.getMessage()).contains("HTTP 413")) {
                // Меньше оно не станет: повторять бессмысленно.
                file.toFile().delete();
            }
            if (logger != null) {
                logger.warning("Cluster event was not delivered", failure);
            }
        }
    }

    long pending() {
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".event")).count();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private Path path(UUID id) {
        return directory.resolve(id + ".event");
    }

    @Override
    public void close() {
        flushSafely();
        running.set(false);
        executor.shutdownNow();
    }

    static final class StoredEvent {
        public String id = "";
        public String type = "";
        public String sourceNode = "";
        public String targetNode;
        public String playerId;
        public String ticketId;
        public long occurredAt;
        public Map<String, String> attributes = Collections.emptyMap();

        public StoredEvent() {
        }

        ClusterEvent event() {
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

        static StoredEvent from(ClusterEvent event) {
            StoredEvent stored = new StoredEvent();
            stored.id = event.id().toString();
            stored.type = event.type().name();
            stored.sourceNode = event.sourceNode();
            stored.targetNode = event.targetNode();
            stored.playerId = event.playerId() != null ? event.playerId().toString() : null;
            stored.ticketId = event.ticketId();
            stored.occurredAt = event.occurredAt().toEpochMilli();
            stored.attributes = event.attributes();
            return stored;
        }
    }
}
