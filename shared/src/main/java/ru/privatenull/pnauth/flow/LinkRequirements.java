package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.verification.VerificationBinding;
import java.util.Set;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MessengersFile;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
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

/**
 * Привязки к мессенджерам после входа: помнит, есть ли у игрока привязка, напоминает привязаться
 * и не пускает без привязки на серверы из {@code messengers/common.yml → link}.
 */
public final class LinkRequirements implements AutoCloseable {
    private final NetworkProxy proxy;
    private final VerificationService verification;
    private final AuthMessages messages;
    private final boolean botsRunning;
    private final ScheduledExecutorService scheduler;
    /** Есть ли у игрока в сети хоть одна привязка. */
    private final Map<UUID, Boolean> linked = new ConcurrentHashMap<>();
    /** Какие именно мессенджеры привязаны. */
    private final Map<UUID, Set<String>> methods = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions;

    public LinkRequirements(
        EventScope events,
        NetworkProxy proxy,
        VerificationService verification,
        AuthMessages messages,
        boolean botsRunning,
        ScheduledExecutorService scheduler
    ) {
        this.proxy = proxy;
        this.verification = verification;
        this.messages = messages;
        this.botsRunning = botsRunning;
        this.scheduler = scheduler;
        this.subscriptions = List.of(
            events.subscribe(UserAuthenticatedEvent.class, event -> authenticated(event.uniqueId())),
            events.subscribe(VerificationBoundEvent.class, event -> {
                methods.computeIfAbsent(event.binding().uniqueId(), id -> ConcurrentHashMap.newKeySet()).add(event.binding().providerId());
                linked.put(event.binding().uniqueId(), true);
            }),
            events.subscribe(VerificationUnboundEvent.class, event -> refresh(event.previousBinding().uniqueId())),
            events.subscribe(UserQuitEvent.class, event -> linked.remove(event.uniqueId()))
        );
    }

    /** Можно ли игроку на этот сервер: сервер не требует привязки, привязка есть или есть право обхода. */
    public boolean mayEnter(UUID uniqueId, String server) {
        if (uniqueId == null || !Config.MESSENGERS.LINK.requiresLink(server)) {
            return true;
        }
        // Привязать или отвязать могли в Hub: события сюда не приходят, поэтому перечитываем.
        refresh(uniqueId);
        if (Config.MESSENGERS.LINK.allowsMethods(methods.getOrDefault(uniqueId, Set.of()))) {
            return true;
        }
        NetworkPlayer player = proxy == null ? null : proxy.player(uniqueId);
        return player != null && Config.MESSENGERS.LINK.bypassAccess().allows(player, MessengersFile.Link.BYPASS_NODE);
    }

    /** Знает ли сейчас, что у игрока есть привязка. */
    public boolean isLinked(UUID uniqueId) {
        return Boolean.TRUE.equals(linked.get(uniqueId));
    }

    private void authenticated(UUID uniqueId) {
        verification.bindings(uniqueId).thenAccept(bindings -> {
            boolean has = !bindings.isEmpty();
            methods.put(uniqueId, providers(bindings));
            linked.put(uniqueId, has);
            if (!has && Config.MESSENGERS.LINK.REMIND && botsRunning && scheduler != null) {
                scheduler.schedule(() -> OfferHold.whenFree(uniqueId, () -> remind(uniqueId)),
                    Config.MESSENGERS.LINK.REMIND_AFTER.toMillis(), TimeUnit.MILLISECONDS);
            }
        });
    }

    private void refresh(UUID uniqueId) {
        if (linked.containsKey(uniqueId)) {
            verification.bindings(uniqueId).thenAccept(bindings -> {
                methods.put(uniqueId, providers(bindings));
                linked.computeIfPresent(uniqueId, (id, old) -> !bindings.isEmpty());
            });
        }
    }

    private static Set<String> providers(List<VerificationBinding> bindings) {
        Set<String> result = ConcurrentHashMap.newKeySet();
        bindings.forEach(binding -> result.add(binding.providerId()));
        return result;
    }

    private void remind(UUID uniqueId) {
        if (proxy == null || !Boolean.FALSE.equals(linked.get(uniqueId))) {
            return;
        }
        NetworkPlayer player = proxy.player(uniqueId);
        if (player != null) {
            player.sendMessage(MessageComponents.deserialize(Config.TEXTS.MESSENGERS.LINK.REMINDER.text(), messages.format()));
            Config.TEXTS.MESSENGERS.LINK.REMINDER.play(uniqueId, Map.of());
        }
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
        linked.clear();
        methods.clear();
    }
}
