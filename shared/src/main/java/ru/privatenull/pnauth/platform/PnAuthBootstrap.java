package ru.privatenull.pnauth.platform;

import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator;
import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;
import ru.privatenull.pnauth.cluster.transport.DatabaseClusterTransport;
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport;
import ru.privatenull.pnauth.cluster.transport.NoopClusterTransport;
import ru.privatenull.pnauth.cluster.transport.redis.RedisClusterTransport;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.dialog.PlayerDialogs;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.flow.LinkRequirements;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.LimboServerRegistry;
import ru.privatenull.pnauth.limbo.picolimbo.PicoLimboProvider;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;
import ru.privatenull.pnauth.verification.discord.DiscordBot;
import ru.privatenull.pnauth.verification.discord.DiscordConfig;
import ru.privatenull.pnauth.verification.telegram.TelegramBot;
import ru.privatenull.pnauth.verification.telegram.TelegramConfig;
import ru.privatenull.pnauth.verification.vk.VkBot;
import ru.privatenull.pnauth.verification.vk.VkConfig;

import ru.privatenull.pnauth.message.ViewPreferences;
import java.io.IOException;
import java.util.UUID;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import ru.privatenull.pnauth.config.AddonConfigs;
import ru.privatenull.pnauth.message.render.MessageComponents;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Fluent bootstrap builder and service registry container for initializing pnAuth
 * consistently using clean AuthEnvironment adapters across BungeeCord, Velocity, Paper, and Folia.
 */
public class PnAuthBootstrap implements AutoCloseable {
    public final Path dataFolder;
    public final PnLogger logger;
    public final AuthConfig config;
    public final ProxySettings proxySettings;
    public final LimboServer limbo;
    public final JdbcAuthRepository repository;
    public final AuthService authService;
    public final AuthMessages messages;
    public final AuthPlatformBridge authBridge;
    public final AuthMigrationService migration;
    public final AuthCommandService commandService;
    public final ProxyAuthFlow proxyFlow;
    public final AuthEnvironment platform;
    public final NetworkProxy proxy;

    private List<ChatBot> bots = List.of();
    private AutoCloseable backupTask;
    private HubApiClient hubClient;
    private AuthClusterCoordinator clusterCoordinator;
    private final AtomicBoolean closed = new AtomicBoolean();

    private PnAuthBootstrap(
        Path dataFolder,
        PnLogger logger,
        AuthConfig config,
        ProxySettings proxySettings,
        LimboServer limbo,
        JdbcAuthRepository repository,
        AuthService authService,
        AuthMessages messages,
        AuthPlatformBridge authBridge,
        AuthMigrationService migration,
        AuthCommandService commandService,
        ProxyAuthFlow proxyFlow,
        AuthEnvironment platform,
        NetworkProxy proxy
    ) {
        this.dataFolder = dataFolder;
        this.logger = logger;
        this.config = config;
        this.proxySettings = proxySettings;
        this.limbo = limbo;
        this.repository = repository;
        this.authService = authService;
        this.messages = messages;
        this.authBridge = authBridge;
        this.migration = migration;
        this.commandService = commandService;
        this.proxyFlow = proxyFlow;
        this.platform = platform;
        this.proxy = proxy;
    }

    @Override
    public void close() {
        closeInternal(true);
    }

    /** Stops reloadable services while keeping the native embedded limbo process alive. */
    public void closeForReload() {
        closeInternal(false);
    }

