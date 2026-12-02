package ru.privatenull.pnauth.velocity

import com.github.retrooper.packetevents.PacketEvents
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.proxy.ProxyServer
import net.kyori.adventure.text.Component
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.ExtensionKernel
import ru.privatenull.pnauth.api.PnAuthHandle
import ru.privatenull.pnauth.command.AuthCommands
import ru.privatenull.pnauth.config.AuthConfig
import ru.privatenull.pnauth.config.PnAuthConfiguration
import ru.privatenull.pnauth.config.settings.ServerTargetType
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap
import ru.privatenull.pnauth.display.AuthDisplay
import ru.privatenull.pnauth.flow.ProxyAuthActions
import ru.privatenull.pnauth.limbo.LimboServer
import ru.privatenull.pnauth.platform.AuthEnvironment
import ru.privatenull.pnauth.platform.PnAuthBootstrap
import ru.privatenull.pnauth.platform.adapter.DeferredAuthBridgeAdapter
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs
import ru.privatenull.pnauth.velocity.dialog.VelocityDialogCoordinator
import java.io.IOException
import java.nio.file.Path
import java.util.function.Function

/**
 * Velocity runtime wiring for pnAuth.
 *
 * Keeps `PnAuthVelocityPlugin` minimal: the plugin delegates lifecycle and getters to this class.
 */
class PnAuthVelocityRuntime private constructor(private val owner: Any, private val proxy: ProxyServer, private val dataDirectory: Path) : PnAuthHandle {
    private lateinit var configuration: PnAuthConfiguration
    private val log get() = requireNotNull(libraryContext).logger
    private var libraryContext: org.pnfolder.pnlibrary.api.plugin.ModuleContext? = null
    fun library(context: org.pnfolder.pnlibrary.api.plugin.ModuleContext): PnAuthVelocityRuntime {
        check(libraryContext == null) { "pnAuth module is already assigned" }
        configuration = PnAuthConfiguration(context.configs, dataDirectory.resolve("config.yml"), ::validateServerTargets, context.logger)
        libraryContext = context
        return this
    }

    private var apiObserver: (AuthApi?) -> Unit = {}

    fun observeApi(observer: (AuthApi?) -> Unit) {
        apiObserver = observer
        observer(bootstrap?.authService)
    }

    private var bootstrap: PnAuthBootstrap? = null
    private var commandRegistrar: AuthCommands? = null
    private var actions: ProxyAuthActions? = null
    private var authTasks: VelocityAuthTasks? = null
    private var authListener: VelocityAuthListener? = null
    private var dialogs: VelocityDialogCoordinator? = null
    private var playerDisplay: AuthDisplay? = null
    private var playerDialogs: PacketEventsPlayerDialogs? = null
    private var platform: AuthEnvironment? = null
    private var proxyAdapter: NetworkProxy? = null

    fun onProxyInitialization(retainedLimbo: LimboServer? = null, acceptedConfig: AuthConfig? = null) {
        try {
            val dependency = PacketEventsBootstrap.ensure(
                PacketEventsBootstrap.Platform.VELOCITY,
                dataDirectory,
                dataDirectory.parent,
                log::info,
            )
            if (dependency == PacketEventsBootstrap.Result.INSTALLED_RESTART_REQUIRED) {
                PacketEventsBootstrap.logRestartNotice(PacketEventsBootstrap.Platform.VELOCITY, log::warning)
                proxy.shutdown(Component.text("PacketEvents installed by pnAuth; restart the proxy"))
                return
            }
            if (PacketEvents.getAPI() == null || !PacketEvents.getAPI().isLoaded) {
                throw IllegalStateException("PacketEvents is not loaded; enable auto-install or install it manually")
            }

            val config = acceptedConfig ?: configuration.load()
            validateServerTargets(config)

            val display = AuthDisplay(PnLibraryProvider.get().audiences, requireNotNull(libraryContext).tasks, false, config.messageFormat)
            playerDisplay = display

            val pDialogs = PacketEventsPlayerDialogs(
                Function { uniqueId -> proxy.getPlayer(uniqueId).orElse(null) },
                log.with("component", "dialog-transport"),
            )
            playerDialogs = pDialogs

            val vPlatform =
                AuthEnvironment(PnLibraryProvider.get().audiences, requireNotNull(libraryContext), pDialogs, display, PnLibraryProvider.get().proxy, "")
            platform = vPlatform

            val proxyFacade = requireNotNull(PnLibraryProvider.get().proxy) { "pnLibrary proxy API is unavailable" }
            proxyAdapter = proxyFacade

            val bridge = DeferredAuthBridgeAdapter()

            val boot = PnAuthBootstrap.builder()
                .dataFolder(dataDirectory)
                .configuration(config)
                .platform(vPlatform)
                .display(display)
                .dialogs(pDialogs)
                .proxy(proxyFacade)
                .authBridge(bridge)
                .retainedLimbo(retainedLimbo)
                .build()
            bootstrap = boot
            apiObserver(boot.authService)

            val vActions =
                ProxyAuthActions(proxyFacade, boot.proxySettings, boot.messages) {
                    proxy.getPlayer(it).flatMap { player -> player.virtualHost }.orElse(null)?.hostString
                }
            actions = vActions
            bridge.bind(vActions)

            val vDialogs = VelocityDialogCoordinator(
                owner, proxy, boot.authService, boot.commandService, boot.messages,
                config.features, config.processingTitle, config.messageFormat,
                config.security.maxPasswordLength, boot.proxySettings, vPlatform,
            )
            dialogs = vDialogs

            commandRegistrar = AuthCommands(requireNotNull(libraryContext), boot.commandService, boot.messages, ::reloadConfiguration)

            val listener = VelocityAuthListener(
                proxy, boot.authService, boot.lifecycleCoordinator, config.messageFormat, null,
                boot.proxySettings, vDialogs, boot.messages, proxyFacade,
            )
            authListener = listener
            proxy.eventManager.register(owner, listener)

            val tasks = VelocityAuthTasks(
                owner,
                proxy,
                boot.authService,
                boot.messages,
                config.features,
                boot.proxySettings,
                config.messageFormat,
                vDialogs,
            )
            authTasks = tasks
            proxy.eventManager.register(owner, tasks)
        } catch (exception: Exception) {
            if (exception is IOException || exception is ProxyConfigurationException) {
                log.with("component", "config").critical("pnAuth configuration error: ${exception.message}", exception)
                return
            }
            log.with("component", "startup").critical("pnAuth could not be initialized", exception)
            throw IllegalStateException("pnAuth could not be initialized", exception)
        }

        log.info("pnAuth enabled for Velocity via NetworkProxy architecture.")
    }

