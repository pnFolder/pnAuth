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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.time.Duration;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.service.SecurityIncidents.Incident;
import ru.privatenull.pnauth.service.SecurityIncidents.Kind;

/**
 * Один аккаунт — один прокси.
 *
 * <p>Вошедший занимает ник в общей базе одним атомарным запросом: из двух прокси, где пароль ввели
 * одновременно, ник получает только один, второго выгоняет. Пока игрок в игре, отметка обновляется;
 * другой прокси с тем же ником не пускает уже на этапе подключения. Отметка упавшего прокси гаснет сама
 * за {@link #timeout}.
 *
 * <p>Каждый запуск прокси получает свой случайный номер, поэтому защита работает, даже если в config.yml → network
 * у всех прокси одинаковый node-id. Если база недоступна, на подключении игрока не пускают.
 */
public final class OnlinePresence implements AutoCloseable {
    public static final String NAMESPACE = "pnauth-presence";
    private static final String KEY = "node";
    /** Когда начался вход: давний игрок побеждает новичка. Запись {@code узел|миллисекунды}. */
    public static final String SINCE_NAMESPACE = "pnauth-presence-since";
    /** Просьба выгнать новичка: давний игрок вернулся. Значение — узел, который должен выгнать своего игрока. */
    public static final String EVICT_NAMESPACE = "pnauth-presence-evict";
    /** Какие ники держит узел: владелец — {@code node-id}, ключ — ник, значение — запуск. Нужно, чтобы снять следы упавшего запуска. */
    public static final String NODE_NAMESPACE = "pnauth-presence-node";
    private static final String SINCE_KEY = "since";
    private static final String EVICT_KEY = "evict";
    private static volatile boolean kickWhenLost;
    /** Столько живёт отметка без обновления. */
    static final long LIFETIME_MILLIS = 30_000L;
    private static volatile long lifetime = LIFETIME_MILLIS;

    /** Меньше этого срока короткий сбой сети отдавал бы ник другому прокси при живом игроке. */
    public static final long MIN_LIFETIME_MILLIS = 15_000L;
    /** Больше этого срока ник упавшего прокси висел бы слишком долго; всё, что выше, обрезается. */
    public static final long MAX_LIFETIME_MILLIS = 600_000L;
    /** Запас сверху таймаута прокси: пока тот не отключил оборванных игроков, ник отдавать нельзя. */
    static final long PROXY_MARGIN_MILLIS = 15_000L;
    private static volatile long configured = LIFETIME_MILLIS;
    private static volatile long proxyMillis;

    /** {@code config.yml → network.cluster.session-timeout}: через сколько ник упавшего прокси освобождается. */
    public static void timeout(Duration value) {
        configured = value == null ? LIFETIME_MILLIS : value.toMillis();
        recompute();
    }

    /**
     * Таймаут чтения самого прокси ({@code read-timeout} в velocity.toml, {@code timeout} в BungeeCord). Оборванного игрока
     * прокси отключает не раньше: освободить ник раньше значит впустить двойника, пока первый ещё числится в игре.
     */
    public static void proxyTimeout(Duration value) {
        proxyMillis = value == null ? 0L : Math.max(0L, value.toMillis());
        recompute();
    }

    /** Выше этого таймаута прокси ник пришлось бы держать дольше потолка: защита не гарантируется. */
    public static final long MAX_PROXY_TIMEOUT_MILLIS = 120_000L;

    /** Текст ошибки, если таймаут прокси слишком велик для защиты; {@code null}, если всё в порядке. */
    public static String proxyTimeoutProblem() {
        if (proxyMillis <= MAX_PROXY_TIMEOUT_MILLIS) {
            return null;
        }
        return "таймаут прокси " + proxyMillis / 1000 + " с больше допустимых " + MAX_PROXY_TIMEOUT_MILLIS / 1000
            + " с: оборванный игрок числился бы в игре дольше, чем можно держать его ник, и защита от двойного входа не работала бы."
            + " Уменьшите read-timeout (Velocity) или timeout (BungeeCord) либо отключите network.cluster.single-session.";
    }

    private static void recompute() {
        long base = Math.max(configured, proxyMillis > 0 ? proxyMillis + PROXY_MARGIN_MILLIS : 0L);
        lifetime = Math.min(MAX_LIFETIME_MILLIS, Math.max(MIN_LIFETIME_MILLIS, base));
    }

    /** Срок отметки, который действует сейчас, в миллисекундах. */
    public static long lifetimeMillis() {
        return lifetime;
    }

