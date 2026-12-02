package ru.privatenull.pnauth.platform

import org.pnfolder.pnlibrary.api.logging.PnLogger
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import ru.privatenull.pnauth.access.AuthAccessService
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator
import ru.privatenull.pnauth.cluster.ClusterMode
import ru.privatenull.pnauth.cluster.transport.DatabaseClusterTransport
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport
import ru.privatenull.pnauth.cluster.transport.NoopClusterTransport
import ru.privatenull.pnauth.cluster.transport.redis.RedisClusterTransport
import ru.privatenull.pnauth.command.AuthCommandService
import ru.privatenull.pnauth.command.AuthPlatformBridge
import ru.privatenull.pnauth.config.AuthConfig
import ru.privatenull.pnauth.config.settings.ProxySettings
import ru.privatenull.pnauth.dialog.PlayerDialogs
import ru.privatenull.pnauth.display.PlayerDisplay
import ru.privatenull.pnauth.flow.AuthLifecycleCoordinator
import ru.privatenull.pnauth.hub.client.HubApiClient
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority
import ru.privatenull.pnauth.limbo.LimboServer
import ru.privatenull.pnauth.limbo.LimboServerContext
import ru.privatenull.pnauth.limbo.LimboServerProvider
import ru.privatenull.pnauth.limbo.LimboServerRegistry
import ru.privatenull.pnauth.limbo.picolimbo.PicoLimboProvider
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.platform.adapter.PlatformLimboAdapter
import ru.privatenull.pnauth.security.totp.TotpKeyStore
import ru.privatenull.pnauth.security.totp.TotpService
import ru.privatenull.pnauth.service.AuthService
import ru.privatenull.pnauth.storage.AuthMigrationService
import ru.privatenull.pnauth.storage.JdbcAuthRepository
import ru.privatenull.pnauth.verification.ExternalVerificationService
import java.net.InetSocketAddress
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fluent bootstrap builder and service registry container for initializing pnAuth
 * consistently using clean AuthEnvironment adapters across BungeeCord, Velocity, Paper, and Folia.
 */
