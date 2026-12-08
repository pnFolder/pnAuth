package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** История успешных входов: время, IP и способ. Хранится в общем хранилище, поэтому видна со всей сети. */
public final class LoginLog implements AutoCloseable {
    public static final String NAMESPACE = "pnauth-login-log";
    private static final String KEY = "log";
    /** Сколько последних входов помнить на игрока. */
    static final int KEEP = 50;

    /** Один вход; {@code method} — имя {@link UserAuthenticatedEvent.Cause}. */
    public record Entry(long at, String ip, String method) {
    }

    private final Map<UUID, String> ips = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions = new ArrayList<>();

    public LoginLog(EventScope events, AddonStorage store) {
        subscriptions.add(events.subscribe(AuthenticationAttemptEvent.class, event -> {
            if (event.ip() != null) {
                ips.put(event.uniqueId(), event.ip());
            }
        }));
        subscriptions.add(events.subscribe(UserAuthenticatedEvent.class, event -> {
            String ip = ips.remove(event.uniqueId());
            Entry entry = new Entry(System.currentTimeMillis(), ip == null ? "" : ip, event.cause().name());
            // Читаем и пишем целиком: за раз вход одного игрока один, гонки между двумя входами нет.
            read(store, event.uniqueId()).thenCompose(old -> store.put(event.uniqueId(), KEY, write(add(old, entry))))
                .exceptionally(error -> null);
        }));
    }

    /** Входы игрока, новые первыми. */
    public static CompletableFuture<List<Entry>> read(AddonStorage store, UUID player) {
        return store.get(player, KEY).thenApply(raw -> parse(raw.orElse("")));
    }

    static List<Entry> add(List<Entry> old, Entry entry) {
        List<Entry> result = new ArrayList<>();
        result.add(entry);
        result.addAll(old);
        return result.size() > KEEP ? new ArrayList<>(result.subList(0, KEEP)) : result;
    }

    static String write(List<Entry> entries) {
        StringBuilder text = new StringBuilder();
        for (Entry entry : entries) {
            text.append(entry.at()).append('|').append(entry.ip().replace("|", "").replace("\n", ""))
                .append('|').append(entry.method()).append('\n');
        }
        return text.toString();
    }

    /** Битые строки пропускаются: история не должна ломать команду. */
    static List<Entry> parse(String raw) {
        List<Entry> entries = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length != 3) {
                continue;
            }
            try {
                entries.add(new Entry(Long.parseLong(parts[0]), parts[1], parts[2]));
            } catch (NumberFormatException skipped) {
                // строка повреждена
            }
        }
        return entries;
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }
}