    /** Одной строкой: какой срок действует и почему он не равен настройке; {@code null}, если равен. */
    public static String lifetimeNote() {
        if (lifetime == configured) {
            return null;
        }
        String why = configured > MAX_LIFETIME_MILLIS ? "настройка выше потолка " + MAX_LIFETIME_MILLIS / 1000 + " с"
            : configured < MIN_LIFETIME_MILLIS ? "настройка ниже минимума " + MIN_LIFETIME_MILLIS / 1000 + " с"
            : "таймаут самого прокси " + proxyMillis / 1000 + " с плюс запас " + PROXY_MARGIN_MILLIS / 1000 + " с";
        return "срок отметки ника " + lifetime / 1000 + " с вместо " + configured / 1000 + " с: " + why;
    }

    /** {@code network.cluster.on-lost-connection: KICK}: при потере связи игроков этого прокси выгоняют сразу. */
    public static void kickWhenLost(boolean value) {
        kickWhenLost = value;
    }

    /** Отметка обновляется пять раз за свой срок: вернувшуюся связь прокси замечает быстро. */
    public static Duration refreshEvery() {
        return Duration.ofMillis(Math.max(2_000L, lifetime / 5));
    }

    private final PresenceStore store;
    private final String instance;
    private final String nodeId;
    private final Predicate<UUID> online;
    private final Consumer<UUID> kick;
    private final Executor executor;
    private final LongSupplier clock;
    private final Map<UUID, String> mine = new ConcurrentHashMap<>();
    /** Когда каждый из игроков этого прокси вошёл. */
    private final Map<UUID, Long> started = new ConcurrentHashMap<>();
    /** Ники, о которых давний игрок уже попросил выгнать новичка. */
    private final java.util.Set<String> asked = ConcurrentHashMap.newKeySet();
    private final List<EventSubscription> subscriptions = new ArrayList<>();
    private volatile Consumer<Incident> incidents = incident -> {
    };
    /** Когда последний раз удалось обратиться к общему хранилищу. */
    private volatile long lastGood;
    /** Связь потеряна дольше срока отметки: ник мог занять другой прокси. */
    private volatile boolean lost;

    /** Куда сообщать о сбоях: журнал, диагностика, администраторы. Вызывается из потока обновления. */
    public void incidents(Consumer<Incident> receiver) {
        this.incidents = receiver != null ? receiver : incident -> {
        };
    }

    private void report(Kind kind, String player, String detail) {
        try {
            incidents.accept(new Incident(clock.getAsLong(), kind, player, detail));
        } catch (RuntimeException broken) {
            // Сбой оповещения не должен ломать защиту.
        }
    }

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

    OnlinePresence(EventScope events, PresenceStore store, String nodeId, Predicate<UUID> online,
                   Consumer<UUID> kick, Executor executor, LongSupplier clock) {
        this.store = store;
        this.lastGood = clock.getAsLong();
        this.nodeId = nodeId == null || nodeId.isBlank() ? "proxy" : nodeId;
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
        started.put(playerId, clock.getAsLong());
        String holder;
        try {
            holder = take(owner);
        } catch (RuntimeException databaseDown) {
            // Пустили на подключении, значит ник был свободен; занять попробует следующее обновление.
            return;
        }
        if (instance.equals(holder)) {
            writeSince(owner, playerId);
            writeNode(owner);
            return;
        }
        mine.remove(playerId, owner);
        started.remove(playerId);
        kick.accept(playerId);
        report(Kind.CONFLICT, owner, "одновременный вход: ник уже держит " + holder + ", второй вход выгнан");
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
        String since = sinceValue(playerId);
        started.remove(playerId);
        asked.remove(owner);
        try {
            store.release(NAMESPACE, owner, KEY, instance, clock.getAsLong());
            store.release(SINCE_NAMESPACE, owner, SINCE_KEY, since, clock.getAsLong());
            store.release(NODE_NAMESPACE, nodeId, owner, instance, clock.getAsLong());
        } catch (RuntimeException databaseDown) {
            // Отметка погаснет сама.
        }
    }

    /** Обновляет отметки; вызывать каждые {@link #refreshEvery()}. */
    public void refresh() {
        run(this::refreshNow);
    }

    private boolean frozen(UUID playerId) {
        try {
            return store.find(AccountProtection.NAMESPACE,
                playerId.toString(), AccountProtection.FROZEN,
                System.currentTimeMillis()).isPresent();
        } catch (RuntimeException databaseDown) {
            return false;
        }
    }

