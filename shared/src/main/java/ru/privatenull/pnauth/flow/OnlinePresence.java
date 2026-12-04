package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.storage.AuthRepository;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Один аккаунт — один прокси.
 *
 * <p>Вошедший занимает ник в общей базе одним атомарным запросом: из двух прокси, где пароль ввели
 * одновременно, ник получает только один, второго выгоняет. Пока игрок в игре, отметка обновляется;
 * другой прокси с тем же ником не пускает уже на этапе подключения. Отметка упавшего прокси гаснет сама
 * за {@link #timeout}.
 *
 * <p>Каждый запуск прокси получает свой случайный номер, поэтому защита работает, даже если в network.yml
 * у всех прокси одинаковый node-id. Если база недоступна, на подключении игрока не пускают.
 */
public final class OnlinePresence implements AutoCloseable {
    public static final String NAMESPACE = "pnauth-presence";
    private static final String KEY = "node";
    /** Столько живёт отметка без обновления. */
    static final long LIFETIME_MILLIS = 30_000L;
    private static volatile long lifetime = LIFETIME_MILLIS;

    /** {@code network.yml → cluster.session-timeout}: через сколько ник упавшего прокси освобождается. */
    public static void timeout(java.time.Duration value) {
        // Меньше 5 секунд отметка гасла бы между обновлениями.
        lifetime = value == null ? LIFETIME_MILLIS : Math.max(5_000L, value.toMillis());
    }

    /** Отметка обновляется трижды за свой срок. */
    public static java.time.Duration refreshEvery() {
        return java.time.Duration.ofMillis(lifetime / 3);
    }

    private final PresenceStore store;
    private final String instance;
    private final Predicate<UUID> online;
    private final Consumer<UUID> kick;
    private final Executor executor;
    private final LongSupplier clock;
    private final Map<UUID, String> mine = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions = new ArrayList<>();

    public OnlinePresence(EventScope events, AuthRepository repository, String nodeId, Predicate<UUID> online,
                          Consumer<UUID> kick, Executor executor) {
        this(events, repository, nodeId, online, kick, executor, System::currentTimeMillis);
    }

    /** Режим HUB: отметки лежат в Hub. */
    public OnlinePresence(EventScope events, PresenceStore store, String nodeId, Predicate<UUID> online,
                          Consumer<UUID> kick, Executor executor) {
        this(events, store, nodeId, online, kick, executor, System::currentTimeMillis);
    }

    OnlinePresence(EventScope events, AuthRepository repository, String nodeId, Predicate<UUID> online,
                   Consumer<UUID> kick, Executor executor, LongSupplier clock) {
        this(events, PresenceStore.of(repository), nodeId, online, kick, executor, clock);
    }

    private OnlinePresence(EventScope events, PresenceStore store, String nodeId, Predicate<UUID> online,
                           Consumer<UUID> kick, Executor executor, LongSupplier clock) {
        this.store = store;
        byte[] random = new byte[4];
        new SecureRandom().nextBytes(random);
        this.instance = (nodeId == null || nodeId.isBlank() ? "proxy" : nodeId) + "#" + HexFormat.of().formatHex(random);
        this.online = online;
        this.kick = kick;
        this.executor = executor;
        this.clock = clock;
        // Сразу, в том же потоке: второй вошедший вылетает раньше, чем доберётся до основного сервера.
        subscriptions.add(events.subscribe(UserAuthenticatedEvent.class,
            event -> claim(event.uniqueId(), event.username())));
        subscriptions.add(events.subscribe(UserQuitEvent.class, event -> run(() -> release(event.uniqueId()))));
    }

    /** Номер этого запуска прокси: {@code node-id#случайные}. */
    public String instance() {
        return instance;
    }

    private void run(Runnable task) {
        try {
            executor.execute(task);
        } catch (RuntimeException rejected) {
            // Плагин выключается.
        }
    }

    private static String owner(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    /**
     * Играет ли сейчас этот ник через другой прокси.
     *
     * @throws IllegalStateException база недоступна: вызывающий должен не пускать игрока
     */
    public boolean heldElsewhere(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        return store.find(NAMESPACE, owner(username), KEY, clock.getAsLong())
            .filter(holder -> !holder.equals(instance))
            .isPresent();
    }

    /** Занимает ник за этим прокси; ник уже занят другим — игрока выгоняют. */
    void claim(UUID playerId, String username) {
        if (playerId == null || username == null || username.isBlank()) {
            return;
        }
        String owner = owner(username);
        mine.put(playerId, owner);
        String holder;
        try {
            holder = take(owner);
        } catch (RuntimeException databaseDown) {
            // Пустили на подключении, значит ник был свободен; занять попробует следующее обновление.
            return;
        }
        if (!instance.equals(holder)) {
            mine.remove(playerId, owner);
            kick.accept(playerId);
        }
    }

    private String take(String owner) {
        long now = clock.getAsLong();
        return store.claim(NAMESPACE, owner, KEY, instance, now + lifetime, now);
    }

    /** Игроки, вошедшие до запуска защиты (перезагрузка плагина). */
    public void adopt(UUID playerId, String username) {
        run(() -> claim(playerId, username));
    }

    void release(UUID playerId) {
        String owner = mine.remove(playerId);
        if (owner == null) {
            return;
        }
        try {
            store.release(NAMESPACE, owner, KEY, instance, clock.getAsLong());
        } catch (RuntimeException databaseDown) {
            // Отметка погаснет сама.
        }
    }

    /** Обновляет отметки; вызывать каждые {@link #refreshEvery()}. */
    public void refresh() {
        run(this::refreshNow);
    }

    private boolean frozen(java.util.UUID playerId) {
        try {
            return store.find(ru.privatenull.pnauth.security.AccountProtection.NAMESPACE,
                playerId.toString(), ru.privatenull.pnauth.security.AccountProtection.FROZEN,
                System.currentTimeMillis()).isPresent();
        } catch (RuntimeException databaseDown) {
            return false;
        }
    }

    void refreshNow() {
        mine.forEach((playerId, owner) -> {
            if (!online.test(playerId)) {
                release(playerId);
                return;
            }
            String holder;
            try {
                holder = take(owner);
            } catch (RuntimeException databaseDown) {
                return;
            }
            // Заморозили из бота, возможно подключённого к другому прокси.
            if (frozen(playerId)) {
                kick.accept(playerId);
                return;
            }
            // Отметка успела погаснуть, и ник занял другой прокси: остаётся один, тот, у кого отметка.
            if (!instance.equals(holder)) {
                mine.remove(playerId, owner);
                kick.accept(playerId);
            }
        });
    }

    /** Сколько игроков этого прокси сейчас держат свой ник. */
    public int held() {
        return mine.size();
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
        List.copyOf(mine.keySet()).forEach(this::release);
    }
}
