package ru.privatenull.pnauth.service.verification;

import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import ru.privatenull.pnauth.display.model.ActionBarOptions;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.display.handle.DisplayHandle;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.event.VerificationRequiredEvent;
import ru.privatenull.pnauth.event.VerificationResolvedEvent;
import ru.privatenull.pnauth.extension.AuthExtensionRegistration;
import ru.privatenull.pnauth.extension.VerificationTicket;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.service.core.AuthState;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Следит за заявками на дополнительную проверку от расширений:
 * показывает игроку подсказку, а после одобрения продолжает отложенный вход.
 */
public class VerificationTickets implements AutoCloseable {
    private final AuthState state;
    private final AuthExtensionRegistration subscription;

    public VerificationTickets(AuthState state) {
        this.state = state;
        this.subscription = state.extensions.onTicket(ticket -> {
            if (state.closed.get()) {
                return;
            }
            if (ticket.status() == VerificationTicket.Status.PENDING) {
                opened(ticket);
            } else {
                resolved(ticket);
            }
        });
        state.closeWith(this);
    }

    @Override
    public void close() {
        subscription.close();
    }

    private void opened(VerificationTicket ticket) {
        state.events.callEvent(new VerificationRequiredEvent(ticket));
        UUID uniqueId = ticket.uniqueId();
        if (uniqueId == null) {
            return;
        }
        Duration remaining = Duration.between(Instant.now(), ticket.expiresAt());
        PlayerDisplay display = state.display;
        state.verificationDisplays.put(ticket.id(), List.of(
                display.actionBar(
                        uniqueId,
                        "pnauth:verification:action:" + ticket.id(),
                        new ActionBarOptions(ticket.message(), Duration.ofSeconds(1), remaining)
                ),
                display.bossBar(
                        uniqueId,
                        "pnauth:verification:boss:" + ticket.id(),
                        new BossBarOptions(ticket.message(), 1f, BossBarColor.PURPLE, BossBarOverlay.PROGRESS, false, false, false, remaining)
                )
        ));
    }

    private void resolved(VerificationTicket ticket) {
        state.events.callEvent(new VerificationResolvedEvent(ticket));
        List<DisplayHandle> handles = state.verificationDisplays.remove(ticket.id());
        if (handles != null) {
            for (DisplayHandle handle : handles) {
                handle.close();
            }
        }
        Runnable continuation = state.verificationContinuations.remove(ticket.id());
        if (continuation == null || ticket.status() != VerificationTicket.Status.APPROVED) {
            return;
        }
        state.workers.submit(() -> {
            continuation.run();
            return null;
        }).whenComplete((ignored, failure) -> {
            if (failure != null && !state.closed.get()) {
                AuthEnvironment platform = state.platform;
                ModuleContext module = platform != null ? platform.getModule() : null;
                if (module != null) {
                    module.getLogger().with("component", "verification")
                            .error("Authentication continuation failed", failure);
                }
            }
        });
    }
}
