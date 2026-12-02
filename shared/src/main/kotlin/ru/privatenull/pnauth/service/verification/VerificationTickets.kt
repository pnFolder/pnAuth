package ru.privatenull.pnauth.service.verification

import ru.privatenull.pnauth.display.ActionBarOptions
import ru.privatenull.pnauth.display.BossBarColor
import ru.privatenull.pnauth.display.BossBarOptions
import ru.privatenull.pnauth.display.BossBarOverlay
import ru.privatenull.pnauth.event.VerificationRequiredEvent
import ru.privatenull.pnauth.event.VerificationResolvedEvent
import ru.privatenull.pnauth.extension.VerificationTicket
import ru.privatenull.pnauth.service.core.AuthState
import java.time.Duration
import java.time.Instant

/**
 * Следит за заявками на дополнительную проверку от расширений:
 * показывает игроку подсказку, а после одобрения продолжает отложенный вход.
 */
internal class VerificationTickets(private val state: AuthState) : AutoCloseable {
    private val subscription = state.extensions.onTicket { ticket ->
        if (state.closed.get()) return@onTicket
        if (ticket.status == VerificationTicket.Status.PENDING) opened(ticket) else resolved(ticket)
    }

    init {
        state.closeWith(this)
    }

    override fun close() = subscription.close()

    private fun opened(ticket: VerificationTicket) {
        state.events.callEvent(VerificationRequiredEvent(ticket))
        val uniqueId = ticket.uniqueId ?: return
        val remaining = Duration.between(Instant.now(), ticket.expiresAt)
        val display = state.display
        state.verificationDisplays[ticket.id] = listOf(
            display.actionBar(
                uniqueId,
                "pnauth:verification:action:${ticket.id}",
                ActionBarOptions(ticket.message, Duration.ofSeconds(1), remaining),
            ),
            display.bossBar(
                uniqueId,
                "pnauth:verification:boss:${ticket.id}",
                BossBarOptions(ticket.message, 1f, BossBarColor.PURPLE, BossBarOverlay.PROGRESS, false, false, false, remaining),
            ),
        )
    }

    private fun resolved(ticket: VerificationTicket) {
        state.events.callEvent(VerificationResolvedEvent(ticket))
        state.verificationDisplays.remove(ticket.id)?.forEach { it.close() }
        val continuation = state.verificationContinuations.remove(ticket.id) ?: return
        if (ticket.status != VerificationTicket.Status.APPROVED) return
        state.workers.submit { continuation.run() }.whenComplete { _, failure ->
            if (failure != null && !state.closed.get()) {
                state.platform?.module?.logger?.with("component", "verification")
                    ?.error("Authentication continuation failed", failure)
            }
        }
    }
}
