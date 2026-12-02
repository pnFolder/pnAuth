package ru.privatenull.pnauth.bungee;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.ChatEvent;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.event.PreLoginEvent;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.command.CommandRoots;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.flow.AuthLifecycleCoordinator;
import ru.privatenull.pnauth.flow.PlayerConnection;
import ru.privatenull.pnauth.flow.ProxyEventHandler;
import ru.privatenull.pnauth.message.AuthMessages;

/**
 * Тонкий слушатель событий BungeeCord: создаёт запрос-обёртку и передаёт его {@link ProxyEventHandler}.
 * Капча и диалоги остаются здесь, потому что завязаны на платформенные окна.
 */
@SuppressWarnings("deprecation")
public class BungeeAuthListener implements Listener {
    private final ProxyServer proxy;
    private final Plugin owner;
    private final AuthLifecycleCoordinator lifecycle;
    private final AuthMessages messages;
    private final BungeeDialogListener dialogs;
    private final ProxyEventHandler handler;

    public BungeeAuthListener(
        ProxyServer proxy,
        Plugin owner,
        AuthLifecycleCoordinator lifecycle,
        AuthApi auth,
        AuthMessages messages,
        BungeeDialogListener dialogs,
        ProxySettings proxySettings
    ) {
        this(proxy, owner, lifecycle, auth, messages, dialogs, proxySettings, null);
    }

    public BungeeAuthListener(
        ProxyServer proxy,
        Plugin owner,
        AuthLifecycleCoordinator lifecycle,
        AuthApi auth,
        AuthMessages messages,
        BungeeDialogListener dialogs,
        ProxySettings proxySettings,
        NetworkProxy proxyAdapter
    ) {
        this.proxy = proxy;
        this.owner = owner;
        this.lifecycle = lifecycle;
        this.messages = messages;
        this.dialogs = dialogs;
        this.handler = new ProxyEventHandler(lifecycle, auth, messages, proxySettings, proxyAdapter);
    }

    @EventHandler
    public void onPreLogin(PreLoginEvent event) {
        event.registerIntent(owner);
        lifecycle.preLogin(new BungeePreLoginRequest(event, proxy, messages.format()))
            .whenComplete((ignored, error) -> event.completeIntent(owner));
    }

    @EventHandler
    public void onPostLogin(PostLoginEvent event) {
        ProxiedPlayer player = event.getPlayer();
        handler.join(new PlayerConnection(player.getUniqueId(), player.getName(), BungeeRequests.bungeeIp(player.getAddress())));
    }

    @EventHandler
    public void onDisconnect(PlayerDisconnectEvent event) {
        handler.quit(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onServerConnect(ServerConnectEvent event) {
        handler.serverConnect(new BungeeServerRequest(event, proxy, messages.format()));
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (!(event.getSender() instanceof ProxiedPlayer sender)) {
            return;
        }
        if (event.isCommand() && CommandRoots.isExactRoot(event.getMessage(), "pnauthui")) {
            return;
        }
        if (event.isCommand() && CommandRoots.isPasswordAuthenticationCommand(event.getMessage())
            && !dialogs.allowAuthenticationCommand(sender)) {
            event.setCancelled(true);
            dialogs.requestCaptcha(sender);
            return;
        }
        handler.chat(new BungeeChatRequest(event, sender, messages.format()));
    }
}
