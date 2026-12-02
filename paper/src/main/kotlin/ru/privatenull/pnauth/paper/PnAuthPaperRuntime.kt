package ru.privatenull.pnauth.paper

import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.api.ExtensionKernel
import ru.privatenull.pnauth.api.PnAuthHandle
import ru.privatenull.pnauth.command.AuthCommands
import ru.privatenull.pnauth.config.AuthConfig
import ru.privatenull.pnauth.config.PnAuthConfiguration
import ru.privatenull.pnauth.config.settings.PaperSettings
import ru.privatenull.pnauth.display.AuthDisplay
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.platform.AuthEnvironment
import ru.privatenull.pnauth.platform.PnAuthBootstrap
import ru.privatenull.pnauth.platform.adapter.DeferredAuthBridgeAdapter
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs
import ru.privatenull.pnauth.ui.AuthUiCoordinator
import ru.privatenull.pnauth.ui.AuthUiMessages
import java.nio.file.Path
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Function

/**
 * Paper/Folia runtime wiring for pnAuth.
 *
 * Uses the shared `PnAuthBootstrap` builder to keep initialization consistent across platforms.
 */
class PnAuthPaperRuntime private constructor(private val plugin: JavaPlugin) :
    PnAuthHandle,
    Listener {
    private lateinit var configuration: PnAuthConfiguration
    private val log get() = requireNotNull(libraryContext).logger
    private var libraryContext: org.pnfolder.pnlibrary.api.plugin.ModuleContext? = null
    fun library(context: org.pnfolder.pnlibrary.api.plugin.ModuleContext): PnAuthPaperRuntime {
        check(libraryContext == null) { "pnAuth module is already assigned" }
        configuration = PnAuthConfiguration(context.configs, plugin.dataFolder.toPath().resolve("config.yml"), logger = context.logger)
        libraryContext = context
        return this
    }

    private var apiObserver: (AuthApi?) -> Unit = {}

    fun observeApi(observer: (AuthApi?) -> Unit) {
        apiObserver = observer
        observer(bootstrap?.authService)
    }

    private var bootstrap: PnAuthBootstrap? = null
    private var display: AuthDisplay? = null
    private var platform: AuthEnvironment? = null
    private var dialogs: PacketEventsPlayerDialogs? = null
    private var paperSettings: PaperSettings? = null
    private var accessListener: PaperAccessListener? = null
    private var uiCoordinator: AuthUiCoordinator? = null
    private var commandRegistration: AutoCloseable? = null
    private var runtimeMessages: AuthMessages? = null
    private val originalLocations = ConcurrentHashMap<UUID, Location>()

    fun onEnable(acceptedConfig: AuthConfig? = null) {
        try {
            val dataFolder: Path = plugin.dataFolder.toPath()

            val config = acceptedConfig ?: configuration.load()
            paperSettings = config.paper

            val paperDisplay =
                AuthDisplay(PnLibraryProvider.get().audiences, requireNotNull(libraryContext).tasks, true, config.messageFormat) { plugin.server.getPlayer(it) }
            display = paperDisplay
            val paperDialogs = PacketEventsPlayerDialogs(
                Function { uniqueId: UUID -> plugin.server.getPlayer(uniqueId) },
                log.with("component", "dialog-transport"),
            )
            dialogs = paperDialogs
            val paperPlatform =
                AuthEnvironment(PnLibraryProvider.get().audiences, requireNotNull(libraryContext), paperDialogs, paperDisplay, null, plugin.server.name) {
                    plugin.server.getPlayer(it)
                }
            platform = paperPlatform

            val messages = AuthMessages.load(
                dataFolder.resolve("messages"),
                config.locale,
                config.messageFormat,
            )

            // Paper side-effects requested by shared authentication events
            val actions = PaperAuthActions(plugin, messages, requireNotNull(libraryContext), ::teleportAfterAuthentication)
            val bridge = DeferredAuthBridgeAdapter().apply { bind(actions) }

            val boot = PnAuthBootstrap.builder()
                .dataFolder(dataFolder)
                .configuration(config)
                .platform(paperPlatform)
                .display(paperDisplay)
                .dialogs(paperDialogs)
                .authBridge(bridge)
                .build()
            bootstrap = boot
            apiObserver(boot.authService)
            runtimeMessages = boot.messages

            // Commands
            commandRegistration = AuthCommands(requireNotNull(libraryContext), boot.commandService, boot.messages, ::reloadConfiguration)
            val ui = AuthUiCoordinator(
                boot.authService,
                boot.commandService,
                boot.messages,
                config.features,
                config.processingTitle,
                config.security.maxPasswordLength,
                { it.equals(plugin.server.name, ignoreCase = true) },
                paperPlatform,
                AuthUiMessages(boot.messages),
            )
            uiCoordinator = ui

            // Listeners
            plugin.server.pluginManager.registerEvents(this, plugin)
            val access = PaperAccessListener(boot.authService, config.paper)
            accessListener = access
            plugin.server.pluginManager.registerEvents(access, plugin)

            log.info("pnAuth enabled for Paper/Folia.")
        } catch (exception: Exception) {
            log.with("component", "startup").critical("pnAuth could not be initialized", exception)
            throw IllegalStateException("pnAuth could not be initialized", exception)
        }
    }

    override fun close() {
        apiObserver(null)
        HandlerList.unregisterAll(this)
        accessListener?.let(HandlerList::unregisterAll)
        originalLocations.clear()
        uiCoordinator?.close()
        commandRegistration?.close()
        display?.close()
        dialogs?.close()
        bootstrap?.close()
        uiCoordinator = null
        commandRegistration = null
        bootstrap = null
        display = null
        dialogs = null
        platform = null
        runtimeMessages = null
    }

    @Synchronized
    fun reloadConfiguration(): String {
        val messagesBeforeReload = runtimeMessages

        val candidate = try {
            configuration.reload()
        } catch (error: Exception) {
            return messagesBeforeReload?.text(
                "config.reload.invalid",
                mapOf("error" to (error.message ?: "ошибка проверки")),
            ) ?: "Конфигурация pnAuth не перезагружена."
        }
        return try {
            close()
            onEnable(candidate)
            requireNotNull(runtimeMessages).text("config.reload.success")
        } catch (error: Exception) {
            log.with("component", "reload").error("pnAuth reload failed", error)
            (runtimeMessages ?: messagesBeforeReload)?.text(
                "config.reload.failed",
                mapOf("error" to (error.message ?: "неизвестная ошибка")),
            ) ?: "Не удалось применить конфигурацию pnAuth."
        }
    }

    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        originalLocations[player.uniqueId] = player.location.clone()
        val ip = player.address?.address?.hostAddress
        val coordinator = uiCoordinator
        val renderer = AuthUiMessages(requireNotNull(bootstrap).messages)
        bootstrap?.authService?.onJoin(player.uniqueId, player.name, ip)?.whenComplete { status, error ->
            if (error != null || status == null || !player.isConnected) return@whenComplete
            schedule(player) {
                if (!player.isConnected || uiCoordinator !== coordinator) return@schedule
                val shown = coordinator?.show(player.uniqueId, status, player.protocolVersion) == true
                if (!shown && status != AuthStatus.AUTHENTICATED) {
                    player.sendMessage(renderer.renderText(requireNotNull(bootstrap).messages.prompt(status)))
                }
            }
        }
        tryTeleport(player)
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        originalLocations.remove(event.player.uniqueId)
        uiCoordinator?.clearSession(event.player.uniqueId)
        bootstrap?.authService?.onQuit(event.player.uniqueId)
    }

    override fun api(): AuthApi = bootstrap?.authService
        ?: throw IllegalStateException("pnAuth is not enabled")

    override fun kernel(): ExtensionKernel = api()

    override fun platform(): AuthEnvironment? = platform

    override fun proxy(): NetworkProxy? = null

    private fun schedule(player: Player, delay: Duration = Duration.ZERO, action: () -> Unit) {
        requireNotNull(libraryContext).tasks.schedule(
            org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec.builder()
                .execution(org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution.entity(player)).delay(delay)
                .action { action() }.build(),
        )
    }

    private fun tryTeleport(player: Player) {
        val settings = paperSettings
        if (settings == null || !settings.teleportEnabled) return
        val world = plugin.server.getWorld(settings.world)
        if (world == null) {
            log.warning("Paper authentication world is not loaded: " + settings.world)
            return
        }
        val target = Location(
            world,
            settings.x,
            settings.y,
            settings.z,
            settings.yaw,
            settings.pitch,
        )
        schedule(player) { player.teleportAsync(target) }
    }

    private fun teleportAfterAuthentication(playerId: UUID) {
        val player = plugin.server.getPlayer(playerId) ?: return
        val settings = paperSettings ?: return
        val target = when (settings.successDestination) {
            PaperSettings.SuccessDestination.ORIGINAL -> originalLocations.remove(playerId)

            PaperSettings.SuccessDestination.SPAWN -> plugin.server.getWorld(settings.successWorld)?.spawnLocation

            PaperSettings.SuccessDestination.CUSTOM -> plugin.server.getWorld(settings.successWorld)?.let { world ->
                Location(
                    world,
                    settings.successX,
                    settings.successY,
                    settings.successZ,
                    settings.successYaw,
                    settings.successPitch,
                )
            }

            PaperSettings.SuccessDestination.NONE -> null
        }
        if (settings.successDestination != PaperSettings.SuccessDestination.ORIGINAL) {
            originalLocations.remove(playerId)
        }
        if (target == null) {
            if (settings.successDestination != PaperSettings.SuccessDestination.NONE) {
                log.warning("Paper success teleport destination is unavailable for ${player.name}.")
            }
            return
        }
        val ticks = ((settings.successDelayMillis + 49L) / 50L).coerceAtLeast(1L)
        schedule(player, Duration.ofMillis(ticks * 50)) { player.teleportAsync(target) }
    }

    companion object {
        fun builder(): Builder = Builder()
    }

    class Builder {
        private var plugin: JavaPlugin? = null

        fun plugin(plugin: JavaPlugin): Builder {
            this.plugin = plugin
            return this
        }

        fun build(): PnAuthPaperRuntime {
            val p = plugin ?: throw IllegalStateException("plugin must be specified")
            return PnAuthPaperRuntime(p)
        }
    }
}
