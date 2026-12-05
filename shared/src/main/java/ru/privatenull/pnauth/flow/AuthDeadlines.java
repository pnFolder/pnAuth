package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.files.MainFile;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.display.Screen;
import ru.privatenull.pnauth.display.ScreenAnimation;
import ru.privatenull.pnauth.display.handle.TitleHandle;
import net.kyori.adventure.text.Component;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.display.model.ActionBarOptions;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import ru.privatenull.pnauth.display.model.TitleOptions;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.event.VerificationResolvedEvent;
import ru.privatenull.pnauth.event.VerificationStartedEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.message.StepsStyle;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.GhastCard;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import ru.privatenull.pnauth.display.model.BossBarOverlay;

public class AuthDeadlines implements AutoCloseable {
    public static final String AUTH_BOSS_BAR_ID = "auth-timer";

    private final AuthApi auth;
    private final AuthMessages messages;
    private final PnAuthYamlConfig settings;
    private final AuthEnvironment environment;
    private final Consumer<UUID> fallbackTimeout;
    private final EventSubscription authSubscription;
    private final List<EventSubscription> verificationSubscriptions = new ArrayList<>();
    private final Object lock = new Object();
    private final HashMap<UUID, Deadline> tasks = new HashMap<>();
    private boolean closed = false;

    public AuthDeadlines(AuthApi auth, AuthMessages messages, PnAuthYamlConfig settings) {
        this(auth, messages, settings, null);
    }

    public AuthDeadlines(
        AuthApi auth,
        AuthMessages messages,
        PnAuthYamlConfig settings,
        Consumer<UUID> fallbackTimeout
    ) {
        this.auth = auth;
        this.messages = messages;
        this.settings = settings;
        this.fallbackTimeout = fallbackTimeout;
        AuthEnvironment env = auth.platform();
        if (env == null) {
            throw new IllegalArgumentException("Required value was null.");
        }
        this.environment = env;
        messages.steps().onChange(this::refreshSteps);
        EventScope events = auth.events();
        this.authSubscription = events != null
            ? events.subscribe(UserAuthenticatedEvent.class, event -> cancel(event.uniqueId()))
            : null;
        if (events != null) {
            verificationSubscriptions.add(events.subscribe(VerificationStartedEvent.class, this::waitForApproval));
            verificationSubscriptions.add(events.subscribe(VerificationResolvedEvent.class, this::approvalEnded));
            verificationSubscriptions.add(events.subscribe(AuthenticationAttemptEvent.class, this::attempted));
            verificationSubscriptions.add(events.subscribe(UserQuitEvent.class, event -> services.remove(event.uniqueId())));
        }
    }

    /** «Telegram», «VK»: имя мессенджера для сообщений, даже если сам способ живёт на другом узле. */
    public static String serviceName(AuthApi auth, String providerId) {
        var service = auth.verification();
        var provider = service == null ? null : service.provider(providerId).orElse(null);
        if (provider != null && !provider.displayName().equals(provider.id())) {
            return provider.displayName();
        }
        if ("vk".equalsIgnoreCase(providerId)) {
            return "VK";
        }
        return providerId.isEmpty() ? providerId
            : Character.toUpperCase(providerId.charAt(0)) + providerId.substring(1);
    }

    private volatile BiConsumer<UUID, Component> fallbackKick;
    /** Какой мессенджер подтверждает вход игрока: для текста кика. */
    private final Map<UUID, String> services = new ConcurrentHashMap<>();

    /** Как выгнать игрока без прокси (Paper). */
    public AuthDeadlines fallbackKick(BiConsumer<UUID, Component> value) {
        this.fallbackKick = value;
        return this;
    }

    /** Пароль или код ввели неверно слишком много раз: дальше ждать нечего. */
    private void attempted(AuthenticationAttemptEvent event) {
        UUID id = event.uniqueId();
        if (event.result() != AuthResult.LOCKED_OUT && event.result() != AuthResult.TOO_MANY_ATTEMPTS
                || !Config.MAIN.LOGIN.KICK.ON_LOCKOUT || auth.isAuthenticated(id)) {
            return;
        }
        Duration lockout = event.operation() == AuthOperation.TOTP_VERIFY
            ? Config.METHODS.TOTP.LOCKOUT : Config.SECURITY.ATTEMPTS.LOCKOUT;
        kick(id, Config.TEXTS.LOGIN.KICK.LOCKED.text(Map.of(
            "duration", messages.formats().duration(lockout),
            "seconds", Long.toString(lockout.toSeconds()))));
    }

