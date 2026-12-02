package ru.privatenull.pnauth.cluster.transport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.cluster.ClusterEvent;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseClusterTransportTest {
    @Test
    void deliversEventsToAnotherNodeWithoutSecrets(@TempDir Path directory) throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("cluster.db");
        try (DatabaseClusterTransport first = new DatabaseClusterTransport(url, "", "", "node-a", Duration.ofMillis(20));
             DatabaseClusterTransport second = new DatabaseClusterTransport(url, "", "", "node-b", Duration.ofMillis(20))) {
            CountDownLatch latch = new CountDownLatch(1);
            AtomicReference<ClusterEvent> received = new AtomicReference<>();
            second.subscribe(event -> {
                received.set(event);
                latch.countDown();
            });
            UUID player = UUID.randomUUID();
            first.publish(
                    new ClusterEvent(
                            UUID.randomUUID(),
                            ClusterEvent.Type.ACCOUNT_CHANGED,
                            "node-a",
                            player,
                            null,
                            Instant.now(),
                            Map.of("reason", "password-changed")
                    )
            );

            assertTrue(latch.await(3, TimeUnit.SECONDS));
            ClusterEvent event = received.get();
            assertEquals(player, event != null ? event.playerId() : null);
            assertEquals(ClusterEvent.Type.ACCOUNT_CHANGED, event != null ? event.type() : null);
        }
    }

    @Test
    void rejectsSensitiveEventAttributes(@TempDir Path directory) {
        try (DatabaseClusterTransport transport = new DatabaseClusterTransport(
                "jdbc:sqlite:" + directory.resolve("cluster.db"),
                "",
                "",
                "node-a",
                Duration.ofSeconds(1)
        )) {
            assertThrows(IllegalArgumentException.class, () ->
                    transport.publish(
                            new ClusterEvent(
                                    UUID.randomUUID(),
                                    ClusterEvent.Type.ACCOUNT_CHANGED,
                                    "node-a",
                                    null,
                                    null,
                                    Instant.now(),
                                    Map.of("passwordHash", "forbidden")
                            )
                    )
            );
        }
    }
}
