package ru.privatenull.pnauth.velocity;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.velocity.dialog.VelocityDialogCoordinator;

class VelocityAuthTasks implements AutoCloseable {
    private final ProxySettings proxySettings;
    private final AuthDeadlines deadlines;

    VelocityAuthTasks(
        Object plugin,
        ProxyServer proxy,
        AuthApi auth,
        AuthMessages messages,
        FeatureSettings settings,
        ProxySettings proxySettings,
        MessageFormat format,
        VelocityDialogCoordinator dialogs
    ) {
        this.proxySettings = proxySettings;
        this.deadlines = new AuthDeadlines(auth, messages, settings);
    }

    @Subscribe
    public void onServerPostConnect(ServerPostConnectEvent event) {
        String current = event.getPlayer().getCurrentServer()
            .map(connection -> connection.getServerInfo().getName())
            .orElse("");
        if (proxySettings.isAuthServer(current)) {
            deadlines.start(event.getPlayer().getUniqueId(), event.getPlayer().getProtocolVersion().getProtocol());
        } else {
            deadlines.cancel(event.getPlayer().getUniqueId());
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        deadlines.cancel(event.getPlayer().getUniqueId());
    }

    @Override
    public void close() {
        deadlines.close();
    }
}