    /** Выгоняет до входа: таймер и полосы больше не нужны. */
    private void kick(UUID id, String text) {
        synchronized (lock) {
            if (tasks.containsKey(id)) {
                cancel(id);
            }
        }
        services.remove(id);
        Component reason = MessageComponents.deserialize(text, messages.format());
        NetworkProxy proxy = environment.getProxy();
        NetworkPlayer player = proxy != null ? proxy.player(id) : null;
        if (player != null) {
            player.disconnect(reason);
        } else if (fallbackKick != null) {
            fallbackKick.accept(id, reason);
        }
    }

    /** Пароль принят, ждём кнопку в мессенджере: таймер входа и подсказки заменяются экраном ожидания. */
    private void waitForApproval(VerificationStartedEvent event) {
        StepsStyle.Waiting style = messages.formats().steps().waiting();
        UUID id = event.uniqueId();
        if (event.operation() != AuthOperation.LOGIN && event.operation() != AuthOperation.TOTP_VERIFY) {
            return;
        }
        services.put(id, serviceName(auth, event.binding().providerId()));
        if (!style.enabled()) {
            return;
        }
        synchronized (lock) {
            Deadline login = tasks.get(id);
            if (closed || login == null || auth.isAuthenticated(id)) {
                return;
            }
            String service = serviceName(auth, event.binding().providerId());
            long total = Math.max(1L, Duration.between(Instant.now(), event.expiresAt()).toSeconds());
            long until = System.nanoTime() + Duration.ofSeconds(total).toNanos();
            cancel(id);
            ScreenAnimation.stop(id);
            Deadline waiting = new Deadline();
            waiting.protocol = login.protocol;
            waiting.service = service;
            tasks.put(id, waiting);
            String clock = formatClock(total);
            if (style.bossBar()) {
                environment.getDisplay().bossBar(id, AUTH_BOSS_BAR_ID, new BossBarOptions(
                    waitingText(service, total), 1F,
                    named(BossBarColor.class, style.color(), BossBarColor.PURPLE),
                    named(BossBarOverlay.class, style.overlay(),
                        BossBarOverlay.PROGRESS),
                    false, false, false, Duration.ZERO));
            }
            waitingTitle(id, style, service);
            sayWaiting(id, waiting, style, clock);
            waiting.own(environment.getTasks().schedule(TaskSpec.builder()
                .delay(Duration.ofSeconds(1))
                .interval(Duration.ofSeconds(1))
                .action(context -> tickWaiting(id, waiting, style, total, until))
                .build()));
        }
    }

    private void tickWaiting(UUID id, Deadline waiting, StepsStyle.Waiting style, long total, long until) {
        synchronized (lock) {
            if (tasks.get(id) != waiting) {
                return;
            }
            if (!isPlayerOnline(id) || auth.isAuthenticated(id)) {
                cancel(id);
                return;
            }
            long left = Math.max(0L, Math.round((until - System.nanoTime()) / 1_000_000_000.0));
            waitingTitle(id, style, waiting.service);
            // Раз в секунду, поэтому с небольшим запасом: «1s» не должна превращаться в две.
            if (left > 0L && !style.repeatEvery().isZero()
                    && System.nanoTime() - waiting.saidAt >= style.repeatEvery().toNanos() - 300_000_000L) {
                sayWaiting(id, waiting, style, formatClock(left));
            }
            environment.getDisplay().findBossBar(id, AUTH_BOSS_BAR_ID).ifPresent(handle -> {
                handle.text(waitingText(waiting.service, left));
                handle.progress(Math.min(1F, left / (float) total));
            });
        }
    }

    /** Карточка ожидания в чате; без этапов — короткая строка. */
    private void sayWaiting(UUID id, Deadline waiting, StepsStyle.Waiting style, String clock) {
        if (!style.chat()) {
            return;
        }
        waiting.saidAt = System.nanoTime();
        String card = messages.steps().waiting(playerName(id), id, waiting.service, clock);
        say(id, card != null ? card
            : Config.TEXTS.MESSENGERS.VERIFICATION.STILL_WAITING.text(Map.of("service", waiting.service)));
    }

    private String waitingText(String service, long left) {
        return Config.TEXTS.MESSENGERS.VERIFICATION.BAR.text(Map.of("service", service, "time", formatClock(left)));
    }

