package ru.privatenull.pnauth.flow

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.pnfolder.pnlibrary.api.audience.Audiences
import org.pnfolder.pnlibrary.api.network.NetworkPlayer
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.TaskScope
import org.pnfolder.pnlibrary.api.tasks.run.TaskContext
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.dialog.UnsupportedPlayerDialogs
import ru.privatenull.pnauth.display.NoopPlayerDisplay
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.platform.AuthEnvironment
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.UUID
import java.util.concurrent.RejectedExecutionException

class AuthDeadlinesTest {
    @Test
    fun anOldTimeoutCannotDisconnectOrCancelTheNewSession() {
        val fixture = Fixture()
        val deadlines = fixture.deadlines()
        try {
            deadlines.start(fixture.id, 0)
            deadlines.start(fixture.id, 0)
            fixture.run(0) // Cancellation cannot stop an invocation that has already started.
            assertEquals(0, fixture.disconnects)
            assertFalse(fixture.cancelled[1])
            fixture.run(1)
            assertEquals(1, fixture.disconnects)
        } finally {
            deadlines.close()
        }
    }

    @Test
    fun anImmediateTimeoutReleasesItsHandleEvenBeforeScheduleReturns() {
        val fixture = Fixture(immediate = true)
        val deadlines = fixture.deadlines(Duration.ZERO)
        try {
            deadlines.start(fixture.id, 0)
            assertEquals(1, fixture.disconnects)
            assertTrue(fixture.cancelled.single())
        } finally {
            deadlines.close()
        }
    }

    @Test
    fun failedTimeoutSchedulingCancelsAnAlreadyScheduledReminder() {
        val fixture = Fixture(rejectAt = 1)
        val deadlines = fixture.deadlines(reminder = Duration.ofSeconds(1))
        try {
            assertThrows(RejectedExecutionException::class.java) { deadlines.start(fixture.id, 0) }
            assertTrue(fixture.cancelled.single())
        } finally {
            deadlines.close()
        }
    }

    private class Fixture(private val immediate: Boolean = false, private val rejectAt: Int = -1) {
        val id = UUID.randomUUID()
        var disconnects = 0
        val specs = ArrayList<TaskSpec>()
        val cancelled = ArrayList<Boolean>()
        private val context = stub<TaskContext> { _, _ -> null }
        private val tasks = stub<TaskScope> { name, args ->
            check(name == "schedule")
            if (specs.size == rejectAt) throw RejectedExecutionException("module closed")
            val index = specs.size
            specs.add(args[0] as TaskSpec)
            cancelled.add(false)
            val handle = stub<TaskHandle> { method, _ ->
                when (method) {
                    "cancel" -> {
                        cancelled[index] = true
                        null
                    }

                    "isCancelled" -> cancelled[index]

                    else -> null
                }
            }
            if (immediate) specs[index].action.run(context)
            handle
        }
        private val player = stub<NetworkPlayer> { name, _ ->
            when (name) {
                "getUniqueId" -> id

                "disconnect" -> {
                    disconnects++
                    null
                }

                else -> null
            }
        }
        private val network = stub<NetworkProxy> { name, _ -> if (name == "player") player else null }
        private val module = stub<ModuleContext> { name, _ -> if (name == "getTasks") tasks else null }
        private val environment = AuthEnvironment(
            stub<Audiences> { _, _ -> null },
            module,
            UnsupportedPlayerDialogs(),
            NoopPlayerDisplay(),
            network,
            "",
        )
        private val auth = stub<AuthApi> { name, _ ->
            when (name) {
                "platform" -> environment
                "isAuthenticated" -> false
                else -> null
            }
        }
        fun run(index: Int) {
            specs[index].action.run(context)
        }
        fun deadlines(timeout: Duration = Duration.ofSeconds(30), reminder: Duration = Duration.ZERO) =
            AuthDeadlines(auth, AuthMessages.load("en"), FeatureSettings.defaults().copy(authTimeout = timeout, reminderInterval = reminder))
    }

    companion object {
        private inline fun <reified T> stub(crossinline call: (String, Array<out Any?>) -> Any?): T =
            Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
                call(method.name, args ?: emptyArray())
            } as T
    }
}
