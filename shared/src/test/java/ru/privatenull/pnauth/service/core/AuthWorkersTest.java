package ru.privatenull.pnauth.service.core;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthWorkersTest {
    @Test
    void rejectsOverflowAndCompletesQueuedFuturesOnShutdown() throws InterruptedException {
        AuthWorkers workers = new AuthWorkers(1, 1);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch stopped = new CountDownLatch(1);
        try {
            workers.submit(() -> {
                started.countDown();
                try {
                    release.await();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
                return 1;
            });
            assertTrue(started.await(5, TimeUnit.SECONDS));
            CompletableFuture<Integer> queued = workers.submit(() -> 2);
            CompletableFuture<Integer> rejected = workers.submit(() -> 3);
            assertTrue(rejected.isCompletedExceptionally());
            workers.close(stopped::countDown);
            assertTrue(queued.isCancelled());
            assertTrue(workers.submit(() -> 4).isCompletedExceptionally());
            assertTrue(stopped.await(5, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            workers.close();
        }
    }

    @Test
    void closesRepositoryOnlyAfterRunningWorkStops() throws InterruptedException {
        AuthWorkers workers = new AuthWorkers(1, 1);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch stopped = new CountDownLatch(1);
        workers.submit(() -> {
            started.countDown();
            while (release.getCount() > 0) {
                try {
                    release.await();
                } catch (InterruptedException ignored) {
                }
            }
            return null;
        });
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            workers.close(stopped::countDown);
            assertEquals(1, stopped.getCount());
        } finally {
            release.countDown();
        }
        assertTrue(stopped.await(5, TimeUnit.SECONDS));
    }
}