    private void waitingTitle(UUID id, StepsStyle.Waiting style, String service) {
        if (!style.title()) {
            return;
        }
        Screen screen = messages.screen(Config.TEXTS.MESSENGERS.SCREEN.VERIFICATION.TITLE, Map.of("provider", service, "service", service));
        if (!screen.empty()) {
            environment.getDisplay().title(id, "auth-steps", new TitleOptions(
                screen.titleAt(Duration.ZERO), screen.subtitleAt(Duration.ZERO),
                Duration.ZERO, Duration.ofSeconds(2), Duration.ZERO, null, null));
        }
    }

    /** Отклонили или не ответили: выгоняем или возвращаем таймер входа и объясняем, что случилось. */
    private void approvalEnded(VerificationResolvedEvent event) {
        UUID id = event.context().uniqueId();
        if (id == null) {
            return;
        }
        String service = services.remove(id);
        AuthOperation operation = event.context().operation();
        if (event.approved() || operation != AuthOperation.LOGIN && operation != AuthOperation.TOTP_VERIFY) {
            return;
        }
        String reason = event.reason() != null ? event.reason() : "";
        boolean denied = reason.startsWith("Denied in ");
        boolean expired = reason.contains("timed out");
        if (denied && service == null) {
            service = reason.substring("Denied in ".length());
        }
        if ((denied && Config.MAIN.LOGIN.KICK.ON_DENIED || expired && Config.MAIN.LOGIN.KICK.ON_EXPIRED)
                && isPlayerOnline(id) && !auth.isAuthenticated(id)) {
            kick(id, (denied ? Config.TEXTS.LOGIN.KICK.DENIED : Config.TEXTS.LOGIN.KICK.EXPIRED).text(Map.of("service", service != null ? service : "—")));
            return;
        }
        synchronized (lock) {
            Deadline waiting = tasks.get(id);
            if (closed || waiting == null || waiting.service == null) {
                return;
            }
            if (!isPlayerOnline(id) || auth.isAuthenticated(id)) {
                cancel(id);
                return;
            }
            start(id, waiting.protocol);
            String card = messages.steps().chat(auth.status(id), playerName(id), id);
            if (card != null) {
                say(id, card);
            }
            say(id, (expired ? Config.TEXTS.MESSENGERS.VERIFICATION.EXPIRED : Config.TEXTS.MESSENGERS.VERIFICATION.REJECTED).text(Map.of("service", waiting.service)));
        }
    }

    private void say(UUID id, String text) {
        NetworkProxy proxy = environment.getProxy();
        sendChat(id, proxy != null ? proxy.player(id) : null, MessageComponents.deserialize(text, messages.format()));
    }

    /** Время на вход этого игрока: новичку на регистрацию может даваться своё. */
    private Duration timeout(UUID id) {
        return settings.main.LOGIN.timeout(auth.status(id) == AuthStatus.UNREGISTERED);
    }

    public void start(UUID id, int protocol) {
        synchronized (lock) {
            if (closed) {
                throw new IllegalStateException("Auth deadlines are closed");
            }
            cancel(id);
            Deadline deadline = new Deadline();
            deadline.protocol = protocol;
            tasks.put(id, deadline);
            messages.steps().deadline(id, timeout(id));
            try {
                startBossBar(id, deadline);
                if (!settings.main.LOGIN.REMIND_EVERY.isZero() && tasks.get(id) == deadline) {
                    deadline.own(
                        environment.getTasks().schedule(
                            TaskSpec.builder()
                                .delay(settings.main.LOGIN.REMIND_EVERY)
                                .interval(settings.main.LOGIN.REMIND_EVERY)
                                .action(context -> remind(id, protocol, deadline))
                                .build()
                        )
                    );
                }
                if (tasks.get(id) == deadline) {
                    deadline.own(
                        environment.getTasks().schedule(
                            TaskSpec.builder()
                                .delay(timeout(id))
                                .action(context -> timeout(id, deadline))
                                .build()
                        )
                    );
                }
            } catch (RuntimeException | Error failure) {
                if (tasks.get(id) == deadline) {
                    cancel(id);
                }
                throw failure;
            }
        }
    }

