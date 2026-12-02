package ru.privatenull.pnauth.velocity.dialog;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.ui.AuthUiCoordinator;
import ru.privatenull.pnauth.ui.AuthUiMessages;

public class VelocityDialogCoordinator implements AutoCloseable {
    private final AuthUiCoordinator ui;

    public VelocityDialogCoordinator(
        Object owner,
        ProxyServer proxy,
        AuthApi auth,
        AuthCommandService commands,
        AuthMessages messages,
        FeatureSettings features,
        ProcessingTitleSettings processingTitle,
        MessageFormat format,
        int maxPasswordLength,
        ProxySettings proxySettings,
        AuthEnvironment platform
    ) {
        this.ui = new AuthUiCoordinator(
            auth,
            commands,
            messages,
            features,
            processingTitle,
            maxPasswordLength,
            proxySettings::isAuthServer,
            platform,
            new AuthUiMessages(messages)
        );
    }

    public boolean show(Player player, AuthStatus status) {
        return ui.show(player.getUniqueId(), status, player.getProtocolVersion().getProtocol());
    }

    public void clear(Player player) {
        ui.clear(player.getUniqueId());
    }

    public void clearSession(Player player) {
        ui.clearSession(player.getUniqueId());
    }

    public boolean available() {
        return true;
    }

    public boolean allowAuthenticationCommand(Player player) {
        return ui.allowAuthenticationCommand(player.getUniqueId());
    }

    public void requestCaptcha(Player player) {
        ui.requestCaptcha(player.getUniqueId());
    }

    @Override
    public void close() {
        ui.close();
    }
}
