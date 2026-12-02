package ru.privatenull.pnauth.velocity.dialog

import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.command.AuthCommandService
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings
import ru.privatenull.pnauth.config.settings.ProxySettings
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.message.MessageFormat
import ru.privatenull.pnauth.platform.AuthEnvironment
import ru.privatenull.pnauth.ui.AuthUiCoordinator
import ru.privatenull.pnauth.ui.AuthUiMessages

class VelocityDialogCoordinator(
    owner: Any,
    proxy: ProxyServer,
    auth: AuthApi,
    commands: AuthCommandService,
    messages: AuthMessages,
    features: FeatureSettings,
    processingTitle: ProcessingTitleSettings,
    format: MessageFormat,
    maxPasswordLength: Int,
    proxySettings: ProxySettings,
    platform: AuthEnvironment,
) : AutoCloseable {
    private val ui = AuthUiCoordinator(
        auth, commands, messages, features, processingTitle, maxPasswordLength,
        proxySettings::isAuthServer, platform, AuthUiMessages(messages),
    )
    fun show(player: Player, status: AuthStatus): Boolean = ui.show(player.uniqueId, status, player.protocolVersion.protocol)
    fun clear(player: Player) = ui.clear(player.uniqueId)
    fun clearSession(player: Player) = ui.clearSession(player.uniqueId)
    fun available() = true
    fun allowAuthenticationCommand(player: Player) = ui.allowAuthenticationCommand(player.uniqueId)
    fun requestCaptcha(player: Player) = ui.requestCaptcha(player.uniqueId)
    override fun close() = ui.close()
}
