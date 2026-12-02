package ru.privatenull.pnauth.bungee;

import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.ServerConnectedEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.message.AuthMessages;

public class BungeeAuthTasks implements Listener, AutoCloseable {
    private final ProxySettings proxySettings;
    private final AuthDeadlines deadlines;

    BungeeAuthTasks(
        Plugin plugin,
        AuthApi auth,
        AuthMessages messages,
        FeatureSettings settings,
        ProxySettings proxySettings
    ) {
        this.proxySettings = proxySettings;
        this.deadlines = new AuthDeadlines(auth, messages, settings);
    }

    @EventHandler
    public void onServerConnected(ServerConnectedEvent event) {
        if (proxySettings.isAuthServer(event.getServer().getInfo().getName())) {
            deadlines.start(event.getPlayer().getUniqueId(), event.getPlayer().getPendingConnection().getVersion());
        } else {
            deadlines.cancel(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onDisconnect(PlayerDisconnectEvent event) {
        deadlines.cancel(event.getPlayer().getUniqueId());
    }

    @Override
    public void close() {
        deadlines.close();
    }
}
