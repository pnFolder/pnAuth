package ru.privatenull.pnauth.bungee

import net.md_5.bungee.api.connection.ProxiedPlayer
import net.md_5.bungee.api.event.PlayerDisconnectEvent
import net.md_5.bungee.api.event.PostLoginEvent
import net.md_5.bungee.api.event.ServerConnectedEvent
import net.md_5.bungee.api.plugin.Listener
import net.md_5.bungee.event.EventHandler
import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.command.AuthCommandService
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings
import ru.privatenull.pnauth.config.settings.ProxySettings
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.platform.AuthEnvironment
import ru.privatenull.pnauth.ui.AuthUiCoordinator
import ru.privatenull.pnauth.ui.AuthUiMessages
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class BungeeDialogListener internal constructor(
    private val plugin: PnAuthBungeePlugin,
    private val auth: AuthApi,
    commands: AuthCommandService,
    messages: AuthMessages,
    settings: FeatureSettings,
    processingTitle: ProcessingTitleSettings,
    maxPasswordLength: Int,
    private val proxySettings: ProxySettings,
    private val platform: AuthEnvironment,
) : Listener,
    AutoCloseable {
    private val ui = AuthUiCoordinator(
        auth, commands, messages, settings, processingTitle, maxPasswordLength,
        proxySettings::isAuthServer, platform, AuthUiMessages(messages),
    )
    private val pending = ConcurrentHashMap<UUID, TaskHandle>()

    @EventHandler fun onServerConnected(event: ServerConnectedEvent) {
        schedule(event.player)
    }

    @EventHandler fun onPostLogin(event: PostLoginEvent) {
        schedule(event.player)
    }

    @EventHandler fun onDisconnect(event: PlayerDisconnectEvent) {
        pending.remove(event.player.uniqueId)?.cancel()
        ui.clearSession(event.player.uniqueId)
    }
    fun allowAuthenticationCommand(player: ProxiedPlayer) = ui.allowAuthenticationCommand(player.uniqueId)
    fun requestCaptcha(player: ProxiedPlayer) = ui.requestCaptcha(player.uniqueId)
    private fun schedule(player: ProxiedPlayer) {
        val id = player.uniqueId
        pending.remove(id)?.cancel()
        if (!player.isConnected) return
        pending[id] = platform.tasks.schedule(
            TaskSpec.builder().delay(Duration.ofMillis(50)).interval(Duration.ofMillis(50))
                .action {
                    if (!player.isConnected || auth.status(id) != AuthStatus.NOT_LOADED) {
                        pending.remove(id)?.cancel()
                        if (player.isConnected) ui.show(id, auth.status(id), player.pendingConnection.version)
                    }
                }.build(),
        )
    }
    override fun close() {
        pending.values.forEach { it.cancel() }
        pending.clear()
        ui.close()
    }
}
