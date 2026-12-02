package ru.privatenull.pnauth.hub.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.hub.client.wire.HubEventBatch;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubEventBrokerTest {
    @Test
    void persistsEventsAndPerClientCursorsAcrossRestartAndRespectsTargetAndTtl(@TempDir Path dir) {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("hub-events.db");
        MutableClock clock = new MutableClock(Instant.parse("2026-12-02T20:00:00Z"));
        UUID p1 = UUID.randomUUID();

        long firstSeq;
        try (HubEventBroker broker = new HubEventBroker(dbUrl, "", "", Duration.ofMinutes(10), clock)) {
            ClusterEvent event1 = new ClusterEvent(
                    UUID.randomUUID(), ClusterEvent.Type.CUSTOM, "proxy-a", null, p1, "ch:one", clock.instant(), Map.of("n", "1")
            );
            firstSeq = broker.publish(HubEventWire.from(event1));
            // Idempotent retry of same event ID returns identical sequence without duplicating row
            assertEquals(firstSeq, broker.publish(HubEventWire.from(event1)));

            clock.advance(Duration.ofSeconds(1));
            broker.publish(HubEventWire.from(new ClusterEvent(
                    UUID.randomUUID(), ClusterEvent.Type.CUSTOM, "hub", "proxy-b", p1, "ch:only-b", clock.instant(), Map.of()
            )));
            clock.advance(Duration.ofSeconds(1));
            broker.publish(HubEventWire.from(new ClusterEvent(
                    UUID.randomUUID(), ClusterEvent.Type.CUSTOM, "hub", null, p1, "ch:all", clock.instant(), Map.of()
            )));

            // Proxy-a (node proxy-a) sees broadcast events (not ch:only-b)
            HubEventBatch batchA1 = broker.poll("client-a", "proxy-a", -1L, 0L);
            assertEquals(2, batchA1.events.size());
            assertEquals("ch:one", batchA1.events.get(0).ticketId);
            assertEquals("ch:all", batchA1.events.get(1).ticketId);

            // Commit cursor on next poll for proxy-a
            HubEventBatch ackA = broker.poll("client-a", "proxy-a", batchA1.lastSequence, 0L);
            assertTrue(ackA.events.isEmpty());

            // Proxy-b sees event #1 only if it commits cursor 1
            HubEventBatch batchB1 = broker.poll("client-b", "proxy-b", 0L, 0L);
            assertEquals(3, batchB1.events.size());
            broker.poll("client-b", "proxy-b", firstSeq, 0L);
        }

        // Simulate Hub restart + publish 1 more event
        try (HubEventBroker restarted = new HubEventBroker(dbUrl, "", "", Duration.ofMinutes(10), clock)) {
            assertEquals(3L, restarted.currentSequence());
            clock.advance(Duration.ofSeconds(1));
            restarted.publish(HubEventWire.from(new ClusterEvent(
                    UUID.randomUUID(), ClusterEvent.Type.CUSTOM, "hub", "proxy-a", p1, "ch:after-restart", clock.instant(), Map.of()
            )));

            // proxy-a reconnects with after = -1 -> only gets missed event #4!
            HubEventBatch resumedA = restarted.poll("client-a", "proxy-a", -1L, 0L);
            assertEquals(1, resumedA.events.size());
            assertEquals("ch:after-restart", resumedA.events.get(0).ticketId);

            // proxy-b reconnects with after = -1 -> still had cursor at firstSeq (1), gets #2 and #3 (not #4 targeted to proxy-a)
            HubEventBatch resumedB = restarted.poll("client-b", "proxy-b", -1L, 0L);
            assertEquals(2, resumedB.events.size());
            assertEquals("ch:only-b", resumedB.events.get(0).ticketId);
            assertEquals("ch:all", resumedB.events.get(1).ticketId);

            // Advance beyond TTL retention and publish -> old events cleaned up
            clock.advance(Duration.ofMinutes(20));
            HubEventBatch afterTtl = restarted.poll("client-c", "proxy-c", -1L, 0L);
            assertTrue(afterTtl.events.isEmpty());
        }
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
