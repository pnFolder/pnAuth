package ru.privatenull.pnauth.bungee

import net.md_5.bungee.api.event.PlayerDisconnectEvent
import net.md_5.bungee.api.event.ServerConnectedEvent
import net.md_5.bungee.api.plugin.Listener
import net.md_5.bungee.api.plugin.Plugin
import net.md_5.bungee.event.EventHandler
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.config.settings.ProxySettings
import ru.privatenull.pnauth.flow.AuthDeadlines
import ru.privatenull.pnauth.message.AuthMessages

class BungeeAuthTasks internal constructor(
    plugin: Plugin,
    auth: AuthApi,
    messages: AuthMessages,
    settings: FeatureSettings,
    private val proxySettings: ProxySettings,
) : Listener,
    AutoCloseable {
    private val deadlines = AuthDeadlines(auth, messages, settings)

    @EventHandler fun onServerConnected(event: ServerConnectedEvent) {
        if (proxySettings.isAuthServer(event.server.info.name)) {
            deadlines.start(event.player.uniqueId, event.player.pendingConnection.version)
        } else {
            deadlines.cancel(event.player.uniqueId)
        }
    }

    @EventHandler fun onDisconnect(event: PlayerDisconnectEvent) {
        deadlines.cancel(event.player.uniqueId)
    }
    override fun close() = deadlines.close()
}
