package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.event.AdmissionEvaluatedEvent;
import ru.privatenull.pnauth.event.UserRegisteredEvent;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AccountDirectory;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import ru.privatenull.pnauth.message.DisplayFormats;

/**
 * Сообщает админам о мультиаккаунтах: новый аккаунт с IP, где уже есть другие, и отказ по лимиту
 * регистраций. Получают игроки с правом {@link #PERMISSION}, кто не выключил это через /pnauth alerts,
 * и консоль.
 */
public final class MultiAccountAlerts implements AutoCloseable {
    public static final String PERMISSION = "pnauth.admin.alerts";
    /** Кто выключил уведомления: запись в данных расширений, владелец — UUID админа. */
    public static final String NAMESPACE = "pnauth-alerts";
    public static final String MUTED = "muted";
    private static final int MAX_NAMES = 10;
    private static final long BLOCKED_REPEAT_MILLIS = 10 * 60_000L;

    private final NetworkProxy proxy;
    private final AccountDirectory repository;
    private final AuthMessages messages;
    private final PnAuthYamlConfig files;
    private final Executor executor;
    private final Consumer<String> console;
    private final LongSupplier clock;
    private final Map<String, Long> lastBlocked = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions;

    public MultiAccountAlerts(
        EventScope events,
        NetworkProxy proxy,
        AccountDirectory repository,
        AuthMessages messages,
        PnAuthYamlConfig files,
        Executor executor,
        Consumer<String> console
    ) {
        this(events, proxy, repository, messages, files, executor, console, System::currentTimeMillis);
    }

    MultiAccountAlerts(
        EventScope events,
        NetworkProxy proxy,
        AccountDirectory repository,
        AuthMessages messages,
        PnAuthYamlConfig files,
        Executor executor,
        Consumer<String> console,
        LongSupplier clock
    ) {
        this.proxy = proxy;
        this.repository = repository;
        this.messages = messages;
        this.files = files;
        this.executor = executor;
        this.console = console;
        this.clock = clock;
        this.subscriptions = List.of(
            events.subscribe(UserRegisteredEvent.class, event -> {
                if (!event.administrative()) {
                    run(() -> registered(event.uniqueId(), event.username(), event.ip()));
                }
            }),
            events.subscribe(AdmissionEvaluatedEvent.class, event -> {
                if (event.decision().reason() == AdmissionDecision.Reason.REGISTERED_IP_LIMIT) {
                    run(() -> blocked(event.username(), event.ip(), event.decision().accounts()));
                }
            })
        );
    }

    /** Выключены ли уведомления у админа. */
    public static boolean muted(AccountDirectory repository, UUID admin, long now) {
        return repository.findAddonData(NAMESPACE, admin.toString(), MUTED, now).isPresent();
    }

    /** Переключает уведомления админа; возвращает true, если теперь они включены. */
    public static boolean toggle(AccountDirectory repository, UUID admin, long now) {
        if (muted(repository, admin, now)) {
            repository.deleteAddonData(NAMESPACE, admin.toString(), MUTED);
            return true;
        }
        repository.putAddonData(NAMESPACE, admin.toString(), MUTED, "1", null, now);
        return false;
    }

    private void run(Runnable task) {
        try {
            executor.execute(task);
        } catch (RuntimeException rejected) {
            // Плагин выключается: уведомление уже не нужно.
        }
    }

    void registered(UUID uniqueId, String username, String ip) {
        SecurityFile.AccountsPerIp settings = files.security.ACCOUNTS_PER_IP;
        if (!settings.ALERTS.ENABLED || !settings.ALERTS.ON_REGISTER || ip == null || ip.isBlank() || settings.ignores(ip)) {
            return;
        }
        List<AuthRecord> others = repository.findByIp(ip).stream()
            .filter(record -> !record.uniqueId().equals(uniqueId))
            .toList();
        int total = others.size() + 1;
        if (others.isEmpty() || total < settings.ALERTS.FROM) {
            return;
        }
        send(Config.TEXTS.ADMIN.ADMIN.ALTS.REGISTERED, Map.of(
            "player", username,
            "ip", ip,
            "count", Integer.toString(total),
            "accounts", names(others.stream().map(MultiAccountAlerts::name).toList(), messages.formats())));
    }

    void blocked(String username, String ip, List<String> accounts) {
        if (!files.security.ACCOUNTS_PER_IP.ALERTS.ENABLED || !files.security.ACCOUNTS_PER_IP.ALERTS.ON_REFUSED || ip == null || ip.isBlank()) {
            return;
        }
        long now = clock.getAsLong();
        Long last = lastBlocked.get(ip);
        if (last != null && now - last < BLOCKED_REPEAT_MILLIS) {
            return;
        }
        lastBlocked.put(ip, now);
        lastBlocked.values().removeIf(time -> now - time >= BLOCKED_REPEAT_MILLIS);
        List<String> names = accounts != null && !accounts.isEmpty() ? accounts
            : repository.findByIp(ip).stream()
                .filter(record -> ip.equals(record.registeredIp()))
                .map(MultiAccountAlerts::name)
                .toList();
        send(Config.TEXTS.ADMIN.ADMIN.ALTS.BLOCKED, Map.of(
            "player", username != null ? username : "?",
            "ip", ip,
            "count", Integer.toString(names.size()),
            "accounts", names.isEmpty() ? "—" : names(names, messages.formats())));
    }

    private void send(Message alert, Map<String, String> values) {
        String text = messages.text(alert, values);
        var component = MessageComponents.deserialize(text, messages.format());
        console.accept(MessageComponents.serializePlain(component).strip());
        if (proxy == null) {
            return;
        }
        long now = clock.getAsLong();
        for (NetworkPlayer player : proxy.getPlayers()) {
            if (AudienceExtensions.hasPermission(player, PERMISSION) && !muted(repository, player.getUniqueId(), now)) {
                player.sendMessage(component);
            }
        }
    }

    /** До десяти ников через запятую, остальные — числом. */
    static String names(List<String> names) {
        if (names.size() <= MAX_NAMES) {
            return String.join(", ", names);
        }
        return String.join(", ", names.subList(0, MAX_NAMES)) + " +" + (names.size() - MAX_NAMES);
    }

    /** То же, но в виде из config.yml → formats: «Steve, Alex и Bob». */
    static String names(List<String> names, DisplayFormats formats) {
        if (formats == null) {
            return names(names);
        }
        if (names.size() <= MAX_NAMES) {
            return formats.list(names);
        }
        return String.join(formats.separator(), names.subList(0, MAX_NAMES)) + " +" + (names.size() - MAX_NAMES);
    }

    private static String name(AuthRecord record) {
        return record.realName() != null && !record.realName().isBlank() ? record.realName() : record.username();
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }
}