    private void startBossBar(UUID id, Deadline deadline) {
        MainFile.BossBar bossBar = messages.steps().enabled() ? stepBar() : settings.main.INTERFACE.BOSSBAR;
        long totalSeconds = timeout(id).toSeconds();
        if (!(bossBar.ENABLED || messages.steps().enabled()) || totalSeconds <= 0L) {
            return;
        }
        long deadlineNanos = System.nanoTime() + timeout(id).toNanos();
        BossBarColor initialColor = bossBarColorFor(bossBar, totalSeconds, totalSeconds);
        BossBarColor[] activeColor = { initialColor };
        if (bossBar.ENABLED) {
            environment.getDisplay().bossBar(
                id,
                AUTH_BOSS_BAR_ID,
                new BossBarOptions(
                    bossBarText(id, totalSeconds, totalSeconds),
                    barProgress(totalSeconds, totalSeconds),
                    initialColor,
                    bossBar.overlay(),
                    false,
                    false,
                    false,
                    Duration.ZERO
                )
            );
        }
        if (tasks.get(id) == deadline) {
            deadline.own(
                environment.getTasks().schedule(
                    TaskSpec.builder()
                        .delay(Duration.ofSeconds(1))
                        .interval(Duration.ofSeconds(1))
                        .action(context -> updateBossBar(id, deadline, totalSeconds, deadlineNanos, bossBar, activeColor))
                        .build()
                )
            );
        }
    }

    private void updateBossBar(
        UUID id,
        Deadline deadline,
        long totalSeconds,
        long deadlineNanos,
        MainFile.BossBar bossBar,
        BossBarColor[] activeColor
    ) {
        synchronized (lock) {
            if (tasks.get(id) != deadline) {
                return;
            }
            if (!isPlayerOnline(id) || auth.isAuthenticated(id)) {
                cancel(id);
                return;
            }
            long remainingSeconds = Math.max(
                0L,
                Math.min(totalSeconds, Math.round((deadlineNanos - System.nanoTime()) / 1_000_000_000.0))
            );
            String text = bossBarText(id, remainingSeconds, totalSeconds);
            float progress = barProgress(remainingSeconds, totalSeconds);
            BossBarColor nextColor = messages.steps().failing(id)
                ? errorColor()
                : bossBarColorFor(bossBar, remainingSeconds, totalSeconds);
            stepTitle(id);
            resendSteps(id);
            environment.getDisplay().findBossBar(id, AUTH_BOSS_BAR_ID).ifPresent(handle -> {
                handle.text(text);
                handle.progress(progress);
                if (activeColor[0] != nextColor || messages.steps().enabled()) {
                    activeColor[0] = nextColor;
                    handle.color(nextColor);
                }
            });
        }
    }

    private BossBarColor errorColor() {
        return named(BossBarColor.class, messages.steps().barStyle().errorColor(), BossBarColor.RED);
    }

    /** Ошибка появилась или прошла: не ждём следующей секунды. */
    private void refreshSteps(UUID id) {
        synchronized (lock) {
            Deadline current = tasks.get(id);
            if (current == null || current.service != null || !isPlayerOnline(id)) {
                return;
            }
            stepTitle(id);
            long left = messages.steps().remaining(id);
            environment.getDisplay().findBossBar(id, AUTH_BOSS_BAR_ID).ifPresent(handle -> {
                handle.text(bossBarText(id, left, timeout(id).toSeconds()));
                handle.color(messages.steps().failing(id)
                    ? errorColor()
                    : bossBarColorFor(stepBar(), left, timeout(id).toSeconds()));
            });
        }
    }

    private MainFile.BossBar stepBar() {
        StepsStyle.Bar bar = messages.steps().barStyle();
        MainFile.BossBar shown = new MainFile.BossBar();
        shown.ENABLED = bar.enabled();
        shown.COLOR = named(BossBarColor.class, bar.color(), BossBarColor.BLUE).name();
        shown.OVERLAY = named(BossBarOverlay.class, bar.overlay(), BossBarOverlay.PROGRESS).name();
        shown.DYNAMIC_COLOR = bar.dynamicColor();
        return shown;
    }

