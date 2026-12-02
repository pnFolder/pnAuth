package ru.privatenull.pnauth.flow

import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.display.ActionBarOptions
import ru.privatenull.pnauth.display.TitleOptions
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.message.MessageComponents
import java.time.Duration
import java.util.UUID

class AuthDeadlines(private val auth: AuthApi, private val messages: AuthMessages, private val settings: FeatureSettings) : AutoCloseable {
    private val environment = requireNotNull(auth.platform())
    private val lock = Any()
    private val tasks = HashMap<UUID, Deadline>()
    private var closed = false

    fun start(id: UUID, protocol: Int) = synchronized(lock) {
        check(!closed) { "Auth deadlines are closed" }
        cancel(id)
        val deadline = Deadline()
        tasks[id] = deadline
        try {
            if (!settings.reminderInterval.isZero) {
                deadline.own(
                    environment.tasks.schedule(
                        TaskSpec.builder()
                            .delay(settings.reminderInterval).interval(settings.reminderInterval)
                            .action { remind(id, protocol, deadline) }.build(),
                    ),
                )
            }
            if (tasks[id] === deadline) {
                deadline.own(
                    environment.tasks.schedule(
                        TaskSpec.builder().delay(settings.authTimeout)
                            .action { timeout(id, deadline) }.build(),
                    ),
                )
            }
        } catch (failure: Throwable) {
            if (tasks[id] === deadline) cancel(id)
            throw failure
        }
    }

    private fun remind(id: UUID, protocol: Int, deadline: Deadline) = synchronized(lock) {
        if (tasks[id] !== deadline) return@synchronized
        val player = environment.proxy?.player(id)
        if (player == null || auth.isAuthenticated(id)) {
            cancel(id)
            return@synchronized
        }
        val supported = environment.dialogs.supported(player)
        if (auth.shouldUseDialog(id, protocol, supported) || !auth.shouldUseCommandFallback(id, protocol, supported)) return@synchronized
        val key = if (auth.status(id) == AuthStatus.UNREGISTERED) "reminder.register" else "reminder.login"
        player.sendMessage(MessageComponents.deserialize(messages.text(key), messages.format))
        if (settings.actionBarEnabled) {
            environment.display.actionBar(id, "auth-reminder", ActionBarOptions.once(messages.text("display.actionbar")))
        }
        if (settings.titleEnabled) {
            environment.display.title(
                id,
                "auth-reminder",
                TitleOptions(
                    messages.text("display.title"),
                    messages.text("display.subtitle"),
                    Duration.ZERO,
                    Duration.ofSeconds(1),
                    Duration.ofMillis(250),
                    null,
                    null,
                ),
            )
        }
    }

    private fun timeout(id: UUID, deadline: Deadline) = synchronized(lock) {
        if (tasks[id] !== deadline) return@synchronized
        try {
            if (!auth.isAuthenticated(id)) {
                environment.proxy?.player(id)?.disconnect(MessageComponents.deserialize(messages.text("kick.timeout"), messages.format))
            }
        } finally {
            if (tasks[id] === deadline) cancel(id)
        }
    }

    fun cancel(id: UUID) = synchronized(lock) {
        tasks.remove(id)?.close()
        Unit
    }

    override fun close() = synchronized(lock) {
        closed = true
        tasks.keys.toList().forEach(::cancel)
    }

    // A task can finish before schedule() returns its handle.
    private class Deadline {
        private val handles = ArrayList<TaskHandle>()
        private var closed = false
        fun own(handle: TaskHandle) {
            if (closed) handle.cancel() else handles.add(handle)
        }
        fun close() {
            closed = true
            handles.forEach { it.cancel() }
            handles.clear()
        }
    }
}
