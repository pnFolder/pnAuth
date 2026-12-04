package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.security.AccountProtection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * «Вход с нового места»: пишет в бот после входа по паролю с незнакомого IP. Если вход и так
 * подтверждают в боте, не пишет: игрок только что сам нажал «Это я».
 */
public final class NewPlaceNotice implements AutoCloseable {
    private final Map<UUID, String> ips = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions = new ArrayList<>();

    public NewPlaceNotice(EventScope events, AccountProtection protection,
                          Function<UUID, CompletableFuture<Boolean>> confirmedInBot,
                          BiConsumer<UUID, String> notify, Executor executor) {
        subscriptions.add(events.subscribe(AuthenticationAttemptEvent.class, event -> {
            if (event.ip() != null) {
                ips.put(event.uniqueId(), event.ip());
            }
        }));
        subscriptions.add(events.subscribe(UserAuthenticatedEvent.class, event -> {
            String ip = ips.remove(event.uniqueId());
            var cause = event.cause();
            if (ip == null || cause != UserAuthenticatedEvent.Cause.PASSWORD && cause != UserAuthenticatedEvent.Cause.TOTP) {
                return;
            }
            executor.execute(() -> {
                boolean fresh = protection.arrivedFromNewPlace(event.uniqueId(), ip);
                if (fresh && protection.settings().newPlaceNotice() && !protection.trusted(event.uniqueId(), ip)) {
                    confirmedInBot.apply(event.uniqueId()).thenAccept(confirmed -> {
                        if (!confirmed) {
                            notify.accept(event.uniqueId(), ip);
                        }
                    });
                }
            });
        }));
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }
}