    private static <E extends Enum<E>> E named(Class<E> type, String name, E fallback) {
        try {
            return name == null ? fallback : Enum.valueOf(type, name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return fallback;
        }
    }

    /** С этапами полоса растёт по мере того, как идёт время; без них, как раньше, убывает. */
    private float barProgress(long remainingSeconds, long totalSeconds) {
        float left = Math.max(0F, Math.min(1F, remainingSeconds / (float) totalSeconds));
        return messages.steps().enabled() && messages.steps().barStyle().fill() ? 1F - left : left;
    }

    private static BossBarColor bossBarColorFor(MainFile.BossBar bossBar, long remainingSeconds, long totalSeconds) {
        if (!bossBar.DYNAMIC_COLOR) {
            return bossBar.color();
        }
        long redAt = totalSeconds > 15L ? 5L : Math.max(1L, totalSeconds / 4L);
        long yellowAt = totalSeconds > 15L ? 15L : Math.max(2L, totalSeconds / 2L);
        if (remainingSeconds <= redAt) {
            return BossBarColor.RED;
        }
        if (remainingSeconds <= yellowAt) {
            return BossBarColor.YELLOW;
        }
        return bossBar.color();
    }

    /** Крупное действие текущего этапа: обновляется каждую секунду, поэтому не гаснет. */
    private void stepTitle(UUID id) {
        OnlinePlayer player = audiencePlayer(id);
        String name = player != null ? AudienceExtensions.name(player) : "";
        String[] text = messages.steps().title(auth.status(id), name, id);
        if (text != null) {
            environment.getDisplay().title(id, "auth-steps", new TitleOptions(
                text[0], text[1], Duration.ZERO, Duration.ofSeconds(2), Duration.ZERO, null, null));
        }
    }

    private String playerName(UUID id) {
        OnlinePlayer player = audiencePlayer(id);
        return player != null ? AudienceExtensions.name(player) : "";
    }

    private void resendSteps(UUID id) {
        if (!messages.steps().resendDue(id)) {
            return;
        }
        String card = messages.steps().chat(auth.status(id), playerName(id), id);
        if (card != null) {
            NetworkProxy proxy = environment.getProxy();
            sendChat(id, proxy != null ? proxy.player(id) : null, MessageComponents.deserialize(card, messages.format()));
        }
    }

    private String bossBarText(UUID id, long remainingSeconds, long totalSeconds) {
        if (messages.steps().enabled()) {
            return messages.steps().bar(auth.status(id), playerName(id), id, formatClock(remainingSeconds));
        }
        Message action = auth.status(id) == AuthStatus.UNREGISTERED
            ? Config.TEXTS.LOGIN.DISPLAY.BOSSBAR_REGISTER
            : Config.TEXTS.LOGIN.DISPLAY.BOSSBAR_LOGIN;
        return Config.TEXTS.LOGIN.DISPLAY.BOSSBAR.text(Map.of(
                "action", messages.text(action),
                "seconds", Long.toString(remainingSeconds),
                "total", Long.toString(totalSeconds),
                "time", formatClock(remainingSeconds)
            ));
    }

    private static String formatClock(long totalSeconds) {
        long clamped = Math.max(0L, totalSeconds);
        long minutes = clamped / 60L;
        long seconds = clamped % 60L;
        return String.format("%02d:%02d", minutes, seconds);
    }

    private void remind(UUID id, int protocol, Deadline deadline) {
        synchronized (lock) {
            if (tasks.get(id) != deadline) {
                return;
            }
            if (!isPlayerOnline(id) || auth.isAuthenticated(id)) {
                cancel(id);
                return;
            }
            NetworkProxy proxy = environment.getProxy();
            NetworkPlayer proxyPlayer = proxy != null ? proxy.player(id) : null;
            boolean supported = proxyPlayer != null && environment.getDialogs().supported(proxyPlayer);
            if (auth.shouldUseDialog(id, protocol, supported) || !auth.shouldUseCommandFallback(id, protocol, supported)) {
                return;
            }
            Message reminder = auth.status(id) == AuthStatus.UNREGISTERED ? Config.TEXTS.LOGIN.REMINDER.REGISTER : Config.TEXTS.LOGIN.REMINDER.LOGIN;
            boolean urgent = deadline.urgentNow(timeout(id), settings.main.LOGIN.REMIND_EVERY);
            messages.play(id, urgent ? Config.TEXTS.LOGIN.REMINDER.URGENT : reminder, Map.of());
            // С этапами время и действие уже на экране: чат не повторяем.
            // По этапам спешку показывает сам столбик (оранжевые время и глаза), отдельная карточка не нужна.
            String column = urgent && messages.steps().onScreen(id)
                ? messages.steps().chat(auth.status(id), playerName(id), id)
                : null;
            String text = column != null ? column : urgent
                ? Config.TEXTS.LOGIN.REMINDER.URGENT.card(id, GhastCard.Mood.URGENT, Map.of())
                : (messages.steps().enabled() || messages.views().showsCard(id) ? null : messages.text(reminder));
            if (text != null) {
                sendChat(id, proxyPlayer, MessageComponents.deserialize(text, messages.format()));
            }
            if (settings.main.INTERFACE.ACTIONBAR) {
                environment.getDisplay().actionBar(id, "auth-reminder", ActionBarOptions.once(Config.TEXTS.LOGIN.DISPLAY.ACTIONBAR.text()));
            }
            if (settings.main.INTERFACE.TITLE && !messages.steps().onScreen(id)) {
                waitingScreen(id);
            }
        }
    }

    private void waitingScreen(UUID id) {
        Screen screen = messages.screen(Config.TEXTS.LOGIN.SCREEN.WAITING.TITLE, Map.of());
        ScreenAnimation.stop(id);
        if (screen.empty()) {
            return;
        }
        TitleHandle title = environment.getDisplay().title(id, "auth-reminder", new TitleOptions(
            screen.titleAt(Duration.ZERO), screen.subtitleAt(Duration.ZERO),
            Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(250), null, null));
        ScreenAnimation.play(id, screen, Duration.ofMillis(1250), (top, bottom, left) -> {
            title.title(top);
            title.subtitle(bottom);
        });
    }

    private void sendChat(UUID id, NetworkPlayer proxyPlayer, Component message) {
        if (proxyPlayer != null) {
            proxyPlayer.sendMessage(message);
            return;
        }
        OnlinePlayer audiencePlayer = audiencePlayer(id);
        if (audiencePlayer != null) {
            audiencePlayer.sendMessage(message);
        }
    }

    private void timeout(UUID id, Deadline deadline) {
        synchronized (lock) {
            if (tasks.get(id) != deadline) {
                return;
            }
            try {
                if (!auth.isAuthenticated(id)) {
                    NetworkProxy proxy = environment.getProxy();
                    NetworkPlayer player = proxy != null ? proxy.player(id) : null;
                    if (player != null) {
                        player.disconnect(MessageComponents.deserialize(Config.TEXTS.LOGIN.KICK.TIMEOUT.text(), messages.format()));
                    } else if (fallbackTimeout != null) {
                        fallbackTimeout.accept(id);
                    }
                }
            } finally {
                if (tasks.get(id) == deadline) {
                    cancel(id);
                }
            }
        }
    }

    private boolean isPlayerOnline(UUID id) {
        NetworkProxy proxy = environment.getProxy();
        if (proxy != null) {
            return proxy.player(id) != null;
        }
        return audiencePlayer(id) != null;
    }

    private OnlinePlayer audiencePlayer(UUID id) {
        Audiences audiences = environment.getAudiences();
        return audiences != null ? audiences.player(id) : null;
    }

    public void cancel(UUID id) {
        synchronized (lock) {
            Deadline removed = tasks.remove(id);
            if (removed != null) {
                removed.close();
            }
            if (settings.main.INTERFACE.BOSSBAR.ENABLED || messages.steps().enabled()) {
                environment.getDisplay().removeBossBar(id, AUTH_BOSS_BAR_ID);
            }
        }
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            for (UUID id : List.copyOf(tasks.keySet())) {
                cancel(id);
            }
        }
        if (authSubscription != null) {
            authSubscription.close();
        }
        verificationSubscriptions.forEach(EventSubscription::close);
    }

    // A task can finish before schedule() returns its handle.
    private static final class Deadline {
        private final ArrayList<TaskHandle> handles = new ArrayList<>();
        private boolean closed = false;
        private final long startedNanos = System.nanoTime();
        private boolean warned = false;
        private int protocol;
        /** Не {@code null}, пока это не таймер входа, а ожидание мессенджера. */
        private String service;
        long saidAt;

        /** Один раз за вход, когда до отключения остаётся меньше интервала напоминаний или 15 секунд. */
        private boolean urgentNow(Duration timeout, Duration interval) {
            Duration window = interval.compareTo(Duration.ofSeconds(15)) > 0 ? interval : Duration.ofSeconds(15);
            Duration remaining = timeout.minusNanos(System.nanoTime() - startedNanos);
            if (warned || timeout.compareTo(window.multipliedBy(2)) < 0 || remaining.compareTo(window) > 0) {
                return false;
            }
            warned = true;
            return true;
        }

        private void own(TaskHandle handle) {
            if (closed) {
                handle.cancel();
            } else {
                handles.add(handle);
            }
        }

        private void close() {
            closed = true;
            for (TaskHandle handle : handles) {
                handle.cancel();
            }
            handles.clear();
        }
    }
}
