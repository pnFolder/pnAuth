package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.files.MainFile;
import ru.privatenull.pnauth.config.Config;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.PasswordChangedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.VerificationResolvedEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.storage.AddonStore;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.Locale;

/**
 * Кто пытался войти в аккаунт: неверные пароли, неверные коды и отказы «Не я» в мессенджере.
 * Записи с одного IP складываются в одну; непросмотренные показываются при входе, пока игрок не ответит
 * «Это был я» или не сменит пароль.
 */
public final class LoginHistory implements AutoCloseable {
    public static final String NAMESPACE = "pnauth-login-history";
    private static final String KEY = "log";
    private static final Object LOCK = new Object();

    public enum Kind { PASSWORD, CODE, DENIED }

    /** Одна строка истории. */
    public record Entry(Instant first, Instant last, String ip, int count, Kind kind, boolean seen) {
        private String write() {
            return first.toEpochMilli() + "|" + last.toEpochMilli() + "|" + ip.replace("|", "") + "|" + count
                + "|" + kind.name() + "|" + (seen ? 1 : 0);
        }

        private Entry seenNow() {
            return new Entry(first, last, ip, count, kind, true);
        }
    }

    /** Кому ещё сообщить: боты мессенджеров. */
    @FunctionalInterface
    public interface Messenger {
        void alert(UUID playerId, String ip, int count);
    }

    private final AddonStore repository;
    private final AuthMessages messages;
    private final NetworkProxy proxy;
    private final Messenger messenger;
    private final Executor executor;
    private final LongSupplier clock;
    private final Map<UUID, Long> told = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastIp = new ConcurrentHashMap<>();
    private final List<EventSubscription> subscriptions = new ArrayList<>();
    private final Duration showAfter;

    public LoginHistory(EventScope events, NetworkProxy proxy, AddonStore repository, AuthMessages messages,
                        Messenger messenger, Executor executor) {
        this(events, proxy, repository, messages, messenger, executor, System::currentTimeMillis,
            Duration.ofSeconds(3));
    }

    LoginHistory(EventScope events, NetworkProxy proxy, AddonStore repository, AuthMessages messages,
                 Messenger messenger, Executor executor, LongSupplier clock,
                 Duration showAfter) {
        this.proxy = proxy;
        this.repository = repository;
        this.messages = messages;
        this.messenger = messenger;
        this.executor = executor;
        this.clock = clock;
        this.showAfter = showAfter;
        if (!alerts().ENABLED) {
            return;
        }
        subscriptions.add(events.subscribe(AuthenticationAttemptEvent.class, event -> {
            String ip = event.ip();
            if (ip != null && !ip.isBlank()) {
                lastIp.put(event.uniqueId(), ip);
            }
            AuthResult result = event.result();
            if (result == AuthResult.INVALID_PASSWORD || result == AuthResult.TOO_MANY_ATTEMPTS
                    || result == AuthResult.LOCKED_OUT || result == AuthResult.TOTP_INVALID) {
                run(() -> record(event.uniqueId(), ip,
                    result == AuthResult.TOTP_INVALID ? Kind.CODE : Kind.PASSWORD));
            }
        }));
        subscriptions.add(events.subscribe(VerificationResolvedEvent.class, event -> {
            UUID id = event.context().uniqueId();
            // Отказ в мессенджере значит, что пароль знает кто-то чужой.
            if (id != null && !event.approved() && event.context().operation() == AuthOperation.LOGIN
                    && event.reason() != null && event.reason().startsWith("Denied in")) {
                String ip = event.context().ip();
                run(() -> record(id, ip, Kind.DENIED));
            }
        }));
        subscriptions.add(events.subscribe(UserAuthenticatedEvent.class, event -> {
            UUID id = event.uniqueId();
            if (alerts().ON_JOIN) {
                CompletableFuture.delayedExecutor(this.showAfter.toMillis(), TimeUnit.MILLISECONDS)
                    .execute(() -> run(() -> OfferHold.whenFree(id, () -> show(id))));
            }
        }));
        subscriptions.add(events.subscribe(PasswordChangedEvent.class, event ->
            run(() -> acknowledge(repository, event.uniqueId(), clock.getAsLong()))));
    }

