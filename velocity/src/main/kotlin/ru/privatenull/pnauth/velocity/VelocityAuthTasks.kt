package ru.privatenull.pnauth.velocity

import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.player.ServerPostConnectEvent
import com.velocitypowered.api.proxy.ProxyServer
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.config.settings.ProxySettings
import ru.privatenull.pnauth.flow.AuthDeadlines
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.message.MessageFormat
import ru.privatenull.pnauth.velocity.dialog.VelocityDialogCoordinator

internal class VelocityAuthTasks(
    plugin: Any,
    proxy: ProxyServer,
    auth: AuthApi,
    messages: AuthMessages,
    settings: FeatureSettings,
    private val proxySettings: ProxySettings,
    format: MessageFormat,
    dialogs: VelocityDialogCoordinator?,
) : AutoCloseable {

    private val deadlines = AuthDeadlines(auth, messages, settings)

    @Subscribe
    fun onServerPostConnect(event: ServerPostConnectEvent) {
        if (proxySettings.isAuthServer(event.player.currentServer.map { it.serverInfo.name }.orElse(""))) {
            deadlines.start(event.player.uniqueId, event.player.protocolVersion.protocol)
        } else {
            deadlines.cancel(event.player.uniqueId)
        }
    }

    @Subscribe
    fun onDisconnect(event: DisconnectEvent) {
        deadlines.cancel(event.player.uniqueId)
    }

    override fun close() = deadlines.close()
}
