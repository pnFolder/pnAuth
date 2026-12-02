package ru.privatenull.pnauth.velocity.request;

import ru.privatenull.pnauth.velocity.VelocityMessages;

import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.flow.request.InitialServerRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.net.InetSocketAddress;
import java.util.UUID;

/** Выбор стартового сервера при входе на Velocity. */
public class VelocityInitialServerRequest implements InitialServerRequest {
    private final PlayerChooseInitialServerEvent event;
    private final ProxyServer proxy;
    private final MessageFormat messageFormat;
    private final UUID uniqueId;
    private final String username;
    private final String ip;
    private final String virtualHost;

    public VelocityInitialServerRequest(
        PlayerChooseInitialServerEvent event,
        ProxyServer proxy,
        MessageFormat messageFormat
    ) {
        this.event = event;
        this.proxy = proxy;
        this.messageFormat = messageFormat;
        this.uniqueId = event.getPlayer().getUniqueId();
        this.username = event.getPlayer().getUsername();
        this.ip = VelocityPreLoginRequest.extractIp(event.getPlayer().getRemoteAddress());
        this.virtualHost = event.getPlayer().getVirtualHost().map(InetSocketAddress::getHostString).orElse(null);
    }

    @Override
    public UUID getUniqueId() {
        return uniqueId;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getIp() {
        return ip;
    }

    @Override
    public String getVirtualHost() {
        return virtualHost;
    }

    @Override
    public void useServer(String serverName) {
        event.setInitialServer(serverName != null ? proxy.getServer(serverName).orElse(null) : null);
    }

    @Override
    public void disconnect(String message) {
        event.getPlayer().disconnect(VelocityMessages.component(message, messageFormat));
    }
}
