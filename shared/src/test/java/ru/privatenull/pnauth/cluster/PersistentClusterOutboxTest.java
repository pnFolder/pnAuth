package ru.privatenull.pnauth.cluster;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistentClusterOutboxTest {
    @Test
    void keepsFailedEventAndRetriesUntilTransportAcceptsIt(@TempDir Path directory) throws Exception {
        FlakyTransport transport = new FlakyTransport();
        ClusterEvent event = new ClusterEvent(
                UUID.randomUUID(),
                ClusterEvent.Type.ACCOUNT_CHANGED,
                "node-a",
                UUID.randomUUID(),
                null,
                Instant.now()
        );

        try (PersistentClusterOutbox outbox = new PersistentClusterOutbox(directory, transport)) {
            outbox.enqueue(event);
            assertEquals(1, outbox.pending());
            transport.available.set(true);

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (outbox.pending() != 0L && System.nanoTime() < deadline) {
                Thread.sleep(20);
            }

            assertEquals(0, outbox.pending());
            assertTrue(transport.published.stream().anyMatch(publishedEvent -> publishedEvent.id().equals(event.id())));
            try (Stream<Path> files = Files.list(directory)) {
                assertTrue(files.findAny().isEmpty());
            }
        }
    }

    private static final class FlakyTransport implements ClusterTransport {
        final AtomicBoolean available = new AtomicBoolean(false);
        final CopyOnWriteArrayList<ClusterEvent> published = new CopyOnWriteArrayList<>();

        @Override
        public void publish(ClusterEvent event) {
            if (!available.get()) {
                throw new IllegalStateException("transport unavailable");
            }
            published.add(event);
        }

        @Override
        public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
            return () -> {
            };
        }

        @Override
        public boolean healthy() {
            return available.get();
        }

        @Override
        public void close() {
        }
    }
}
