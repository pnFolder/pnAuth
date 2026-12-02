package ru.privatenull.pnauth.bungee

import com.github.retrooper.packetevents.PacketEvents
import net.md_5.bungee.api.ProxyServer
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
import java.io.IOException
import java.nio.file.Path
import java.util.UUID
import java.util.function.Function

/**
 * BungeeCord runtime wiring for pnAuth.
 *
 * Keeps `PnAuthBungeePlugin` minimal: the plugin delegates lifecycle and getters to this class.
 */
class PnAuthBungeeRuntime private constructor(private val plugin: PnAuthBungeePlugin, private val proxyServer: ProxyServer) : PnAuthHandle {
    private lateinit var configuration: PnAuthConfiguration
    private val log get() = requireNotNull(libraryContext).logger
    private var libraryContext: org.pnfolder.pnlibrary.api.plugin.ModuleContext? = null
    fun library(context: org.pnfolder.pnlibrary.api.plugin.ModuleContext): PnAuthBungeeRuntime {
        check(libraryContext == null) { "pnAuth module is already assigned" }
        configuration = PnAuthConfiguration(context.configs, plugin.dataFolder.toPath().resolve("config.yml"), ::validateServerTargets, context.logger)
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
    private var listener: BungeeAuthListener? = null
    private var dialogListener: BungeeDialogListener? = null
    private var authTasks: BungeeAuthTasks? = null
    private var playerDisplay: AuthDisplay? = null
    private var playerDialogs: PacketEventsPlayerDialogs? = null
    private var platform: AuthEnvironment? = null
    private var proxyAdapter: NetworkProxy? = null
    private var dependencyReady: Boolean = false

    fun onLoad(): Boolean {
        try {
            val result = PacketEventsBootstrap.ensure(
                PacketEventsBootstrap.Platform.BUNGEECORD,
                plugin.dataFolder.toPath(),
                plugin.dataFolder.toPath().parent,
            ) { message -> plugin.logger.info(message) }
            if (result == PacketEventsBootstrap.Result.INSTALLED_RESTART_REQUIRED) {
                PacketEventsBootstrap.logRestartNotice(PacketEventsBootstrap.Platform.BUNGEECORD, plugin.logger::warning)
                proxyServer.stop("PacketEvents installed by pnAuth; restart the proxy")
                return false
            }
            dependencyReady = PacketEvents.getAPI() != null && PacketEvents.getAPI().isLoaded
            if (!dependencyReady) {
                throw IllegalStateException("PacketEvents is not loaded; enable auto-install or install it manually")
            }
            return true
        } catch (exception: Exception) {
            throw IllegalStateException("pnAuth could not be initialized", exception)
        }
    }

    fun onEnable(retainedLimbo: LimboServer? = null, acceptedConfig: AuthConfig? = null) {
        if (!dependencyReady) return
        try {
            val dataFolder: Path = plugin.dataFolder.toPath()

            val config = acceptedConfig ?: configuration.load()
            validateServerTargets(config)

            val display = AuthDisplay(PnLibraryProvider.get().audiences, requireNotNull(libraryContext).tasks, false, config.messageFormat)
            playerDisplay = display

            val dialogs = PacketEventsPlayerDialogs(
                Function { uniqueId: UUID -> proxyServer.getPlayer(uniqueId) },
                log.with("component", "dialog-transport"),
            )
            playerDialogs = dialogs

            val bungeePlatform =
                AuthEnvironment(PnLibraryProvider.get().audiences, requireNotNull(libraryContext), dialogs, display, PnLibraryProvider.get().proxy, "")
            platform = bungeePlatform

            val proxyFacade = requireNotNull(PnLibraryProvider.get().proxy) { "pnLibrary proxy API is unavailable" }
            proxyAdapter = proxyFacade

            val bridge = DeferredAuthBridgeAdapter()

            val boot = PnAuthBootstrap.builder()
                .dataFolder(dataFolder)
                .configuration(config)
                .platform(bungeePlatform)
                .display(display)
                .dialogs(dialogs)
                .proxy(proxyFacade)
                .authBridge(bridge)
                .retainedLimbo(retainedLimbo)
                .build()
            bootstrap = boot
            apiObserver(boot.authService)

            bridge.bind(
                ProxyAuthActions(proxyFacade, boot.proxySettings, boot.messages) {
                    proxyServer.getPlayer(it)?.pendingConnection?.virtualHost?.hostString
                },
            )

            val dListener = BungeeDialogListener(
                plugin, boot.authService, boot.commandService, boot.messages, config.features, config.processingTitle,
                config.security.maxPasswordLength, boot.proxySettings, bungeePlatform,
            )
            dialogListener = dListener

            commandRegistrar = AuthCommands(requireNotNull(libraryContext), boot.commandService, boot.messages, plugin::reloadConfiguration)

            val aListener = BungeeAuthListener(
                proxyServer,
                plugin,
                boot.lifecycleCoordinator,
                boot.messages,
                dListener,
                boot.proxySettings,
                proxyFacade,
            )
            listener = aListener

            authTasks = BungeeAuthTasks(plugin, boot.authService, boot.messages, config.features, boot.proxySettings)

            val pluginManager = proxyServer.pluginManager
            pluginManager.registerListener(plugin, listener)
            pluginManager.registerListener(plugin, dialogListener)
            pluginManager.registerListener(plugin, authTasks)

            log.info("pnAuth enabled for BungeeCord via NetworkProxy architecture.")
        } catch (exception: Exception) {
            if (exception is IOException || exception is ProxyConfigurationException) {
                log.with("component", "config").critical("pnAuth configuration error: ${exception.message}", exception)
                return
            }
            log.with("component", "startup").critical("pnAuth could not be initialized", exception)
            throw IllegalStateException("pnAuth could not be initialized", exception)
        }
    }

    override fun close() {
        apiObserver(null)
        if (listener != null) {
            proxyServer.pluginManager.unregisterListener(listener)
        }
        if (dialogListener != null) {
            proxyServer.pluginManager.unregisterListener(dialogListener)
            dialogListener?.close()
        }
        if (authTasks != null) {
            proxyServer.pluginManager.unregisterListener(authTasks)
            authTasks?.close()
        }
        commandRegistrar?.close()
        bootstrap?.close()
        playerDisplay?.close()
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
            onEnable(retainedLimbo, candidate)
            message("config.reload.success")
        } catch (error: Exception) {
            log.with("component", "reload").error("pnAuth reload failed", error)
            message("config.reload.failed", mapOf("error" to (error.message ?: "неизвестная ошибка")))
        }
    }

