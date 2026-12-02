package ru.privatenull.pnauth.velocity.request;

import ru.privatenull.pnauth.velocity.VelocityMessages;

import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import ru.privatenull.pnauth.flow.request.KickRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.net.InetSocketAddress;
import java.util.UUID;

/** Игрока выбросило с сервера на Velocity. */
public class VelocityKickRequest implements KickRequest {
    private final KickedFromServerEvent event;
    private final ProxyServer proxy;
    private final MessageFormat messageFormat;
    private final UUID uniqueId;
    private final String serverName;
    private final String virtualHost;

    public VelocityKickRequest(KickedFromServerEvent event, ProxyServer proxy, MessageFormat messageFormat) {
        this.event = event;
        this.proxy = proxy;
        this.messageFormat = messageFormat;
        this.uniqueId = event.getPlayer().getUniqueId();
        this.serverName = event.getServer().getServerInfo().getName();
        this.virtualHost = event.getPlayer().getVirtualHost().map(InetSocketAddress::getHostString).orElse(null);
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
    public String getVirtualHost() {
        return virtualHost;
    }

    @Override
    public boolean redirect(String serverName) {
        RegisteredServer server = proxy.getServer(serverName).orElse(null);
        if (server == null) {
            return false;
        }
        event.setResult(KickedFromServerEvent.RedirectPlayer.create(server));
        return true;
    }

    @Override
    public void disconnect(String fallbackMessage) {
        event.setResult(
            KickedFromServerEvent.DisconnectPlayer.create(
                event.getServerKickReason().orElse(VelocityMessages.component(fallbackMessage, messageFormat))
            )
        );
    }
}
