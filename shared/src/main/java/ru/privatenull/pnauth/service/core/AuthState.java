package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.services.ServiceManager;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.display.handle.DisplayHandle;
import ru.privatenull.pnauth.display.NoopPlayerDisplay;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.extension.AuthExtensionRegistry;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.security.IpBanStore;
import ru.privatenull.pnauth.security.authority.AddonDataAuthority;
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.security.authority.CredentialAuthority;
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.AuthRepository;

import ru.privatenull.pnauth.service.SecurityIncidents;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.function.Function;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.security.RejoinDelays;
import ru.privatenull.pnauth.security.SharedLimits;
import ru.privatenull.pnauth.storage.AddonStore;

/**
 * Общее состояние сервиса авторизации: сессии, счётчики попыток, подключённые внешние источники.
 *
 * Здесь нет бизнес-логики операций: её держат классы из соседних пакетов
 * ({@code session}, {@code account}, {@code secondfactor}, {@code admission}, {@code preference}), которые получают это состояние.
 */
public class AuthState implements AutoCloseable {
    private static final int LOCK_STRIPES = 256;

    public final AuthRepository repository;
    public final AccountProtection protection;
    public final SecurityFile settings;
    public final TotpService totp;
    public final PnAuthYamlConfig files;
    public final Clock clock;
    public final EventScope events;
    public final AuthExtensionRegistry extensions;
    public final AuthWorkers workers;
    public final AtomicBoolean closed = new AtomicBoolean();

    public final AtomicLong generations = new AtomicLong();
    public final ConcurrentMap<UUID, Long> joining = new ConcurrentHashMap<>();
    public final ConcurrentMap<UUID, Session> sessions = new ConcurrentHashMap<>();
    public final AuthAttempts failedAttempts;
    public final AuthAttempts failedTotpAttempts;
    public final ConcurrentMap<UUID, PendingTotpSetup> pendingTotpSetups = new ConcurrentHashMap<>();
    public final ConcurrentMap<Object, AutoCloseable> activeChallenges = new ConcurrentHashMap<>();
    public final IpBanStore bans;
    public final SharedLimits limits;
    public final RejoinDelays rejoin;
    public final SecurityIncidents incidents = new SecurityIncidents();

    public volatile PlayerDisplay display = new NoopPlayerDisplay();
    public volatile AuthEnvironment platform = null;
    /** Признаки клиента игрока; {@code null} от функции — клиент ещё не прислал настройки. */
    public volatile Function<UUID, Map<String, String>> clientInfo = null;
    /** Проверяет ли кто-то лицензию на самом деле: на Paper без online-mode — никто. */
    public volatile boolean premiumVerifiable = true;
    public volatile CredentialAuthority credentialAuthority = null;
    public volatile SecondFactorAuthority secondFactorAuthority = null;
    public volatile CentralAccountAuthority centralAccountAuthority = null;
    public volatile AddonDataAuthority addonDataAuthority = null;
    /** Записи, общие для всех прокси; ставит {@code AuthService}. */
    public volatile AddonStore sharedStore = null;
    public volatile ClusterEventPublisher clusterPublisher = null;
    public volatile AuthMessages messages = AuthMessages.load("en", MessageFormat.MINI_MESSAGE);

    @FunctionalInterface
    public interface ClusterEventPublisher {
        void publish(String channel, String targetNode, UUID playerId, Map<String, String> payload);
    }

    private final Object[] sessionLocks = new Object[LOCK_STRIPES];
    private final List<AutoCloseable> closeables = new ArrayList<>();

    public AuthState(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            Clock clock,
            EventScope events,
            AuthExtensionRegistry extensions
    ) {
        this(repository, settings, totp, files, clock, events, extensions, null);
    }

    public AuthState(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            Clock clock,
            EventScope events,
            AuthExtensionRegistry extensions,
            Executor background
    ) {
        this.repository = repository;
        this.settings = settings;
        this.totp = totp;
        this.files = files;
        this.clock = clock;
        this.events = Objects.requireNonNull(events, "events");
        this.extensions = Objects.requireNonNull(extensions, "extensions");
        this.workers = new AuthWorkers(background);
        this.limits = new SharedLimits(repository, clock);
        this.failedAttempts = new AuthAttempts(settings.ATTEMPTS.MAX, settings.ATTEMPTS.LOCKOUT, clock)
            .share(limits, "login");
        this.failedTotpAttempts = new AuthAttempts(files.methods.TOTP.MAX_ATTEMPTS, files.methods.TOTP.LOCKOUT, clock)
            .share(limits, "totp");
        this.bans = new IpBanStore(clock).share(limits);
        this.protection = new AccountProtection(repository, clock);
        this.rejoin = new RejoinDelays(clock).share(limits);
        for (int i = 0; i < LOCK_STRIPES; i++) {
            sessionLocks[i] = new Object();
        }
    }

