package ru.privatenull.pnauth.paper

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.plugin.Plugin
import ru.privatenull.pnauth.command.AuthPlatformBridge
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.message.MessageComponents
import java.util.UUID

/** Paper/Folia side effects requested by shared authentication events. */
internal class PaperAuthActions(
    private val plugin: Plugin,
    private val messages: AuthMessages,
    private val module: org.pnfolder.pnlibrary.api.plugin.ModuleContext,
    private val onAuthenticated: (UUID) -> Unit,
) : AuthPlatformBridge {

    override fun authenticated(uniqueId: UUID) = onAuthenticated(uniqueId)
    override fun authenticated(username: String) {
        Bukkit.getPlayerExact(username)?.uniqueId?.let(onAuthenticated)
    }

    override fun loggedOut(uniqueId: UUID) {
        disconnect(uniqueId, messages.text("logout.disconnect"))
    }

    override fun accountDeleted(uniqueId: UUID) {
        disconnect(uniqueId, messages.text("unregister.disconnect"))
    }

    override fun accountDeleted(username: String) {
        Bukkit.getPlayerExact(username)?.let { player ->
            schedule(player) { player.kick(component(messages.text("unregister.disconnect"))) }
        }
    }
    override fun broadcast(message: String) {
        val rendered = messages.text("broadcast.message", mapOf("message" to message))
        Bukkit.getOnlinePlayers().forEach { player -> schedule(player) { player.sendMessage(component(rendered)) } }
    }
    private fun disconnect(uniqueId: UUID, reason: String) {
        Bukkit.getPlayer(uniqueId)?.let { player -> schedule(player) { player.kick(component(reason)) } }
    }
    private fun schedule(player: org.bukkit.entity.Player, action: () -> Unit) {
        module.tasks.schedule(
            org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec.builder()
                .execution(org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution.entity(player)).action { action() }.build(),
        )
    }
    private fun component(value: String): Component = MessageComponents.deserialize(value, messages.format)
}
