package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * «Вошли, способ такой-то»: пишет в бот об успешном входе. Регистрация и принудительный вход админом
 * не считаются; если вход и так подтверждали в боте, не пишет.
 */
public final class LoginNotice implements AutoCloseable {
    /** Ключ {@code ip} в {@code Notice} пуст, если адрес неизвестен. */
    public record Notice(UUID player, String ip, String method) {
    }

    private final Map<UUID, String> ips = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions = new ArrayList<>();

    public LoginNotice(EventScope events, java.util.function.BooleanSupplier enabled,
                       Function<UUID, CompletableFuture<Boolean>> confirmedInBot,
                       java.util.function.Consumer<Notice> notify) {
        subscriptions.add(events.subscribe(AuthenticationAttemptEvent.class, event -> {
            if (event.ip() != null) {
                ips.put(event.uniqueId(), event.ip());
            }
        }));
        subscriptions.add(events.subscribe(UserAuthenticatedEvent.class, event -> {
            String ip = ips.remove(event.uniqueId());
            if (!enabled.getAsBoolean() || !reported(event.cause())) {
                return;
            }
            confirmedInBot.apply(event.uniqueId()).thenAccept(confirmed -> {
                if (!confirmed) {
                    notify.accept(new Notice(event.uniqueId(), ip == null ? "" : ip, event.cause().name()));
                }
            });
        }));
    }

    /** О каких способах входа сообщаем. */
    static boolean reported(UserAuthenticatedEvent.Cause cause) {
        return switch (cause) {
            case PASSWORD, TOTP, PREMIUM, SESSION -> true;
            case REGISTER, ADMIN, BYPASS -> false;
        };
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }
}
