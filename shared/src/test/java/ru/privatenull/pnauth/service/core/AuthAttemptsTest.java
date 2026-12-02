package ru.privatenull.pnauth.service.core;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthAttemptsTest {
    private static final class MutableClock extends Clock {
        long time;

        MutableClock() {
            this(1000L);
        }

        MutableClock(long time) {
            this.time = time;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(time);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @Test
    void expiresLockoutAndOldPartialFailures() {
        MutableClock clock = new MutableClock();
        AuthAttempts attempts = new AuthAttempts(2, Duration.ofSeconds(10), clock);
        UUID id = UUID.randomUUID();
        assertFalse(attempts.fail(id));
        clock.time += 10001;
        attempts.prune();
        assertFalse(attempts.fail(id));
        assertTrue(attempts.fail(id));
        assertTrue(attempts.isLocked(id));
        clock.time += 10001;
        assertFalse(attempts.isLocked(id));
        assertFalse(attempts.fail(id));
    }

    @Test
    void countsConcurrentFailuresWithoutLosingUpdates() throws Exception {
        AuthAttempts attempts = new AuthAttempts(100, Duration.ofMinutes(1), new MutableClock());
        UUID id = UUID.randomUUID();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<Boolean>> tasks = new ArrayList<>(100);
            for (int i = 0; i < 100; i++) {
                tasks.add(executor.submit(() -> attempts.fail(id)));
            }
            for (Future<Boolean> task : tasks) {
                task.get(5, TimeUnit.SECONDS);
            }
            assertTrue(attempts.isLocked(id));
        } finally {
            executor.shutdownNow();
        }
    }
}