    /** Потеряна ли связь с общим хранилищем дольше срока отметки: пока да, ники этого прокси под вопросом. */
    public boolean lost() {
        return lost;
    }

    private String sinceValue(UUID playerId) {
        return instance + "|" + started.getOrDefault(playerId, 0L);
    }

    /** Записывает начало входа; остаток от прошлого входа с этого же прокси заменяется. */
    private void writeSince(String owner, UUID playerId) {
        try {
            long now = clock.getAsLong();
            String value = sinceValue(playerId);
            String found = store.claim(SINCE_NAMESPACE, owner, SINCE_KEY, value, now + lifetime, now);
            if (!value.equals(found) && found != null && found.startsWith(instance + "|")) {
                store.release(SINCE_NAMESPACE, owner, SINCE_KEY, found, now);
                store.claim(SINCE_NAMESPACE, owner, SINCE_KEY, value, now + lifetime, now);
            }
        } catch (RuntimeException databaseDown) {
            // Запись нужна только чтобы рассудить двойной вход; без неё уступит тот, кто вернулся.
        }
    }

    /** Записывает, что ник держит этот запуск узла; остаток от прошлого запуска заменяется. */
    private void writeNode(String owner) {
        try {
            long now = clock.getAsLong();
            String found = store.claim(NODE_NAMESPACE, nodeId, owner, instance, now + lifetime, now);
            if (found != null && !instance.equals(found)) {
                store.release(NODE_NAMESPACE, nodeId, owner, found, now);
                store.claim(NODE_NAMESPACE, nodeId, owner, instance, now + lifetime, now);
            }
        } catch (RuntimeException databaseDown) {
            // Только для уборки после падения.
        }
    }

    /**
     * Снимает ники, которые держал прошлый запуск этого узла: он упал и сам их не отпустил. Вызывать один раз при старте.
     * Если два прокси работают с одним {@code node-id}, чужие отметки снимутся и вернутся на ближайшем обновлении:
     * у каждого прокси должен быть свой {@code node-id}.
     *
     * @return сколько ников освобождено; {@code -1}, если хранилище недоступно
     */
    public int cleanLeftovers() {
        try {
            long now = clock.getAsLong();
            int freed = 0;
            for (var entry : store.entries(NODE_NAMESPACE, nodeId, now).entrySet()) {
                String old = entry.getValue();
                if (old.equals(instance)) {
                    continue;
                }
                if (old.equals(store.find(NAMESPACE, entry.getKey(), KEY, now).orElse(null))) {
                    store.release(NAMESPACE, entry.getKey(), KEY, old, now);
                    freed++;
                }
                store.release(NODE_NAMESPACE, nodeId, entry.getKey(), old, now);
            }
            return freed;
        } catch (RuntimeException databaseDown) {
            return -1;
        }
    }

    /** Кто держит ник сейчас: запуск узла; пусто, если ник свободен. */
    public java.util.Optional<String> holder(String username) {
        return store.find(NAMESPACE, owner(username), KEY, clock.getAsLong());
    }

    /**
     * Снимает отметку ника силой: когда прокси, который его держал, не вернётся. Если игрок на самом деле ещё в игре
     * на живом прокси, тот займёт ник снова при ближайшем обновлении.
     *
     * @return кто держал ник; пусто, если он был свободен
     */
    public java.util.Optional<String> forceRelease(String username) {
        String owner = owner(username);
        long now = clock.getAsLong();
        var holder = store.find(NAMESPACE, owner, KEY, now);
        holder.ifPresent(value -> {
            store.release(NAMESPACE, owner, KEY, value, now);
            report(Kind.FORCED, owner, "администратор снял отметку ника, её держал " + value);
        });
        return holder;
    }

    /** Ники этого запуска: ник → сколько секунд играет. */
    public Map<String, Long> heldPlayers() {
        Map<String, Long> result = new java.util.TreeMap<>();
        long now = clock.getAsLong();
        mine.forEach((playerId, owner) -> result.put(owner, (now - started.getOrDefault(playerId, now)) / 1000));
        return result;
    }

    /** Когда начал играть {@code holder}; -1, если неизвестно. */
    private long sinceOf(String owner, String holder) {
        try {
            String value = store.find(SINCE_NAMESPACE, owner, SINCE_KEY, clock.getAsLong()).orElse("");
            int bar = value.lastIndexOf('|');
            if (bar > 0 && value.substring(0, bar).equals(holder)) {
                return Long.parseLong(value.substring(bar + 1));
            }
        } catch (RuntimeException unknown) {
            // Неизвестно.
        }
        return -1L;
    }

