package ru.privatenull.pnauth.velocity.request;

import ru.privatenull.pnauth.velocity.VelocityMessages;

import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import ru.privatenull.pnauth.flow.request.ServerRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.UUID;

/** Переход игрока на сервер на Velocity. */
public class VelocityServerRequest implements ServerRequest {
    private final ServerPreConnectEvent event;
    private final ProxyServer proxy;
    private final MessageFormat messageFormat;
    private final UUID uniqueId;
    private final String serverName;

    public VelocityServerRequest(ServerPreConnectEvent event, ProxyServer proxy, MessageFormat messageFormat) {
        this.event = event;
        this.proxy = proxy;
        this.messageFormat = messageFormat;
        this.uniqueId = event.getPlayer().getUniqueId();
        this.serverName = event.getOriginalServer().getServerInfo().getName();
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
        RegisteredServer server = proxy.getServer(serverName).orElse(null);
        if (server == null) {
            return false;
        }
        event.setResult(ServerPreConnectEvent.ServerResult.allowed(server));
        return true;
    }

    @Override
    public void deny(String message) {
        event.setResult(ServerPreConnectEvent.ServerResult.denied());
        event.getPlayer().sendMessage(VelocityMessages.component(message, messageFormat));
    }
}
