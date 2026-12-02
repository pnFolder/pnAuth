package ru.privatenull.pnauth.velocity;

import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.flow.PreLoginRequest;
import ru.privatenull.pnauth.message.MessageFormat;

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
        this.ip = VelocityRequests.velocityIp(event.getConnection().getRemoteAddress());
        int count = 0;
        for (Player player : proxy.getAllPlayers()) {
            if (VelocityRequests.velocityIp(player.getRemoteAddress()).equals(this.ip)) {
                count++;
            }
        }
        this.onlineFromIp = count;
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