    /** Давний игрок вернулся и просит выгнать новичка с этого прокси. */
    private boolean evicted(String owner) {
        try {
            return store.find(EVICT_NAMESPACE, owner, EVICT_KEY, clock.getAsLong()).filter(instance::equals).isPresent();
        } catch (RuntimeException databaseDown) {
            return false;
        }
    }

    private void askToEvict(String owner, String holder) {
        try {
            long now = clock.getAsLong();
            store.claim(EVICT_NAMESPACE, owner, EVICT_KEY, holder, now + lifetime, now);
        } catch (RuntimeException databaseDown) {
            asked.remove(owner);
        }
    }

    private void evict(UUID playerId, String owner) {
        String since = sinceValue(playerId);
        mine.remove(playerId, owner);
        started.remove(playerId);
        try {
            long now = clock.getAsLong();
            store.release(NAMESPACE, owner, KEY, instance, now);
            store.release(SINCE_NAMESPACE, owner, SINCE_KEY, since, now);
            store.release(EVICT_NAMESPACE, owner, EVICT_KEY, instance, now);
            store.release(NODE_NAMESPACE, nodeId, owner, instance, now);
        } catch (RuntimeException databaseDown) {
            // Отметки погаснут сами.
        }
        kick.accept(playerId);
        report(Kind.EVICTED, owner, "на другом прокси вернулся давний игрок с этим ником; этот, более поздний вход выгнан");
    }

    void refreshNow() {
        long now = clock.getAsLong();
        AtomicInteger reached = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();
        AtomicInteger duplicates = new AtomicInteger();
        AtomicInteger standing = new AtomicInteger();
        mine.forEach((playerId, owner) -> {
            if (!online.test(playerId)) {
                release(playerId);
                return;
            }
            String holder;
            try {
                holder = take(owner);
            } catch (RuntimeException databaseDown) {
                failed.incrementAndGet();
                return;
            }
            reached.incrementAndGet();
            // Заморозили из бота, возможно подключённого к другому прокси.
            if (frozen(playerId)) {
                kick.accept(playerId);
                return;
            }
            if (instance.equals(holder)) {
                asked.remove(owner);
                if (evicted(owner)) {
                    evict(playerId, owner);
                } else {
                    writeSince(owner, playerId);
                    writeNode(owner);
                }
                return;
            }
            // Отметка успела погаснуть, и ник занял другой прокси. Остаётся давний игрок: если он здесь, новичка
            // просят уйти, если новичок здесь, уходит он сам.
            long theirs = sinceOf(owner, holder);
            if (theirs > started.getOrDefault(playerId, Long.MAX_VALUE)) {
                standing.incrementAndGet();
                if (asked.add(owner)) {
                    askToEvict(owner, holder);
                    report(Kind.DUPLICATE, owner, "пока этот прокси (" + instance + ") не отвечал, ник занял " + holder
                        + " (вошёл позже); давний игрок остаётся здесь, новичка выгонят");
                }
                return;
            }
            mine.remove(playerId, owner);
            started.remove(playerId);
            kick.accept(playerId);
            duplicates.incrementAndGet();
            report(Kind.DUPLICATE, owner, "пока этот прокси (" + instance + ") не отвечал, ник занял " + holder
                + "; игрока выгнали с этого прокси");
        });
        if (reached.get() > 0) {
            if (lost) {
                lost = false;
                report(Kind.RECOVERED, "", "связь с общим хранилищем вернулась через " + (now - lastGood) / 1000
                    + " с; перепроверено игроков: " + reached.get() + ", выгнано двойных входов: " + duplicates.get()
                    + ", остаются как давние: " + standing.get());
            }
            lastGood = now;
        } else if (failed.get() > 0 && !lost && now - lastGood > (kickWhenLost ? lifetime / 2 : lifetime)) {
            lost = true;
            int players = failed.get();
            if (kickWhenLost) {
                mine.forEach((playerId, owner) -> kick.accept(playerId));
                mine.clear();
                started.clear();
            }
            report(Kind.LEASE_LOST, "", "нет связи с общим хранилищем " + (now - lastGood) / 1000 + " с при сроке отметки "
                + lifetime / 1000 + " с: ники " + players + " игроков этого прокси мог занять другой; "
                + (kickWhenLost ? "игроки этого прокси выгнаны" : "игроки остаются до возврата связи") + "; новых игроков не пускаем");
        }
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
