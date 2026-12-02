package ru.privatenull.pnauth.platform

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class StartupResourcesTest {
    @Test
    fun unwindsInReverseOrderAndKeepsOriginalFailure() {
        val resources = StartupResources()
        val closed = ArrayList<Int>()
        resources.own(AutoCloseable { closed.add(1) })
        resources.own(
            AutoCloseable {
                closed.add(2)
                error("close failed")
            },
        )
        resources.own(AutoCloseable { closed.add(3) })
        val failure = IllegalStateException("startup failed")
        resources.rollback(failure)
        assertEquals(listOf(3, 2, 1), closed)
        assertEquals("close failed", failure.suppressed.single().message)
    }

    @Test
    fun doesNotCloseTransferredOrCommittedResources() {
        val resources = StartupResources()
        var closed = false
        val resource = resources.own(AutoCloseable { closed = true })
        resources.forget(resource)
        resources.rollback(IllegalStateException())
        assertFalse(closed)
        resources.own(resource)
        resources.commit()
        resources.rollback(IllegalStateException())
        assertFalse(closed)
    }
}