class PnAuthBootstrap private constructor(
    val dataFolder: Path,
    val logger: PnLogger,
    val config: AuthConfig,
    val proxySettings: ProxySettings,
    val limbo: LimboServer?,
    val repository: JdbcAuthRepository,
    val authService: AuthService,
    val messages: AuthMessages,
    val authBridge: AuthPlatformBridge,
    val migration: AuthMigrationService,
    val commandService: AuthCommandService,
    val accessService: AuthAccessService,
    val lifecycleCoordinator: AuthLifecycleCoordinator,
    val platform: AuthEnvironment?,
    val proxy: NetworkProxy?,
) : AutoCloseable {

    private var externalVerification: ExternalVerificationService? = null
    private var hubClient: HubApiClient? = null
    private var clusterCoordinator: AuthClusterCoordinator? = null

    override fun close() {
        closeInternal(closeLimbo = true)
    }

    /** Stops reloadable services while keeping the native embedded limbo process alive. */
    fun closeForReload() {
        closeInternal(closeLimbo = false)
    }

    private val closed = AtomicBoolean()
    private fun closeInternal(closeLimbo: Boolean) {
        if (!closed.compareAndSet(false, true)) return
        val closing = StartupResources()
        closing.own(authService)
        closing.own(migration)
        if (closeLimbo) {
            limbo?.let { server ->
                closing.own(
                    AutoCloseable {
                        try {
                            proxy?.server(config.limbo.serverName)?.let { proxy.removeServer(it) }
                        } finally {
                            server.close()
                        }
                    },
                )
            }
        }
        closing.own(commandService)
        hubClient?.let(closing::own)
        externalVerification?.let(closing::own)
        clusterCoordinator?.let(closing::own)
        val failure = IllegalStateException("pnAuth shutdown failed")
        closing.rollback(failure)
        if (failure.suppressed.isNotEmpty()) throw failure
    }

    companion object {
        @JvmStatic
        fun builder(): Builder = Builder()
    }

    class Builder {
        private var folder: Path? = null
        private var configuration: AuthConfig? = null
        private var platformAdapter: AuthEnvironment? = null
        private var displayAdapter: PlayerDisplay? = null
        private var dialogAdapter: PlayerDialogs? = null
        private var bridgeAdapter: AuthPlatformBridge? = null
        private var limboAdapter: PlatformLimboAdapter? = null
        private var proxyAdapter: NetworkProxy? = null
        private var retainedLimbo: LimboServer? = null
        private val limboProviders: MutableList<LimboServerProvider> = mutableListOf(PicoLimboProvider())

        fun dataFolder(path: Path): Builder {
            this.folder = path
            return this
        }

        fun configuration(config: AuthConfig): Builder {
            configuration = config
            return this
        }

        fun platform(platform: AuthEnvironment): Builder {
            this.platformAdapter = platform
            return this
        }

        fun display(display: PlayerDisplay): Builder {
            this.displayAdapter = display
            return this
        }

        fun dialogs(dialogs: PlayerDialogs): Builder {
            this.dialogAdapter = dialogs
            return this
        }

        fun authBridge(bridge: AuthPlatformBridge): Builder {
            this.bridgeAdapter = bridge
            return this
        }

        fun limbo(limbo: PlatformLimboAdapter): Builder {
            this.limboAdapter = limbo
            return this
        }

        fun proxy(proxy: NetworkProxy): Builder {
            this.proxyAdapter = proxy
            return this
        }

        /** Reuses the already running native limbo server during a configuration reload. */
        fun retainedLimbo(server: LimboServer?): Builder {
            this.retainedLimbo = server
            return this
        }

        fun registerLimboProvider(provider: LimboServerProvider): Builder {
            this.limboProviders.add(provider)
            return this
        }

        fun build(): PnAuthBootstrap {
            val dataFolder = folder ?: throw IllegalStateException("dataFolder must be specified")

            val config = requireNotNull(configuration) { "A validated module configuration must be supplied" }
            val environment = requireNotNull(platformAdapter) { "pnAuth requires its registered module context" }
            val logger = environment.module.logger.with("component", "bootstrap")
            val resources = StartupResources()
            fun background(): ScheduledExecutorService = ModuleExecutor(environment.module.tasks)
            try {
                val proxySettings = config.proxy

                val limboRegistry = LimboServerRegistry()
                for (provider in limboProviders) {
                    limboRegistry.register(provider)
                }

                var limboServer: LimboServer? = retainedLimbo
                if (config.limbo.enabled) {
                    try {
                        val created = limboServer ?: limboRegistry.create(
                            config.limbo.provider,
                            LimboServerContext(dataFolder, config.limbo, background()),
                        ).also {
                            limboServer = it
                            resources.own(it)
                            it.start()
                        }
                        limboServer = created

                        val network = proxyAdapter
                        if (network != null) {
                            val address = InetSocketAddress(created.host(), created.port())
                            val existing = network.server(config.limbo.serverName)
                            if (existing != null && retainedLimbo != null) {
                                check(existing.address == address) { "Retained limbo route has a different address" }
                            } else {
                                val route = network.addServer(config.limbo.serverName, address)
                                resources.own(AutoCloseable { network.removeServer(route) })
                            }
                        } else {
                            limboAdapter?.registerRoute(config.limbo.serverName, created.host(), created.port())
                        }

                        logger.info(
                            "PicoLimbo embedded server route '${config.limbo.serverName}' active at ${created.host()}:${created.port()}.",
                        )
                        if (!proxySettings.isAuthServer(config.limbo.serverName)) {
                            logger.warning(
                                "Embedded Limbo '${config.limbo.serverName}' is enabled but is not listed in servers.auth. " +
                                    "It will stay available as a route but pnAuth will use the configured ordinary auth servers instead.",
                            )
                        }
                    } catch (exception: Exception) {
                        throw IllegalStateException("Embedded PicoLimbo is enabled but could not be started", exception)
                    }
                }

                val repository = JdbcAuthRepository(
                    config.storage.url,
                    config.storage.username,
                    config.storage.password,
                )

                resources.own(repository)

                val authService = AuthService(
                    repository,
                    config.security,
                    TotpService(
                        repository,
                        TotpKeyStore.loadOrCreate(dataFolder.resolve("totp.key")),
                    ),
                    config.features,
                    environment.module.events,
                    background = background(),
                )
                resources.forget(repository)
                resources.own(authService)
                var hubClient: HubApiClient? = null
                if (config.cluster.mode == ClusterMode.HUB) {
                    hubClient = resources.own(HubApiClient(config.cluster.hub, background()))
                    val authority = HubCredentialAuthority(hubClient)
                    authService.installCredentialAuthority(authority)
                    authService.installSecondFactorAuthority(authority)
                    authService.installCentralAccountAuthority(authority)
                }

                val externalVerification = ExternalVerificationService(
                    config.externalVerification,
                    authService.extensions(),
                    logger.with("component", "external-verification"),
                    background(),
                )
                resources.own(externalVerification)
                externalVerification.start()

                val clusterCoordinator = try {
                    val clusterTransport = when (config.cluster.mode) {
                        ClusterMode.STANDALONE -> NoopClusterTransport

                        ClusterMode.SHARED_DATABASE -> DatabaseClusterTransport(
                            config.storage.url,
                            config.storage.username,
                            config.storage.password,
                            config.cluster.nodeId,
                            providedExecutor = background(),
                            logger = logger.with("component", "cluster"),
                        )

                        ClusterMode.REDIS -> RedisClusterTransport(
                            config.cluster.redis.uri,
                            config.cluster.redis.stream,
                            config.cluster.nodeId,
                            background(),
                            logger.with("component", "cluster"),
                        )

                        ClusterMode.HUB -> HubClusterTransport(
                            requireNotNull(hubClient),
                            config.cluster.nodeId,
                            background(),
                            logger.with("component", "cluster"),
                        )
                    }
                    AuthClusterCoordinator(
                        config.cluster.nodeId,
                        authService,
                        clusterTransport,
                        dataFolder.resolve("cluster-outbox"),
                        background(),
                        logger.with("component", "cluster"),
                    )
                } catch (error: Exception) {
                    throw IllegalStateException("Не удалось запустить синхронизацию pnAuth.", error)
                }
                resources.own(clusterCoordinator)

                displayAdapter?.let { authService.installDisplay(it) }
                platformAdapter?.let { authService.installPlatform(it) }

                val messages = AuthMessages.load(dataFolder.resolve("messages"), config.locale, config.messageFormat)
                val bridge = bridgeAdapter ?: object : AuthPlatformBridge {
                    override fun authenticated(uniqueId: UUID) {}
                    override fun loggedOut(uniqueId: UUID) {}
                    override fun accountDeleted(uniqueId: UUID) {}
                }
                val migration = resources.own(AuthMigrationService(repository, submitWork = authService::migrationWork))
                val commandService = resources.own(AuthCommandService(authService, messages, bridge, migration, config.features))
                val accessService = AuthAccessService(authService, proxySettings, config.access, messages)
                val lifecycleCoordinator = AuthLifecycleCoordinator(authService, accessService)

                logger.info("pnAuth core services initialized successfully.")

                return PnAuthBootstrap(
                    dataFolder, logger, config, proxySettings, limboServer,
                    repository, authService, messages, bridge, migration,
                    commandService, accessService, lifecycleCoordinator, platformAdapter, proxyAdapter,
                ).also {
                    it.externalVerification = externalVerification
                    it.clusterCoordinator = clusterCoordinator
                    it.hubClient = hubClient
                    resources.commit()
                }
            } catch (failure: Throwable) {
                resources.rollback(failure)
                throw failure
            }
        }
    }
}
