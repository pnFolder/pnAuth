package ru.privatenull.pnauth.platform;

import java.util.function.Function;
import ru.privatenull.pnauth.libs.DownloadProgress;
import ru.privatenull.pnauth.libs.Libraries;
import ru.privatenull.pnauth.libs.LibraryPreload;
import ru.privatenull.pnauth.config.files.DatabaseFile;
import ru.privatenull.pnauth.config.Config;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator;
import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.dialog.PlayerDialogs;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.picolimbo.PicoLimboProvider;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordFormats;
import ru.privatenull.pnauth.verification.bot.ChatBot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.time.Clock;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.hub.client.HubBackupService;
import ru.privatenull.pnauth.limbo.nanolimbo.NanoLimboProvider;
import ru.privatenull.pnauth.limbo.paper.PaperLimboProvider;
import ru.privatenull.pnauth.storage.AuthBackupService;

/**
 * Fluent bootstrap builder and service registry container for initializing pnAuth
 * consistently using clean AuthEnvironment adapters across BungeeCord, Velocity, Paper, and Folia.
 */
public class PnAuthBootstrap implements AutoCloseable {
    public final Path dataFolder;
    public final PnLogger logger;
    public final AuthConfig config;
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
                        NetworkServer server = proxy.server(Config.LIMBO.SERVER_NAME);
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
            closing.own(HttpSettings::shutdownBridges);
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
        private Function<AuthMessages, AuthPlatformBridge> bridgeFactory;
        private NetworkProxy proxyAdapter;
        private LimboServer retainedLimbo;
        private final List<LimboServerProvider> limboProviders = new ArrayList<>(List.of(new PicoLimboProvider(),
            new NanoLimboProvider(),
            new PaperLimboProvider()));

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

        public Builder authBridge(Function<AuthMessages, AuthPlatformBridge> bridgeFactory) {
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
            // Активируем config.yml → network сразу — до запуска PicoLimbo, HubApiClient и ботов.
            Config.use(config.files());
            HttpSettings.activate(config.http());
            PnLogger logger = environment.module().getLogger().with("component", "bootstrap");
            if (config.http().hasConfiguredProxy()) {
                logger.with("component", "network").info("Активные прокси (config.yml → network): " + config.http().describeActiveSummary());
            } else if (config.http().proxy().isPresent()) {
                logger.with("component", "network").warning(
                    "В config.yml → network указан общий proxy, но в разделе services все сервисы отключены (false) — прокси не используется.");
            }
            StartupResources resources = new StartupResources();
            Supplier<ScheduledExecutorService> background = () -> new ModuleExecutor(environment.module().getTasks());
            try {
                DownloadProgress.use(logger::info);
                // Сначала все библиотеки, потом запуск: Limbo и боты не начинаются, пока загрузка не кончилась.
                LibraryPreload libraries = new LibraryPreload(logger::info, logger::warning);
                DatabaseFile.Address database = Config.DATABASE.address(dataFolder);
                libraries.driver(database.url());
                JdbcAuthRepository repository = new JdbcAuthRepository(
                    database.url(),
                    database.username(),
                    database.password()
                );
                resources.own(repository);
                PasswordFormats formats = PasswordFormats.read(database.url(), database.username(), database.password());
                Set<Libraries.Lib> required = LibraryPreload.required(
                    config.security().HASHING.algorithm(), formats.stored(), formats.chains());
                if (Config.LIMBO.enabledServers().values().stream()
                    .anyMatch(limbo -> "pico".equalsIgnoreCase(limbo.PROVIDER))) {
                    required.add(Libraries.Lib.JNA);
                }
                libraries.rest(required);

                LimboServer limboServer = LimboStartup.start(config, dataFolder, proxyAdapter, retainedLimbo,
                    limboProviders, background, resources, logger);

                AuthService authService = new AuthService(
                    repository,
                    config.security(),
                    new TotpService(
                        repository,
                        TotpKeyStore.loadOrCreate(dataFolder.resolve("totp.key"))
                    ),
                    config.files(),
                    environment.module().getEvents(),
                    new DefaultAuthExtensionRegistry(logger),
                    background.get()
                );
                resources.forget(repository);
                resources.own(authService);
                HubApiClient hubClient = ClusterStartup.hub(config, authService, background, resources);
                AuthClusterCoordinator clusterCoordinator = ClusterStartup.coordinator(config, dataFolder, authService,
                    hubClient, background, resources, logger);

                if (displayAdapter != null) {
                    authService.installDisplay(displayAdapter);
                }
                if (platformAdapter != null) {
                    authService.installPlatform(platformAdapter);
                }

                AuthMessages messages = MessagesStartup.create(config, environment, authService);
                AuthPlatformBridge bridge = bridgeFactory != null
                    ? Objects.requireNonNull(bridgeFactory.apply(messages), "authBridge")
                    : (bridgeAdapter != null ? bridgeAdapter : AuthPlatformBridge.NONE);
                AuthMigrationService migration = resources.own(new AuthMigrationService(repository, authService::migrationWork));
                AuthCommandService commandService = resources.own(
                    new AuthCommandService(authService, messages, bridge, migration, config.files(), config.security())
                ).commands(Config.COMMANDS);
                List<ChatBot> bots = BotStartup.start(dataFolder, environment, config, authService, messages, commandService,
                    logger, background.get(), repository, closeable -> resources.own(closeable));
                for (ChatBot bot : bots) {
                    resources.own(bot);
                }
                ScheduledExecutorService backupExecutor = background.get();
                if (Config.NETWORK.CLUSTER.mode() == ClusterMode.HUB) {
                    HubBotLink.connect(authService, environment, config, commandService, bots, backupExecutor,
                        closeable -> resources.own(closeable));
                }
                // В режиме HUB база одна и лежит в Hub: копии делает он, команда лишь просит.
                AuthBackupService backups = hubClient != null
                    ? new HubBackupService(hubClient, repository, backupExecutor)
                    : new AuthBackupService(repository,
                        dataFolder.resolve(Config.DATABASE.BACKUP.folder()), Clock.systemUTC(), backupExecutor);
                commandService.admin(repository, backups, backupExecutor);
                commandService.limbo(limboServer, Config.LIMBO.PROVIDER, backupExecutor);
                commandService.configFolder(dataFolder);
                AutoCloseable backupTask = hubClient != null ? null
                    : BackupSchedule.start(backups, backupExecutor, logger.with("component", "backup"));
                if (backupTask != null) {
                    resources.own(backupTask);
                }
                ProxyAuthFlow proxyFlow = FlowStartup.start(config, dataFolder, proxyAdapter, authService, messages, repository,
                    hubClient, bots, backupExecutor, resources, logger);
                commandService.presence(proxyFlow.presence());

                logger.info("pnAuth core services initialized successfully.");

                PnAuthBootstrap bootstrap = new PnAuthBootstrap(
                    dataFolder,
                    logger,
                    config,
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
}
