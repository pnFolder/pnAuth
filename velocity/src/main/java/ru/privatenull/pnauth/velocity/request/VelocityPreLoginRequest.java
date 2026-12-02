package ru.privatenull.pnauth.velocity.request;

import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.flow.request.PreLoginRequest;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.velocity.VelocityMessages;

import java.net.InetAddress;
import java.net.InetSocketAddress;

/** Обёртка над {@link PreLoginEvent} Velocity: общая логика видит только {@link PreLoginRequest}. */
public class VelocityPreLoginRequest implements PreLoginRequest {
    private final PreLoginEvent event;
    private final MessageFormat messageFormat;
    private final String username;
    private final String ip;
    private final int onlineFromIp;

    public VelocityPreLoginRequest(PreLoginEvent event, ProxyServer proxy, MessageFormat messageFormat) {
        this.event = event;
        this.messageFormat = messageFormat;
        this.username = event.getUsername();
        this.ip = extractIp(event.getConnection().getRemoteAddress());
        int count = 0;
        for (Player player : proxy.getAllPlayers()) {
            if (extractIp(player.getRemoteAddress()).equals(this.ip)) {
                count++;
            }
        }
        this.onlineFromIp = count;
    }

    public static String extractIp(InetSocketAddress address) {
        if (address == null) {
            return "unknown";
        }
        InetAddress resolved = address.getAddress();
        return resolved != null ? resolved.getHostAddress() : address.getHostString();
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
    public int getOnlineFromIp() {
        return onlineFromIp;
    }

    @Override
    public void deny(String message) {
        event.setResult(PreLoginEvent.PreLoginComponentResult.denied(VelocityMessages.component(message, messageFormat)));
    }

    @Override
    public void setOnlineMode(boolean onlineMode) {
        event.setResult(
            onlineMode
                ? PreLoginEvent.PreLoginComponentResult.forceOnlineMode()
                : PreLoginEvent.PreLoginComponentResult.forceOfflineMode()
        );
    }
}
