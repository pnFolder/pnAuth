package ru.privatenull.pnauth.service.core

import java.time.Clock
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

internal class AuthAttempts(private val limit: Int, private val lockout: Duration, private val clock: Clock) {
    private data class State(val failures: Int, val expiresAt: Long, val locked: Boolean)
    private val states = ConcurrentHashMap<UUID, State>()

    fun isLocked(id: UUID): Boolean {
        val state = states[id] ?: return false
        if (state.expiresAt > clock.millis()) return state.locked
        states.remove(id, state)
        return false
    }

    fun fail(id: UUID): Boolean {
        val now = clock.millis()
        val updated = states.compute(id) { _, previous ->
            val failures = if (previous == null || previous.expiresAt <= now) 1 else previous.failures + 1
            State(failures, now + lockout.toMillis(), failures >= limit)
        }
        return updated!!.locked
    }

    fun remove(id: UUID) {
        states.remove(id)
    }
    fun clear() {
        states.clear()
    }
    fun prune() {
        val now = clock.millis()
        states.entries.removeIf { it.value.expiresAt <= now }
    }
}
