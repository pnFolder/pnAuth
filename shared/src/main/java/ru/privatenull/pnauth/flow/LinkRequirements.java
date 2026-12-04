package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.config.settings.LinkSettings;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.event.VerificationBoundEvent;
import ru.privatenull.pnauth.event.VerificationUnboundEvent;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.verification.VerificationService;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import ru.privatenull.pnauth.message.Messages;

/**
 * Привязки к мессенджерам после входа: помнит, есть ли у игрока привязка, напоминает привязаться
 * и не пускает без привязки на серверы из {@code messengers.yml → link}.
 */
public final class LinkRequirements implements AutoCloseable {
    private final NetworkProxy proxy;
    private final VerificationService verification;
    private final AuthMessages messages;
    private final LinkSettings settings;
    private final boolean botsRunning;
    private final ScheduledExecutorService scheduler;
    /** Есть ли у игрока в сети хоть одна привязка. */
    private final Map<UUID, Boolean> linked = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions;

    public LinkRequirements(
        EventScope events,
        NetworkProxy proxy,
        VerificationService verification,
        AuthMessages messages,
        LinkSettings settings,
        boolean botsRunning,
        ScheduledExecutorService scheduler
    ) {
        this.proxy = proxy;
        this.verification = verification;
        this.messages = messages;
        this.settings = settings != null ? settings : LinkSettings.DEFAULTS;
        this.botsRunning = botsRunning;
        this.scheduler = scheduler;
        this.subscriptions = List.of(
            events.subscribe(UserAuthenticatedEvent.class, event -> authenticated(event.uniqueId())),
            events.subscribe(VerificationBoundEvent.class, event -> linked.put(event.binding().uniqueId(), true)),
            events.subscribe(VerificationUnboundEvent.class, event -> refresh(event.previousBinding().uniqueId())),
            events.subscribe(UserQuitEvent.class, event -> linked.remove(event.uniqueId()))
        );
    }

    /** Можно ли игроку на этот сервер: сервер не требует привязки, привязка есть или есть право обхода. */
    public boolean mayEnter(UUID uniqueId, String server) {
        if (uniqueId == null || !settings.requiresLink(server)) {
            return true;
        }
        // Привязать или отвязать могли в Hub: события сюда не приходят, поэтому перечитываем.
        refresh(uniqueId);
        if (Boolean.TRUE.equals(linked.get(uniqueId))) {
            return true;
        }
        if (!settings.bypassPermission().isEmpty() && proxy != null) {
            NetworkPlayer player = proxy.player(uniqueId);
            return player != null && AudienceExtensions.hasPermission(player, settings.bypassPermission());
        }
        return false;
    }

    /** Знает ли сейчас, что у игрока есть привязка. */
    public boolean isLinked(UUID uniqueId) {
        return Boolean.TRUE.equals(linked.get(uniqueId));
    }

    private void authenticated(UUID uniqueId) {
        verification.bindings(uniqueId).thenAccept(bindings -> {
            boolean has = !bindings.isEmpty();
            linked.put(uniqueId, has);
            if (!has && settings.remind() && botsRunning && scheduler != null) {
                scheduler.schedule(() -> remind(uniqueId), settings.remindDelay().toMillis(), TimeUnit.MILLISECONDS);
            }
        });
    }

    private void refresh(UUID uniqueId) {
        if (linked.containsKey(uniqueId)) {
            verification.bindings(uniqueId).thenAccept(bindings -> linked.computeIfPresent(uniqueId, (id, old) -> !bindings.isEmpty()));
        }
    }

    private void remind(UUID uniqueId) {
        if (proxy == null || !Boolean.FALSE.equals(linked.get(uniqueId))) {
            return;
        }
        NetworkPlayer player = proxy.player(uniqueId);
        if (player != null) {
            player.sendMessage(MessageComponents.deserialize(Messages.LINK.REMINDER.text(), messages.format()));
            Messages.LINK.REMINDER.play(uniqueId, Map.of());
        }
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
        linked.clear();
    }
}