    private void run(Runnable task) {
        try {
            executor.execute(task);
        } catch (RuntimeException rejected) {
            // Плагин выключается.
        }
    }

    /** История, новые записи первыми. */
    public static List<Entry> read(AddonStore repository, UUID playerId, long now) {
        List<Entry> entries = new ArrayList<>();
        String raw = repository.findAddonData(NAMESPACE, playerId.toString(), KEY, now).orElse("");
        for (String line : raw.split("\n")) {
            String[] parts = line.split("\\|", -1);
            if (parts.length != 6) {
                continue;
            }
            try {
                entries.add(new Entry(Instant.ofEpochMilli(Long.parseLong(parts[0])),
                    Instant.ofEpochMilli(Long.parseLong(parts[1])), parts[2], Integer.parseInt(parts[3]),
                    Kind.valueOf(parts[4]), "1".equals(parts[5])));
            } catch (IllegalArgumentException broken) {
                // Испорченную строку пропускаем.
            }
        }
        return entries;
    }

    private static void write(AddonStore repository, UUID playerId, List<Entry> entries, long now) {
        repository.putAddonData(NAMESPACE, playerId.toString(), KEY,
            String.join("\n", entries.stream().map(Entry::write).toList()), null, now);
    }

    /** «Это был я»: записи остаются в истории, но больше не напоминают о себе. */
    public static boolean acknowledge(AddonStore repository, UUID playerId, long now) {
        synchronized (LOCK) {
            List<Entry> entries = read(repository, playerId, now);
            if (entries.stream().allMatch(Entry::seen)) {
                return false;
            }
            write(repository, playerId, entries.stream().map(Entry::seenNow).toList(), now);
            return true;
        }
    }

    void record(UUID playerId, String ip, Kind kind) {
        long now = clock.getAsLong();
        String from = ip == null || ip.isBlank() ? "—" : ip;
        int unseen;
        synchronized (LOCK) {
            List<Entry> entries = new ArrayList<>(read(repository, playerId, now));
            Entry merged = null;
            for (Entry entry : entries) {
                if (!entry.seen() && entry.kind() == kind && entry.ip().equals(from)
                        && now - entry.last().toEpochMilli() < alerts().MERGE_WITHIN.toMillis()) {
                    merged = entry;
                    break;
                }
            }
            if (merged != null) {
                entries.remove(merged);
            }
            entries.add(0, new Entry(merged != null ? merged.first() : Instant.ofEpochMilli(now),
                Instant.ofEpochMilli(now), from, merged != null ? merged.count() + 1 : 1, kind, false));
            write(repository, playerId, entries.subList(0, Math.min(entries.size(), alerts().keep())), now);
            unseen = entries.stream().filter(entry -> !entry.seen() && entry.kind() != Kind.DENIED)
                .mapToInt(Entry::count).sum();
        }
        // Про отказ «Не я» игрок знает: он сам его нажал.
        if (kind == Kind.DENIED || !alerts().MESSENGER || messenger == null || unseen < alerts().notifyFrom()) {
            return;
        }
        Long last = told.get(playerId);
        if (last == null || now - last >= alerts().REPEAT_EVERY.toMillis()) {
            told.put(playerId, now);
            messenger.alert(playerId, from, unseen);
        }
    }

