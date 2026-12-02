package ru.privatenull.pnauth.service.core

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class AuthAttemptsTest {
    private class MutableClock(var time: Long = 1000) : Clock() {
        override fun instant(): Instant = Instant.ofEpochMilli(time)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }

    @Test
    fun expiresLockoutAndOldPartialFailures() {
        val clock = MutableClock()
        val attempts = AuthAttempts(2, Duration.ofSeconds(10), clock)
        val id = UUID.randomUUID()
        assertFalse(attempts.fail(id))
        clock.time += 10001
        attempts.prune()
        assertFalse(attempts.fail(id))
        assertTrue(attempts.fail(id))
        assertTrue(attempts.isLocked(id))
        clock.time += 10001
        assertFalse(attempts.isLocked(id))
        assertFalse(attempts.fail(id))
    }

    @Test
    fun countsConcurrentFailuresWithoutLosingUpdates() {
        val attempts = AuthAttempts(100, Duration.ofMinutes(1), MutableClock())
        val id = UUID.randomUUID()
        val executor = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..100).map { executor.submit<Boolean> { attempts.fail(id) } }
            tasks.forEach { it.get(5, TimeUnit.SECONDS) }
            assertTrue(attempts.isLocked(id))
        } finally {
            executor.shutdownNow()
        }
    }
}
