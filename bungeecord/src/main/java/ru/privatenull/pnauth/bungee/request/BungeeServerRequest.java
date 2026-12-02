package ru.privatenull.pnauth.bungee.request;

import ru.privatenull.pnauth.bungee.BungeeMessages;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.event.ServerConnectEvent;
import ru.privatenull.pnauth.flow.request.ServerRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.UUID;

/** Переход игрока на сервер на BungeeCord. */
@SuppressWarnings("deprecation")
public class BungeeServerRequest implements ServerRequest {
    private final ServerConnectEvent event;
    private final ProxyServer proxy;
    private final MessageFormat messageFormat;
    private final UUID uniqueId;
    private final String serverName;

    public BungeeServerRequest(ServerConnectEvent event, ProxyServer proxy, MessageFormat messageFormat) {
        this.event = event;
        this.proxy = proxy;
        this.messageFormat = messageFormat;
        this.uniqueId = event.getPlayer().getUniqueId();
        this.serverName = event.getTarget().getName();
    }

    @Override
    public UUID getUniqueId() {
        return uniqueId;
    }

    @Override
    public String getServerName() {
        return serverName;
    }

    @Override
    public boolean redirect(String serverName) {
        ServerInfo info = proxy.getServerInfo(serverName);
        if (info == null) {
            return false;
        }
        event.setTarget(info);
        return true;
    }

    @Override
    public void deny(String message) {
        event.setCancelled(true);
        event.getPlayer().sendMessage(BungeeMessages.components(message, messageFormat));
    }
}