    /** Счётчики для диагностики библиотеки; данных аккаунтов и паролей здесь нет. */
    public Map<String, Object> diagnostics() {
        Map<String, Integer> sessionsByStatus = new LinkedHashMap<>();
        for (Session session : sessions.values()) {
            sessionsByStatus.merge(session.status().name(), 1, Integer::sum);
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("closed", closed.get());
        snapshot.put("sessions", sessions.size());
        snapshot.put("joining", joining.size());
        snapshot.put("sessionsByStatus", sessionsByStatus);
        snapshot.put("pendingVerifications", activeChallenges.size());
        snapshot.put("pendingTotpSetups", pendingTotpSetups.size());
        snapshot.put("securityIncidents", incidents.snapshot());
        return snapshot;
    }

    public AddonStore shared() {
        AddonStore store = sharedStore;
        return store != null ? store : repository;
    }

    public void setDisplay(PlayerDisplay value) {
        this.display = Objects.requireNonNull(value, "display");
    }

    public ServiceManager services() {
        AuthEnvironment env = platform;
        if (env == null) {
            throw new IllegalArgumentException("pnAuth module is not installed");
        }
        return env.getModule().getServices();
    }

    /** Выполняет {@code action} под замком сессии игрока; замки разделены на полосы по UUID. */
    public <T> T withSession(UUID uniqueId, Supplier<T> action) {
        synchronized (sessionLocks[uniqueId.hashCode() & (LOCK_STRIPES - 1)]) {
            return action.get();
        }
    }

    /** Выполняет {@code action} под замком сессии игрока; замки разделены на полосы по UUID. */
    public void withSession(UUID uniqueId, Runnable action) {
        synchronized (sessionLocks[uniqueId.hashCode() & (LOCK_STRIPES - 1)]) {
            action.run();
        }
    }

    /** Заменяет сессию, только если она не изменилась с момента чтения. Иначе операция отменяется. */
    public void replaceSession(UUID uniqueId, Session expected, Session replacement) {
        withSession(uniqueId, () -> {
            if (closed.get() || !sessions.replace(uniqueId, expected, replacement)) {
                throw new CancellationException("Authentication session has changed");
            }
        });
    }

    public <T> CompletableFuture<T> async(Supplier<T> supplier) {
        return workers.submit(supplier);
    }

    /** Убирает всё, что связано с игроком, кроме самой записи в базе. */
    public void forget(UUID uniqueId) {
        joining.remove(uniqueId);
        sessions.remove(uniqueId);
        failedAttempts.remove(uniqueId);
        failedTotpAttempts.remove(uniqueId);
        pendingTotpSetups.remove(uniqueId);
        closeChallenge(uniqueId);
    }

    /** Сбрасывает только локальное состояние после события другого узла, не создавая обратное событие кластера. */
    public void invalidateClusterSession(UUID uniqueId) {
        withSession(uniqueId, () -> forget(uniqueId));
    }

    /** Отзывает авторизацию, но оставляет игрока подключённым, чтобы он мог войти заново. */
    public void revokeClusterSession(UUID uniqueId) {
        withSession(uniqueId, () -> {
            joining.remove(uniqueId);
            sessions.computeIfPresent(uniqueId, (ignored, session) -> new Session(
                    generations.incrementAndGet(),
                    session.record(),
                    session.record() == null ? AuthStatus.UNREGISTERED : AuthStatus.UNAUTHENTICATED,
                    session.ip()
            ));
            failedAttempts.remove(uniqueId);
            failedTotpAttempts.remove(uniqueId);
            pendingTotpSetups.remove(uniqueId);
            closeChallenge(uniqueId);
        });
    }

    public void closeChallenge(UUID uniqueId) {
        AutoCloseable challenge = activeChallenges.remove(uniqueId);
        if (challenge != null) {
            try {
                challenge.close();
            } catch (Exception ignored) {
            }
        }
    }

    /** Ресурс закроется вместе с состоянием, раньше рабочих потоков и хранилища. */
    public void closeWith(AutoCloseable closeable) {
        synchronized (closeables) {
            closeables.add(closeable);
        }
    }

    public void maintenance() {
        failedAttempts.prune();
        failedTotpAttempts.prune();
        bans.prune();
        rejoin.prune();
        pendingTotpSetups.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= clock.millis());
        repository.pruneExpiredAddonData(clock.millis());
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        FailureCollector failures = new FailureCollector();
        List<AutoCloseable> snapshot;
        synchronized (closeables) {
            snapshot = List.copyOf(closeables);
        }
        for (AutoCloseable closeable : snapshot) {
            failures.run(closeable::close);
        }
        failures.run(() -> {
            AuthEnvironment env = platform;
            if (env != null) {
                for (OnlinePlayer player : env.getAudiences().players()) {
                    failures.run(() -> env.getDialogs().closeAll(player.getUniqueId()));
                }
            }
        });
        sessions.clear();
        joining.clear();
        failedAttempts.clear();
        failedTotpAttempts.clear();
        pendingTotpSetups.clear();
        for (AutoCloseable challenge : activeChallenges.values()) {
            failures.run(challenge::close);
        }
        activeChallenges.clear();
        bans.clear();
        rejoin.clear();
        failures.run(() -> workers.close(repository::close));
        failures.rethrow();
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Throwable;
    }

    /** Собирает ошибки закрытия: первая выбрасывается, остальные прикрепляются к ней. */
    private static final class FailureCollector {
        private Throwable first = null;

        void run(ThrowingRunnable action) {
            try {
                action.run();
            } catch (Throwable failure) {
                Throwable current = first;
                if (current == null) {
                    first = failure;
                } else if (current != failure) {
                    current.addSuppressed(failure);
                }
            }
        }

        void rethrow() {
            if (first != null) {
                sneakyThrow(first);
            }
        }

        @SuppressWarnings("unchecked")
        private static <T extends Throwable> void sneakyThrow(Throwable throwable) throws T {
            throw (T) throwable;
        }
    }
}