    /** Что показать вошедшему: свои редкие опечатки с того же IP молча отмечаются просмотренными. */
    List<Entry> pending(UUID playerId, String ownIp) {
        long now = clock.getAsLong();
        synchronized (LOCK) {
            List<Entry> entries = read(repository, playerId, now);
            List<Entry> unseen = entries.stream().filter(entry -> !entry.seen()).toList();
            if (unseen.isEmpty()) {
                return List.of();
            }
            boolean denied = unseen.stream().anyMatch(entry -> entry.kind() == Kind.DENIED);
            int foreign = unseen.stream().filter(entry -> !entry.ip().equals(ownIp)).mapToInt(Entry::count).sum();
            int total = unseen.stream().mapToInt(Entry::count).sum();
            if (denied || foreign >= alerts().notifyFrom() || total >= alerts().notifyFrom() * 3) {
                return unseen;
            }
            if (foreign == 0) {
                write(repository, playerId, entries.stream().map(Entry::seenNow).toList(), now);
            }
            return List.of();
        }
    }

    private void show(UUID playerId) {
        NetworkPlayer player = proxy != null ? proxy.player(playerId) : null;
        if (player == null) {
            return;
        }
        List<Entry> unseen = pending(playerId, lastIp.getOrDefault(playerId, ""));
        if (unseen.isEmpty()) {
            return;
        }
        Set<String> ips = new LinkedHashSet<>();
        unseen.forEach(entry -> ips.add(entry.ip()));
        String shown = ips.size() <= 3 ? String.join(", ", ips)
            : String.join(", ", new ArrayList<>(ips).subList(0, 3)) + " +" + (ips.size() - 3);
        String text = (messages.views().revealsSecurity(playerId) ? Config.TEXTS.COMMANDS.SECURITY.ALERT
            : Config.TEXTS.COMMANDS.SECURITY.ALERT_HIDDEN).text(Map.of(
            "count", Integer.toString(unseen.stream().mapToInt(Entry::count).sum()),
            "date", messages.formats().date(unseen.get(0).last()),
            "ip", shown));
        player.sendMessage(MessageComponents.deserialize(text, messages.format()));
    }

    /** Строки для {@code /pnauth security}. */
    public static List<String> describe(List<Entry> entries, AuthMessages messages, boolean reveal) {
        if (entries.isEmpty()) {
            return List.of(Config.TEXTS.COMMANDS.SECURITY.EMPTY.text());
        }
        List<String> lines = new ArrayList<>();
        lines.add(Config.TEXTS.COMMANDS.SECURITY.HEADER.text());
        for (Entry entry : entries.subList(0, Math.min(10, entries.size()))) {
            lines.add(messages.text(line(entry.seen(), reveal), Map.of(
                "date", messages.formats().date(entry.last()),
                "ip", entry.ip(),
                "count", Integer.toString(entry.count()),
                "what", messages.text(what(entry.kind())))));
        }
        if (entries.stream().anyMatch(entry -> !entry.seen())) {
            lines.add(Config.TEXTS.COMMANDS.SECURITY.ACTIONS.text());
        }
        lines.add((reveal ? Config.TEXTS.COMMANDS.SECURITY.CONCEAL : Config.TEXTS.COMMANDS.SECURITY.REVEAL).text());
        return lines;
    }

    @Override
    public void close() {
        subscriptions.forEach(EventSubscription::close);
    }

    private static MainFile.PasswordAlerts alerts() {
        return Config.MAIN.LOGIN.PASSWORD_ALERTS;
    }

    private static Message line(boolean seen, boolean reveal) {
        if (seen) {
            return reveal ? Config.TEXTS.COMMANDS.SECURITY.LINE_SEEN : Config.TEXTS.COMMANDS.SECURITY.LINE_SEEN_HIDDEN;
        }
        return reveal ? Config.TEXTS.COMMANDS.SECURITY.LINE : Config.TEXTS.COMMANDS.SECURITY.LINE_HIDDEN;
    }

    private static Message what(Kind kind) {
        return switch (kind) {
            case PASSWORD -> Config.TEXTS.COMMANDS.SECURITY.PASSWORD;
            case CODE -> Config.TEXTS.COMMANDS.SECURITY.CODE;
            case DENIED -> Config.TEXTS.COMMANDS.SECURITY.DENIED;
        };
    }
}