    private fun closeForReload() {
        apiObserver(null)
        if (listener != null) proxyServer.pluginManager.unregisterListener(listener)
        if (dialogListener != null) {
            proxyServer.pluginManager.unregisterListener(dialogListener)
            dialogListener?.close()
        }
        if (authTasks != null) {
            proxyServer.pluginManager.unregisterListener(authTasks)
            authTasks?.close()
        }
        commandRegistrar?.close()
        bootstrap?.closeForReload()
        playerDisplay?.close()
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
            if (!providedByEmbeddedLimbo && proxyServer.getServerInfo(target) == null) {
                errors += "Auth server '$target' from servers.auth is not registered in BungeeCord config. " +
                    "Register it there, remove it from servers.auth, or use the embedded Limbo route '${config.limbo.serverName}'."
            }
        }
        for (target in settings.getEffectiveBackendServers()) {
            if (proxyServer.getServerInfo(target) == null) {
                errors += "Backend server '$target' from servers.backend is not registered in BungeeCord config. " +
                    "Register the lobby/backend server or remove it from servers.backend."
            }
        }
        for ((host, target) in settings.forcedHosts) {
            if (proxyServer.getServerInfo(target) == null) {
                errors += "Forced host '$host' points to unknown backend server '$target'. Register that server in BungeeCord config."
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
        private var plugin: PnAuthBungeePlugin? = null

        fun plugin(plugin: PnAuthBungeePlugin): Builder {
            this.plugin = plugin
            return this
        }

        fun build(): PnAuthBungeeRuntime {
            val p = plugin ?: throw IllegalStateException("plugin must be specified")
            return PnAuthBungeeRuntime(p, p.proxy)
        }
    }
}
