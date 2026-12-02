package ru.privatenull.pnauth.flow

import net.kyori.adventure.title.Title
import org.pnfolder.pnlibrary.api.network.NetworkProxy
import ru.privatenull.pnauth.command.AuthPlatformBridge
import ru.privatenull.pnauth.config.settings.ProxySettings
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.message.MessageComponents
import ru.privatenull.pnauth.routing.ServerBalancerFactory
import java.util.UUID

/** Authentication transitions use the library's network, independently of the native proxy. */
class ProxyAuthActions(
    private val proxy: NetworkProxy,
    private val settings: ProxySettings,
    private val messages: AuthMessages,
    private val virtualHost: (UUID) -> String?,
) : AuthPlatformBridge {
    override fun authenticated(uniqueId: UUID) = authenticated(uniqueId, false)
    override fun authenticated(username: String) {
        proxy.player(username)?.let { authenticated(it.uniqueId) }
    }
    override fun authenticated(uniqueId: UUID, isRegistration: Boolean) {
        val player = proxy.player(uniqueId) ?: return
        val type = if (isRegistration) "register" else "login"
        player.showTitle(Title.title(component("title.$type.success"), component("subtitle.$type.success")))
        if (!settings.hasBackendServer()) return
        val forced = virtualHost(uniqueId)?.lowercase()?.let { settings.forcedHosts[it] }
        val targets = forced?.let { listOf(it) } ?: settings.getEffectiveBackendServers()
        val selected = ServerBalancerFactory.create(settings.balancerMode, settings.maxPlayersPerServer, settings.serverLimits)
            .selectServer(targets, proxy).orElse(settings.backendServer)
        val target = proxy.server(selected)
        if (target == null) {
            player.disconnect(component("access.backend_missing"))
            return
        }
        player.connect(target).thenAccept { result ->
            if (!result.isOnTarget && proxy.player(uniqueId) != null) player.disconnect(component("access.backend_missing"))
        }
    }
    override fun loggedOut(uniqueId: UUID) {
        proxy.player(uniqueId)?.disconnect(component("logout.disconnect"))
    }
    override fun accountDeleted(uniqueId: UUID) {
        proxy.player(uniqueId)?.disconnect(component("unregister.disconnect"))
    }
    override fun accountDeleted(username: String) {
        proxy.player(username)?.disconnect(component("unregister.disconnect"))
    }
    override fun broadcast(message: String) {
        proxy.sendMessage(MessageComponents.deserialize(messages.text("broadcast.message", mapOf("message" to message)), messages.format))
    }
    private fun component(key: String) = MessageComponents.deserialize(messages.text(key), messages.format)
}
