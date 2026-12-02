package ru.privatenull.pnauth.service.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class AuthWorkersTest {
    @Test
    fun rejectsOverflowAndCompletesQueuedFuturesOnShutdown() {
        val workers = AuthWorkers(1, 1)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        try {
            workers.submit {
                started.countDown()
                release.await()
                1
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val queued = workers.submit { 2 }
            val rejected = workers.submit { 3 }
            assertTrue(rejected.isCompletedExceptionally)
            workers.close { stopped.countDown() }
            assertTrue(queued.isCancelled)
            assertTrue(workers.submit { 4 }.isCompletedExceptionally)
            assertTrue(stopped.await(5, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            workers.close()
        }
    }

    @Test
    fun closesRepositoryOnlyAfterRunningWorkStops() {
        val workers = AuthWorkers(1, 1)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        workers.submit {
            started.countDown()
            while (release.count > 0) {
                try {
                    release.await()
                } catch (_: InterruptedException) { }
            }
        }
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS))
            workers.close { stopped.countDown() }
            assertEquals(1, stopped.count)
        } finally {
            release.countDown()
        }
        assertTrue(stopped.await(5, TimeUnit.SECONDS))
    }
}
