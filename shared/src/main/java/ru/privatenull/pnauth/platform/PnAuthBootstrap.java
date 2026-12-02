package ru.privatenull.pnauth.platform;

import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.access.AuthAccessService;
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator;
import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;
import ru.privatenull.pnauth.cluster.transport.DatabaseClusterTransport;
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport;
import ru.privatenull.pnauth.cluster.transport.NoopClusterTransport;
import ru.privatenull.pnauth.cluster.transport.redis.RedisClusterTransport;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.dialog.PlayerDialogs;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.flow.AuthLifecycleCoordinator;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.LimboServerRegistry;
import ru.privatenull.pnauth.limbo.picolimbo.PicoLimboProvider;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.adapter.PlatformLimboAdapter;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.ExternalVerificationService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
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
    public final AuthAccessService accessService;
    public final AuthLifecycleCoordinator lifecycleCoordinator;
    public final AuthEnvironment platform;
    public final NetworkProxy proxy;

    private ExternalVerificationService externalVerification;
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
        AuthAccessService accessService,
        AuthLifecycleCoordinator lifecycleCoordinator,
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
        this.accessService = accessService;
        this.lifecycleCoordinator = lifecycleCoordinator;
        this.platform = platform;
        this.proxy = proxy;
    }

    public Path dataFolder() {
        return dataFolder;
    }

    public PnLogger logger() {
        return logger;
    }

    public AuthConfig config() {
        return config;
    }

    public ProxySettings proxySettings() {
        return proxySettings;
    }

    public LimboServer limbo() {
        return limbo;
    }

    public JdbcAuthRepository repository() {
        return repository;
    }

    public AuthService authService() {
        return authService;
    }

    public AuthMessages messages() {
        return messages;
    }

    public AuthPlatformBridge authBridge() {
        return authBridge;
    }

    public AuthMigrationService migration() {
        return migration;
    }

    public AuthCommandService commandService() {
        return commandService;
    }

    public AuthAccessService accessService() {
        return accessService;
    }

    public AuthLifecycleCoordinator lifecycleCoordinator() {
        return lifecycleCoordinator;
    }

    public AuthEnvironment platform() {
        return platform;
    }

    public NetworkProxy proxy() {
        return proxy;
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
        if (externalVerification != null) {
            closing.own(externalVerification);
        }
        if (clusterCoordinator != null) {
            closing.own(clusterCoordinator);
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
        private PlatformLimboAdapter limboAdapter;
        private NetworkProxy proxyAdapter;
        private LimboServer retainedLimbo;
        private final List<LimboServerProvider> limboProviders = new ArrayList<>(List.of(new PicoLimboProvider()));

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
            return this;
        }

        public Builder limbo(PlatformLimboAdapter limbo) {
            this.limboAdapter = limbo;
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
            PnLogger logger = environment.module().getLogger().with("component", "bootstrap");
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
                        } else if (limboAdapter != null) {
                            limboAdapter.registerRoute(config.limbo().serverName(), created.host(), created.port());
                        }

                        logger.info(
                            "PicoLimbo embedded server route '" + config.limbo().serverName()
                                + "' active at " + created.host() + ":" + created.port() + "."
                        );
                        if (!proxySettings.isAuthServer(config.limbo().serverName())) {
                            logger.warning(
                                "Embedded Limbo '" + config.limbo().serverName() + "' is enabled but is not listed in servers.auth. "
                                    + "It will stay available as a route but pnAuth will use the configured ordinary auth servers instead."
                            );
                        }
                    } catch (Exception exception) {
                        throw new IllegalStateException("Embedded PicoLimbo is enabled but could not be started", exception);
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
                }

                ExternalVerificationService externalVerification = new ExternalVerificationService(
                    config.externalVerification(),
                    authService.extensions(),
                    logger.with("component", "external-verification"),
                    background.get()
                );
                resources.own(externalVerification);
                externalVerification.start();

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

                AuthMessages messages = AuthMessages.load(
                    dataFolder.resolve("messages"),
                    config.locale(),
                    config.messageFormat()
                );
                AuthPlatformBridge bridge = bridgeAdapter != null ? bridgeAdapter : new AuthPlatformBridge() {
                    @Override
                    public void authenticated(UUID uniqueId) {
                    }

                    @Override
                    public void loggedOut(UUID uniqueId) {
                    }

                    @Override
                    public void accountDeleted(UUID uniqueId) {
                    }
                };
                AuthMigrationService migration = resources.own(new AuthMigrationService(repository, authService::migrationWork));
                AuthCommandService commandService = resources.own(
                    new AuthCommandService(authService, messages, bridge, migration, config.features())
                );
                AuthAccessService accessService = new AuthAccessService(authService, proxySettings, config.access(), messages);
                AuthLifecycleCoordinator lifecycleCoordinator = new AuthLifecycleCoordinator(authService, accessService);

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
                    accessService,
                    lifecycleCoordinator,
                    platformAdapter,
                    proxyAdapter
                );
                bootstrap.externalVerification = externalVerification;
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
