package ru.privatenull.pnauth.bungee.request;

import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.PreLoginEvent;
import ru.privatenull.pnauth.bungee.BungeeMessages;
import ru.privatenull.pnauth.flow.request.PreLoginRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;

/** Обёртка над {@link PreLoginEvent} BungeeCord: общая логика видит только {@link PreLoginRequest}. */
@SuppressWarnings("deprecation")
public class BungeePreLoginRequest implements PreLoginRequest {
    private final PreLoginEvent event;
    private final MessageFormat messageFormat;
    private final String username;
    private final String ip;
    private final int onlineFromIp;

    public BungeePreLoginRequest(PreLoginEvent event, ProxyServer proxy, MessageFormat messageFormat) {
        this.event = event;
        this.messageFormat = messageFormat;
        this.username = event.getConnection().getName();
        this.ip = extractIp(event.getConnection().getSocketAddress());
        int count = 0;
        for (ProxiedPlayer player : proxy.getPlayers()) {
            if (extractIp(player.getAddress()).equals(this.ip)) {
                count++;
            }
        }
        this.onlineFromIp = count;
    }

    public static String extractIp(SocketAddress address) {
        if (!(address instanceof InetSocketAddress inetAddress)) {
            return "unknown";
        }
        InetAddress resolved = inetAddress.getAddress();
        return resolved != null ? resolved.getHostAddress() : inetAddress.getHostString();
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
        event.setCancelled(true);
        event.setReason(BungeeMessages.component(message, messageFormat));
    }

    @Override
    public void setOnlineMode(boolean onlineMode) {
        event.getConnection().setOnlineMode(onlineMode);
    }
}