    fun onDisconnect(event: DisconnectEvent) {
        dialogs?.clearSession(event.player)
        bootstrap?.lifecycleCoordinator?.quit(event.player.uniqueId)
    }

    override fun close() {
        apiObserver(null)
        authListener?.let { proxy.eventManager.unregisterListener(owner, it) }
        authTasks?.let { proxy.eventManager.unregisterListener(owner, it) }
        bootstrap?.close()
        playerDisplay?.close()
        commandRegistrar?.close()
        authTasks?.close()
        dialogs?.close()
        playerDialogs?.close()
    }

    @Synchronized
    fun reloadConfiguration(): String {
        val candidate = try {
            val candidate = configuration.reload()
            validateServerTargets(candidate)
            val active = bootstrap?.config
            if (active != null && candidate.limbo != active.limbo) {
                return message("config.reload.restart-required", mapOf("section" to "limbo"))
            }
            candidate
        } catch (error: Exception) {
            return message("config.reload.invalid", mapOf("error" to (error.message ?: "ошибка проверки")))
        }
        return try {
            val retainedLimbo = bootstrap?.limbo
            closeForReload()
            onProxyInitialization(retainedLimbo, candidate)
            message("config.reload.success")
        } catch (error: Exception) {
            log.with("component", "reload").error("pnAuth reload failed", error)
            message("config.reload.failed", mapOf("error" to (error.message ?: "неизвестная ошибка")))
        }
    }

    private fun closeForReload() {
        apiObserver(null)
        authListener?.let { proxy.eventManager.unregisterListener(owner, it) }
        authTasks?.let { proxy.eventManager.unregisterListener(owner, it) }
        bootstrap?.closeForReload()
        playerDisplay?.close()
        commandRegistrar?.close()
        authTasks?.close()
        dialogs?.close()
        playerDialogs?.close()
    }

    override fun api(): AuthApi = bootstrap?.authService
        ?: throw IllegalStateException("pnAuth is not enabled")

    override fun kernel(): ExtensionKernel = api()

    override fun platform(): AuthEnvironment? = platform

    override fun proxy(): NetworkProxy? = proxyAdapter

    private fun message(key: String, replacements: Map<String, String> = emptyMap()): String = bootstrap?.messages?.text(key, replacements) ?: key

    private fun validateServerTargets(config: AuthConfig) {
        val errors = ArrayList<String>()
        val settings = config.proxy

        for (target in settings.getEffectiveAuthServers()) {
            val providedByEmbeddedLimbo = settings.serverType(target) == ServerTargetType.LIMBO
            if (!providedByEmbeddedLimbo && proxy.getServer(target).isEmpty) {
                errors += "Auth server '$target' from servers.auth is not registered in velocity.toml. " +
                    "Register it there, remove it from servers.auth, or use the embedded Limbo route '${config.limbo.serverName}'."
            }
        }
        for (target in settings.getEffectiveBackendServers()) {
            if (proxy.getServer(target).isEmpty) {
                errors += "Backend server '$target' from servers.backend is not registered in velocity.toml. " +
                    "Register the lobby/backend server or remove it from servers.backend."
            }
        }
        for ((host, target) in settings.forcedHosts) {
            if (proxy.getServer(target).isEmpty) {
                errors += "Forced host '$host' points to unknown backend server '$target'. Register that server in velocity.toml."
            }
        }

        if (errors.isNotEmpty()) {
            throw ProxyConfigurationException(
                "Invalid server routing configuration:\n" + errors.joinToString("\n") { " - $it" },
            )
        }
    }

    private class ProxyConfigurationException(message: String) : IllegalArgumentException(message)

    companion object {
        fun builder(): Builder = Builder()
    }

    class Builder {
        private var owner: Any? = null
        private var proxy: ProxyServer? = null
        private var dataDirectory: Path? = null

        fun owner(owner: Any): Builder {
            this.owner = owner
            return this
        }

        fun proxy(proxy: ProxyServer): Builder {
            this.proxy = proxy
            return this
        }

        fun dataDirectory(path: Path): Builder {
            this.dataDirectory = path
            return this
        }

        fun build(): PnAuthVelocityRuntime {
            val o = owner ?: throw IllegalStateException("owner must be specified")
            val p = proxy ?: throw IllegalStateException("proxy must be specified")
            val d = dataDirectory ?: throw IllegalStateException("dataDirectory must be specified")
            return PnAuthVelocityRuntime(o, p, d)
        }
    }
}