    private void closeInternal(boolean closeLimbo) {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        StartupResources closing = new StartupResources();
        closing.own(authService);
        closing.own(migration);
        if (closeLimbo && limbo != null) {
            closing.own(() -> {
                try {
                    if (proxy != null) {
                        NetworkServer server = proxy.server(config.limbo().serverName());
                        if (server != null) {
                            proxy.removeServer(server);
                        }
                    }
                } finally {
                    limbo.close();
                }
            });
        }
        closing.own(commandService);
        if (hubClient != null) {
            closing.own(hubClient);
        }
        for (ChatBot bot : bots) {
            closing.own(bot);
        }
        if (backupTask != null) {
            closing.own(backupTask);
        }
        if (clusterCoordinator != null) {
            closing.own(clusterCoordinator);
        }
        if (closeLimbo) {
            closing.own(ru.privatenull.pnauth.config.settings.HttpSettings::shutdownBridges);
        }
        IllegalStateException failure = new IllegalStateException("pnAuth shutdown failed");
        closing.rollback(failure);
        if (failure.getSuppressed().length > 0) {
            throw failure;
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Path folder;
        private AuthConfig configuration;
        private AuthEnvironment platformAdapter;
        private PlayerDisplay displayAdapter;
        private PlayerDialogs dialogAdapter;
        private AuthPlatformBridge bridgeAdapter;
        private BiFunction<ProxySettings, AuthMessages, AuthPlatformBridge> bridgeFactory;
        private NetworkProxy proxyAdapter;
        private LimboServer retainedLimbo;
        private final List<LimboServerProvider> limboProviders = new ArrayList<>(List.of(new PicoLimboProvider(),
            new ru.privatenull.pnauth.limbo.nanolimbo.NanoLimboProvider(),
            new ru.privatenull.pnauth.limbo.paper.PaperLimboProvider()));

        public Builder dataFolder(Path path) {
            this.folder = path;
            return this;
        }

        public Builder configuration(AuthConfig config) {
            this.configuration = config;
            return this;
        }

        public Builder platform(AuthEnvironment platform) {
            this.platformAdapter = platform;
            return this;
        }

        public Builder display(PlayerDisplay display) {
            this.displayAdapter = display;
            return this;
        }

        public Builder dialogs(PlayerDialogs dialogs) {
            this.dialogAdapter = dialogs;
            return this;
        }

        public Builder authBridge(AuthPlatformBridge bridge) {
            this.bridgeAdapter = bridge;
            this.bridgeFactory = null;
            return this;
        }

        public Builder authBridge(BiFunction<ProxySettings, AuthMessages, AuthPlatformBridge> bridgeFactory) {
            this.bridgeFactory = bridgeFactory;
            this.bridgeAdapter = null;
            return this;
        }

        public Builder proxy(NetworkProxy proxy) {
            this.proxyAdapter = proxy;
            return this;
        }

        /** Reuses the already running native limbo server during a configuration reload. */
        public Builder retainedLimbo(LimboServer server) {
            this.retainedLimbo = server;
            return this;
        }

        public Builder registerLimboProvider(LimboServerProvider provider) {
            this.limboProviders.add(provider);
            return this;
        }

        public PnAuthBootstrap build() {
            Path dataFolder = folder;
            if (dataFolder == null) {
                throw new IllegalStateException("dataFolder must be specified");
            }

            AuthConfig config = Objects.requireNonNull(configuration, "A validated module configuration must be supplied");
            AuthEnvironment environment = Objects.requireNonNull(platformAdapter, "pnAuth requires its registered module context");
            // Активируем network.yml сразу — до запуска PicoLimbo, HubApiClient и ботов.
            ru.privatenull.pnauth.config.settings.HttpSettings.activate(config.http());
            PnLogger logger = environment.module().getLogger().with("component", "bootstrap");
            if (config.http().hasConfiguredProxy()) {
                logger.with("component", "network").info("Активные прокси (network.yml): " + config.http().describeActiveSummary());
            } else if (config.http().proxy().isPresent()) {
                logger.with("component", "network").warning(
                    "В network.yml указан общий proxy, но в разделе services все сервисы отключены (false) — прокси не используется.");
            }
            StartupResources resources = new StartupResources();
            Supplier<ScheduledExecutorService> background = () -> new ModuleExecutor(environment.module().getTasks());
            try {
                ProxySettings proxySettings = config.proxy();

                LimboServerRegistry limboRegistry = new LimboServerRegistry();
                for (LimboServerProvider provider : limboProviders) {
                    limboRegistry.register(provider);
                }

                LimboServer limboServer = retainedLimbo;
                if (config.limbo().enabled()) {
                    try {
                        LimboServer created = limboServer;
                        if (created == null) {
                            created = limboRegistry.create(
                                config.limbo().provider(),
                                new LimboServerContext(dataFolder, config.limbo(), background.get())
                            );
                            limboServer = created;
                            resources.own(created);
                            created.start();
                        }

                        NetworkProxy network = proxyAdapter;
                        if (network != null) {
                            InetSocketAddress address = new InetSocketAddress(created.host(), created.port());
                            NetworkServer existing = network.server(config.limbo().serverName());
                            if (existing != null && retainedLimbo != null) {
                                if (!Objects.equals(existing.getAddress(), address)) {
                                    throw new IllegalStateException("Retained limbo route has a different address");
                                }
                            } else {
                                NetworkServer route = network.addServer(config.limbo().serverName(), address);
                                resources.own(() -> network.removeServer(route));
                            }
                        }

                        logger.info(
                            "Embedded Limbo route '" + config.limbo().serverName()
                                + "' active at " + created.host() + ":" + created.port() + "."
                        );
                        if (!proxySettings.isAuthServer(config.limbo().serverName())) {
                            logger.warning(
                                "Embedded Limbo '" + config.limbo().serverName() + "' is enabled but is not listed in servers.auth. "
                                    + "It will stay available as a route but pnAuth will use the configured ordinary auth servers instead."
                            );
                        }
                    } catch (Exception exception) {
                        throw new IllegalStateException("Встроенный Limbo (" + config.limbo().provider() + ") не запустился: " + exception.getMessage(), exception);
                    }
                }

                JdbcAuthRepository repository = new JdbcAuthRepository(
                    config.storage().url(),
                    config.storage().username(),
                    config.storage().password()
                );

                resources.own(repository);

                AuthService authService = new AuthService(
                    repository,
                    config.security(),
                    new TotpService(
                        repository,
                        TotpKeyStore.loadOrCreate(dataFolder.resolve("totp.key"))
                    ),
                    config.features(),
                    environment.module().getEvents(),
                    new DefaultAuthExtensionRegistry(),
                    background.get()
                );
                resources.forget(repository);
                resources.own(authService);
                HubApiClient hubClient = null;
                if (config.cluster().mode() == ClusterMode.HUB) {
                    hubClient = resources.own(new HubApiClient(config.cluster().hub(), background.get()));
                    HubCredentialAuthority authority = new HubCredentialAuthority(hubClient);
                    authService.installCredentialAuthority(authority);
                    authService.installSecondFactorAuthority(authority);
                    authService.installCentralAccountAuthority(authority);
                    authService.installAddonDataAuthority(authority);
                    authService.enableHubVerificationDelegation();
                }


                var hubInterval = ru.privatenull.pnauth.config.HubConfigSync.interval();
                if (hubClient != null && !hubInterval.isZero()) {
                    HubApiClient client = hubClient;
                    var check = background.get().scheduleWithFixedDelay(
                        () -> ru.privatenull.pnauth.config.HubConfigSync.check(client),
                        hubInterval.toMillis(), hubInterval.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                    resources.own(() -> check.cancel(false));
                }

                AuthClusterCoordinator clusterCoordinator;
                try {
                    ClusterTransport clusterTransport = switch (config.cluster().mode()) {
                        case STANDALONE -> NoopClusterTransport.INSTANCE;
                        case SHARED_DATABASE -> new DatabaseClusterTransport(
                            config.storage().url(),
                            config.storage().username(),
                            config.storage().password(),
                            config.cluster().nodeId(),
                            Duration.ofMillis(500),
                            background.get(),
                            logger.with("component", "cluster")
                        );
                        case REDIS -> new RedisClusterTransport(
                            config.cluster().redis().uri(),
                            config.cluster().redis().stream(),
                            config.cluster().nodeId(),
                            background.get(),
                            logger.with("component", "cluster")
                        );
                        case HUB -> new HubClusterTransport(
                            Objects.requireNonNull(hubClient),
                            config.cluster().nodeId(),
                            background.get(),
                            logger.with("component", "cluster")
                        );
                    };
                    clusterCoordinator = new AuthClusterCoordinator(
                        config.cluster().nodeId(),
                        authService,
                        clusterTransport,
                        dataFolder.resolve("cluster-outbox"),
                        background.get(),
                        logger.with("component", "cluster")
                    );
                } catch (Exception error) {
                    throw new IllegalStateException("Не удалось запустить синхронизацию pnAuth.", error);
                }
                resources.own(clusterCoordinator);

                if (displayAdapter != null) {
                    authService.installDisplay(displayAdapter);
                }
                if (platformAdapter != null) {
                    authService.installPlatform(platformAdapter);
                }

                // Тексты лежат в секциях texts файлов настроек, рядом со своими настройками.
                AuthMessages messages = ru.privatenull.pnauth.config.AuthMessagesYamlConfig.compose(
                    config.locale(), config.texts(), config.messageFormat());
                messages.views(new ViewPreferences(authService.sharedData()));
                messages.formats(config.formats());
                messages.cardValues(Map.of(
                    "timeout", Long.toString(config.features().authTimeout().toSeconds()),
                    "register_timeout", Long.toString(config.features().authTimeout(true).toSeconds()),
                    "min", Integer.toString(config.security().minPasswordLength()),
                    "max", Integer.toString(config.security().maxPasswordLength())));
                // Действия из texts (звук, титул, команда) выполняет pnLibrary.
                messages.effectRunner((playerId, actions, values) -> {
                    Audiences audiences = environment.getAudiences();
                    OnlinePlayer player = audiences != null ? audiences.player(playerId) : null;
                    if (player != null && environment.module() != null) {
                        environment.module().getActions().context(player, player, new java.util.HashMap<String, Object>(values))
                            .execute(actions);
                    }
                });
                messages.passwordInChat(config.commands().passwordInChat());
                messages.steps().repeatPassword(config.features().repeatPasswordWhenRegister());
                authService.installMessages(messages);
                AuthPlatformBridge bridge = bridgeFactory != null
                    ? Objects.requireNonNull(bridgeFactory.apply(proxySettings, messages), "authBridge")
                    : (bridgeAdapter != null ? bridgeAdapter : AuthPlatformBridge.NONE);
                AuthMigrationService migration = resources.own(new AuthMigrationService(repository, authService::migrationWork));
                AuthCommandService commandService = resources.own(
                    new AuthCommandService(authService, messages, bridge, migration, config.features(), config.security())
                ).commands(config.commands());
                List<ChatBot> bots = startBots(dataFolder, environment, config, authService, messages, commandService,
                    logger, background.get(), repository, closeable -> resources.own(closeable));
                for (ChatBot bot : bots) {
                    resources.own(bot);
                }
                ScheduledExecutorService backupExecutor = background.get();
                if (config.cluster().mode() == ClusterMode.HUB) {
                    obeyHub(authService, environment, config, commandService, bots, backupExecutor,
                        closeable -> resources.own(closeable));
                }
                // В режиме HUB база одна и лежит в Hub: копии делает он, команда лишь просит.
                ru.privatenull.pnauth.storage.AuthBackupService backups = hubClient != null
                    ? new ru.privatenull.pnauth.hub.client.HubBackupService(hubClient, repository, backupExecutor)
                    : new ru.privatenull.pnauth.storage.AuthBackupService(repository,
                        dataFolder.resolve(config.backup().folder()), java.time.Clock.systemUTC(), backupExecutor);
                commandService.admin(repository, backups, backupExecutor);
                commandService.limbo(limboServer, config.limbo().provider(), backupExecutor);
                commandService.configFolder(dataFolder);
                AutoCloseable backupTask = hubClient != null ? null
                    : scheduleBackups(backups, config.backup(), backupExecutor, logger.with("component", "backup"));
                if (backupTask != null) {
                    resources.own(backupTask);
                }
                ProxyAuthFlow proxyFlow = new ProxyAuthFlow(authService, proxySettings, config.access(), messages, proxyAdapter);
                LinkRequirements links = resources.own(new LinkRequirements(authService.events(), proxyAdapter,
                    authService.verification(), messages, config.links(),
                    !bots.isEmpty() || config.cluster().mode() == ClusterMode.HUB, backupExecutor));
                proxyFlow.links(links);
                // Работает при любом режиме: два прокси с одной базой защищены, даже если network.yml забыли настроить.
                if (config.singleSession() && proxyAdapter != null) {
                    // В режиме HUB у каждого прокси своя база, поэтому отметки «ник занят» лежат в Hub.
                    var places = hubClient != null
                        ? new ru.privatenull.pnauth.hub.client.HubPresenceStore(hubClient)
                        : ru.privatenull.pnauth.flow.PresenceStore.of(repository);
                    var presence = new ru.privatenull.pnauth.flow.OnlinePresence(authService.events(), places,
                        config.cluster().nodeId(), id -> proxyAdapter.player(id) != null, id -> {
                            var player = proxyAdapter.player(id);
                            if (player != null) {
                                player.disconnect(ru.privatenull.pnauth.message.render.MessageComponents.deserialize(
                                    messages.text("access.already_online"), messages.format()));
                            }
                        }, backupExecutor);
                    var heartbeat = authService.platform().getTasks().schedule(
                        org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec.builder()
                            .delay(ru.privatenull.pnauth.flow.OnlinePresence.refreshEvery())
                            .interval(ru.privatenull.pnauth.flow.OnlinePresence.refreshEvery())
                            .action(context -> presence.refresh())
                            .build());
                    resources.own(presence);
                    resources.own((AutoCloseable) heartbeat::cancel);
                    proxyFlow.presence(presence);
                    // Перезагрузка плагина: кто уже в игре, тот и держит свой ник.
                    for (var online : proxyAdapter.getPlayers()) {
                        if (authService.isAuthenticated(online.getUniqueId())) {
                            presence.adopt(online.getUniqueId(),
                                org.pnfolder.pnlibrary.api.audience.AudienceExtensions.name(online));
                        }
                    }
                    logger.info("single-session: один аккаунт — один прокси, узел " + presence.instance());
                }
                PnLogger journalLogger = logger.with("component", "journal");
                resources.own(new ru.privatenull.pnauth.flow.AuthJournal(authService.events(), dataFolder, config.journal(),
                    config.formats(), backupExecutor, journalLogger::info,
                    id -> authService.user(id).map(user -> user.lastIp()).orElse("")));
                List<ru.privatenull.pnauth.verification.bot.ChatBot> alertBots = bots;
                alertBots.forEach(bot -> bot.securityAcknowledge(id -> ru.privatenull.pnauth.flow.LoginHistory
                    .acknowledge(authService.sharedData(), id, System.currentTimeMillis())));
                boolean botsInHub = config.cluster().mode() == ClusterMode.HUB;
                resources.own(new ru.privatenull.pnauth.flow.NewPlaceNotice(authService.events(), authService.protection(),
                    id -> authService.verification().bindings(id).thenApply(all -> all.stream().anyMatch(binding ->
                        !"false".equals(binding.metadata().get(
                            ru.privatenull.pnauth.verification.DefaultVerificationService.CONFIRM_LOGIN)))),
                    (id, ip) -> {
                        alertBots.forEach(bot -> bot.newPlace(id, ip));
                        if (botsInHub) {
                            tellHub(authService, id, Map.of("op", "place", "ip", ip));
                        }
                    }, backupExecutor));
                resources.own(new ru.privatenull.pnauth.flow.LoginHistory(authService.events(), proxyAdapter,
                    authService.sharedData(), messages, config.securityAlerts(), (id, ip, count) -> {
                        alertBots.forEach(bot -> bot.securityAlert(id, ip, count));
                        if (botsInHub) {
                            tellHub(authService, id,
                                Map.of("op", "alert", "ip", ip, "count", Integer.toString(count)));
                        }
                    }, backupExecutor));
                PnLogger altsLogger = logger.with("component", "multi-accounts");
                ScheduledExecutorService viewLoader = backupExecutor;
                resources.own(authService.events().subscribe(ru.privatenull.pnauth.event.UserJoinedEvent.class,
                    event -> viewLoader.execute(() -> messages.views().preload(event.uniqueId())))::close);
                resources.own(new ru.privatenull.pnauth.flow.MultiAccountAlerts(authService.events(), proxyAdapter,
                    authService.directory(),
                    messages, config.features(), backupExecutor, altsLogger::info));

                logger.info("pnAuth core services initialized successfully.");

                PnAuthBootstrap bootstrap = new PnAuthBootstrap(
                    dataFolder,
                    logger,
                    config,
                    proxySettings,
                    limboServer,
                    repository,
                    authService,
                    messages,
                    bridge,
                    migration,
                    commandService,
                    proxyFlow,
                    platformAdapter,
                    proxyAdapter
                );
                bootstrap.bots = bots;
                bootstrap.backupTask = backupTask;
                bootstrap.clusterCoordinator = clusterCoordinator;
                bootstrap.hubClient = hubClient;
                resources.commit();
                return bootstrap;
            } catch (RuntimeException | Error failure) {
                resources.rollback(failure);
                throw failure;
            } catch (IOException failure) {
                resources.rollback(failure);
                throw new UncheckedIOException(failure);
            } catch (Throwable failure) {
                resources.rollback(failure);
                throw new IllegalStateException(failure);
            }
        }
    }

    /**
     * Автокопии базы: первая — когда с прошлой копии прошёл интервал (но не раньше чем через минуту после
     * запуска), дальше раз в интервал. После каждой копии лишние старые удаляются.
     */
    public static AutoCloseable scheduleBackups(
        ru.privatenull.pnauth.storage.AuthBackupService backups,
        ru.privatenull.pnauth.config.settings.BackupSettings settings,
        ScheduledExecutorService executor,
        PnLogger logger
    ) {
        if (!settings.automatic()) {
            return null;
        }
        long interval = settings.interval().toMillis();
        long delay = interval;
        try {
            List<ru.privatenull.pnauth.storage.AuthBackupService.Backup> existing = backups.list().join();
            long age = existing.isEmpty() ? Long.MAX_VALUE
                : System.currentTimeMillis() - existing.get(0).createdAt().toEpochMilli();
            delay = Math.max(60_000L, interval - age);
        } catch (RuntimeException failure) {
            delay = 60_000L;
        }
        java.util.concurrent.ScheduledFuture<?> task = executor.scheduleAtFixedRate(() -> backups.create()
            .thenCompose(backup -> backups.prune(settings.keep()).thenApply(removed -> backup))
            .whenComplete((backup, error) -> {
                if (error != null) {
                    logger.warning("Автокопия базы не удалась: " + error.getMessage());
                } else {
                    logger.info("Автокопия базы: " + backup.name() + " (" + backup.accounts() + " акк.)");
                }
            }), delay, interval, java.util.concurrent.TimeUnit.MILLISECONDS);
        return () -> task.cancel(false);
    }

    /** Файлы texts/<бот>.yml на область конфигов: при перезагрузке они перечитываются, а не регистрируются заново. */
    private static final Map<ConfigScope, Map<String, ManagedConfig<?>>> BOT_CONFIGS =
        java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    @SuppressWarnings("unchecked")
    private static <T> T botConfig(ConfigScope scope, String path, Class<T> type, java.util.function.Supplier<T> defaults) {
        synchronized (BOT_CONFIGS) {
            Map<String, ManagedConfig<?>> files = BOT_CONFIGS.computeIfAbsent(scope, ignored -> new java.util.HashMap<>());
            ManagedConfig<T> document = (ManagedConfig<T>) files.get(path);
            if (document == null) {
                document = AddonConfigs.registerYaml(scope, path, type, defaults);
                files.put(path, document);
                return document.loadValue();
            }
            return document.reloadValue();
        }
    }

    /** Запускает ботов, включённых в messengers.yml; тексты ботов — в texts/telegram.yml, vk.yml, discord.yml. */
    private static ru.privatenull.pnauth.verification.bot.Banners banners(Path dataFolder, AuthConfig config,
                                                                          PnLogger logger) {
        ru.privatenull.pnauth.config.files.MessengersFile.Banners settings = config.messengers().banners;
        ru.privatenull.pnauth.verification.bot.Banners banners = new ru.privatenull.pnauth.verification.bot.Banners(
            dataFolder.resolve("banners"), settings == null || settings.enabled, settings == null ? null : settings.off);
        try {
            List<String> unknown = banners.prepare();
            if (!unknown.isEmpty()) {
                logger.warning("messengers.yml → banners.off: нет таких картинок: " + String.join(", ", unknown));
            }
        } catch (java.io.IOException failure) {
            logger.warning("Не удалось создать папку banners/, берутся встроенные картинки: " + failure.getMessage());
        }
        return banners;
    }

    private static void tellHub(AuthService authService, UUID playerId, Map<String, String> values) {
        authService.publishClusterEvent(ru.privatenull.pnauth.verification.bot.BotNetwork.CHANNEL, "hub",
            playerId, values);
    }

    /** Режим HUB: боты живут в Hub, прокси говорит ему, где игрок, и выполняет «напиши» и «выкинь». */
    private static void obeyHub(AuthService authService, AuthEnvironment environment, AuthConfig config,
                                AuthCommandService commands, List<ChatBot> localBots,
                                ScheduledExecutorService executor, java.util.function.Consumer<AutoCloseable> own) {
        String node = config.cluster().nodeId();
        // Боты Hub появляются в /link сами; свой бот на прокси, если включён, важнее.
        var remote = new java.util.concurrent.ConcurrentHashMap<String, ru.privatenull.pnauth.verification.bot.RemoteBot>();
        var catalog = authService.addonStorage(ru.privatenull.pnauth.verification.bot.RemoteBot.NAMESPACE);
        var refresh = executor.scheduleWithFixedDelay(() -> catalog.entries("").thenAccept(entries -> {
            remote.keySet().retainAll(entries.keySet());
            entries.forEach((id, description) -> remote.computeIfAbsent(id, key ->
                new ru.privatenull.pnauth.verification.bot.RemoteBot(key, authService.verification(),
                    (playerId, values) -> authService.publishClusterEvent(
                        ru.privatenull.pnauth.verification.bot.BotNetwork.CHANNEL, "hub", playerId, values)))
                .update(description));
            var all = new java.util.LinkedHashMap<String, ru.privatenull.pnauth.verification.bot.GameLink>(remote);
            localBots.forEach(bot -> all.put(bot.id(), bot));
            commands.bots(List.copyOf(all.values()));
        }), 0, 10, java.util.concurrent.TimeUnit.SECONDS);
        own.accept(() -> refresh.cancel(false));
        ((ru.privatenull.pnauth.verification.DefaultVerificationService) authService.verification())
            .remoteTimeout(id -> {
                var bot = remote.get(id);
                return bot != null ? bot.loginTimeout() : Duration.ofMinutes(2);
            });
        commands.linkRules(config.links());
        var where = authService.addonStorage(ru.privatenull.pnauth.verification.bot.BotNetwork.PLAYERS);
        own.accept(authService.events().subscribe(ru.privatenull.pnauth.event.UserAuthenticatedEvent.class,
            event -> where.put(event.uniqueId(), ru.privatenull.pnauth.verification.bot.BotNetwork.KEY, node,
                Duration.ofDays(1)))::close);
        own.accept(authService.events().subscribe(ru.privatenull.pnauth.event.UserQuitEvent.class,
            event -> where.get(event.uniqueId(), ru.privatenull.pnauth.verification.bot.BotNetwork.KEY)
                .thenAccept(found -> {
                    // Игрок мог уже зайти через другой прокси: его отметку не трогаем.
                    if (found.filter(node::equals).isPresent()) {
                        where.delete(event.uniqueId(), ru.privatenull.pnauth.verification.bot.BotNetwork.KEY);
                    }
                }))::close);
        var heartbeat = executor.scheduleWithFixedDelay(() -> {
            if (environment.getProxy() != null) {
                environment.getProxy().getPlayers().stream().map(player -> player.getUniqueId())
                    .filter(authService::isAuthenticated)
                    .forEach(id -> where.put(id, ru.privatenull.pnauth.verification.bot.BotNetwork.KEY, node,
                        Duration.ofDays(1)));
            }
        }, 1, 1, java.util.concurrent.TimeUnit.HOURS);
        own.accept(() -> heartbeat.cancel(false));
        own.accept(authService.events().subscribe(ru.privatenull.pnauth.event.ClusterMessageEvent.class, event -> {
            if (!ru.privatenull.pnauth.verification.bot.BotNetwork.CHANNEL.equals(event.channel())
                || !node.equals(event.targetNode())) {
                return;
            }
            if ("pending".equals(event.payload().get("op"))) {
                var bot = remote.get(event.payload().getOrDefault("bot", ""));
                if (bot != null) {
                    bot.pending(event.playerId(), event.payload().get("account"));
                }
                return;
            }
            executor.execute(() -> {
                Audiences audiences = environment.getAudiences();
                OnlinePlayer player = audiences != null ? audiences.player(event.playerId()) : null;
                String text = event.payload().get("text");
                if (player == null || text == null) {
                    return;
                }
                var component = MessageComponents.deserialize(text, authService.messages().format());
                String operation = event.payload().getOrDefault("op", "");
                if ("say".equals(operation)) {
                    player.sendMessage(component);
                } else if ("kick".equals(operation) && environment.getProxy() != null
                    && environment.getProxy().player(event.playerId()) != null) {
                    environment.getProxy().player(event.playerId()).disconnect(component);
                }
            });
        })::close);
    }

    /** Несколько прокси: один принимает сообщения бота, действия уходят туда, где игрок. */
    private static void connectNetwork(
        List<ChatBot> bots,
        ru.privatenull.pnauth.verification.bot.BotNetwork network,
        GamePlayers local,
        AuthService authService,
        ru.privatenull.pnauth.storage.AuthRepository repository,
        String node,
        PnLogger logger,
        ScheduledExecutorService executor,
        java.util.function.Consumer<AutoCloseable> own
    ) {
        String instance = node + "#" + UUID.randomUUID().toString().substring(0, 8);
        for (ChatBot bot : bots) {
            var leader = new ru.privatenull.pnauth.cluster.BotLeader(repository, bot.id(), instance,
                ru.privatenull.pnauth.cluster.BotLeader.configuredLease(),
                ru.privatenull.pnauth.cluster.BotLeader.allows(node), java.time.Clock.systemUTC(),
                leads -> logger.info(bot.displayName() + ": сообщения бота "
                    + (leads ? "принимает этот прокси" : "принимает другой прокси")));
            leader.refresh();
            long every = leader.refreshEvery().toMillis();
            var renewal = executor.scheduleWithFixedDelay(leader::refresh, every, every,
                java.util.concurrent.TimeUnit.MILLISECONDS);
            own.accept(leader);
            own.accept(() -> renewal.cancel(false));
            bot.network(network, leader::leads);
        }
        own.accept(authService.events().subscribe(ru.privatenull.pnauth.event.UserAuthenticatedEvent.class,
            event -> executor.execute(() -> network.joined(event.uniqueId())))::close);
        own.accept(authService.events().subscribe(ru.privatenull.pnauth.event.UserQuitEvent.class,
            event -> executor.execute(() -> network.left(event.uniqueId())))::close);
        own.accept(authService.events().subscribe(ru.privatenull.pnauth.event.ClusterMessageEvent.class, event -> {
            if (!ru.privatenull.pnauth.verification.bot.BotNetwork.CHANNEL.equals(event.channel())
                || !node.equals(event.targetNode())) {
                return;
            }
            executor.execute(() -> {
                var values = event.payload();
                switch (values.getOrDefault("op", "")) {
                    case "say" -> local.send(event.playerId(), values.get("text"));
                    case "kick" -> local.kick(event.playerId(), values.get("text"));
                    default -> bots.stream().filter(bot -> bot.id().equals(values.get("bot"))).findFirst()
                        .ifPresent(bot -> bot.forwarded(values.get("op"), event.playerId(), values));
                }
            });
        })::close);
    }

    private static List<ChatBot> startBots(
        Path dataFolder,
        AuthEnvironment environment,
        AuthConfig config,
        AuthService authService,
        AuthMessages messages,
        AuthCommandService commands,
        PnLogger logger,
        ScheduledExecutorService executor,
        ru.privatenull.pnauth.storage.AuthRepository repository,
        java.util.function.Consumer<AutoCloseable> own
    ) {
        ConfigScope scope = environment.module().getConfigs();
        if (scope == null) {
            return List.of();
        }
        String node = config.cluster().nodeId();
        var network = new ru.privatenull.pnauth.verification.bot.BotNetwork(repository, node,
            (target, playerId, payload) -> authService.publishClusterEvent(
                ru.privatenull.pnauth.verification.bot.BotNetwork.CHANNEL, target, playerId, payload),
            java.time.Clock.systemUTC());
        GamePlayers local = new GamePlayers() {
            @Override
            public boolean online(UUID playerId) {
                Audiences audiences = environment.getAudiences();
                return audiences != null && audiences.player(playerId) != null;
            }

            @Override
            public boolean send(UUID playerId, String message) {
                Audiences audiences = environment.getAudiences();
                OnlinePlayer player = audiences != null ? audiences.player(playerId) : null;
                if (player == null) {
                    return false;
                }
                player.sendMessage(MessageComponents.deserialize(message, messages.format()));
                return true;
            }

            @Override
            public boolean kick(UUID playerId, String message) {
                NetworkProxy proxy = environment.getProxy();
                NetworkPlayer player = proxy != null ? proxy.player(playerId) : null;
                if (player == null) {
                    return false;
                }
                player.disconnect(MessageComponents.deserialize(message, messages.format()));
                return true;
            }
        };
        // Игрок может быть на другом прокси: тогда сообщение и отключение отдаются ему.
        GamePlayers players = new GamePlayers() {
            @Override
            public boolean online(UUID playerId) {
                return local.online(playerId) || network.playerNode(playerId).isPresent();
            }

            @Override
            public boolean send(UUID playerId, String message) {
                return local.send(playerId, message) || relay("say", playerId, message);
            }

            @Override
            public boolean kick(UUID playerId, String message) {
                return local.kick(playerId, message) || relay("kick", playerId, message);
            }

            private boolean relay(String operation, UUID playerId, String message) {
                var there = network.playerNode(playerId);
                there.ifPresent(target -> network.forward(target, "", operation, playerId,
                    java.util.Map.of("text", message)));
                return there.isPresent();
            }
        };
        List<ChatBot> bots = createBots(dataFolder, scope, config, authService, messages, commands, players,
            logger, executor);
        if (!bots.isEmpty()) {
            connectNetwork(bots, network, local, authService, repository, node, logger, executor, own);
        }
        bots.forEach(ChatBot::start);
        return List.copyOf(bots);
    }

    /** Боты по {@code messengers.yml}, ещё не запущенные. Одни и те же на прокси и в Hub. */
    public static List<ChatBot> createBots(
        Path dataFolder,
        ConfigScope scope,
        AuthConfig config,
        AuthService authService,
        AuthMessages messages,
        AuthCommandService commands,
        GamePlayers players,
        PnLogger logger,
        ScheduledExecutorService executor
    ) {
        TelegramConfig telegram = TelegramConfig.of(config.messengers().telegram,
            botConfig(scope, ru.privatenull.pnauth.config.MessageLayout.TELEGRAM, BotTextsFile.class, () -> TelegramConfig.defaultTexts(config.locale())))
            .miniApp(config.messengers().telegramMiniApp)
            .widget(config.messengers().telegramWidget)
            .rich(config.messengers().telegramRich)
            .banners(banners(dataFolder, config, logger));
        VkConfig vk = VkConfig.of(config.messengers().vk,
            botConfig(scope, ru.privatenull.pnauth.config.MessageLayout.VK, BotTextsFile.class, () -> VkConfig.defaultTexts(config.locale())));
        DiscordConfig discord = DiscordConfig.of(config.messengers().discord,
            botConfig(scope, ru.privatenull.pnauth.config.MessageLayout.DISCORD, BotTextsFile.class, () -> DiscordConfig.defaultTexts(config.locale())));
        List<ChatBot> bots = new java.util.ArrayList<>();
        if (TelegramBot.usable(telegram)) {
            bots.add(new TelegramBot(telegram, authService, authService.addonStorage(TelegramBot.CHATS_NAMESPACE),
                players, messages, logger.with("component", "telegram"), executor));
        }
        if (VkBot.usable(vk)) {
            bots.add(new VkBot(vk, authService, authService.addonStorage(VkBot.CHATS_NAMESPACE),
                players, messages, logger.with("component", "vk"), executor));
        }
        if (DiscordBot.usable(discord)) {
            bots.add(new DiscordBot(discord, authService, authService.addonStorage(DiscordBot.CHATS_NAMESPACE),
                players, messages, logger.with("component", "discord"), executor));
        }
        bots.forEach(bot -> bot.passwordRules(config.security().passwordRules()));
        bots.forEach(bot -> bot.unlinkRules(config.links()));
        commands.linkRules(config.links());
        for (ChatBot bot : bots) {
            bot.records(commands::account);
            ru.privatenull.pnauth.config.files.MessengersFile.Bot settings = switch (bot.id()) {
                case "vk" -> config.messengers().vk;
                case "discord" -> config.messengers().discord;
                default -> config.messengers().telegram;
            };
            bot.admins(new ru.privatenull.pnauth.verification.bot.BotAdmins(
                    settings.admins == null ? null : new ru.privatenull.pnauth.verification.bot.BotAdmins.Config(
                        settings.admins.owners, settings.admins.superAdmins, settings.admins.admins),
                    authService.addonStorage("pnauth-bot-admins-" + bot.id())),
                commands::accountId);
        }
        ru.privatenull.pnauth.config.files.MessengersFile.Protection rules = config.messengers().protection;
        if (rules != null) {
            authService.protection().settings(new ru.privatenull.pnauth.security.AccountProtection.Settings(
                rules.freeze, rules.newPlaceNotice, rules.rememberPlace, rules.rememberButton, rules.knownPlace));
        }
        bots.forEach(bot -> bot.protection(authService.protection()));
        commands.protection(authService.protection());
        commands.bots(bots);
        return bots;
    }
}
