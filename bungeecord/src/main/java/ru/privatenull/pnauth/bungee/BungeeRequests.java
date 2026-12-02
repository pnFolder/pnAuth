package ru.privatenull.pnauth.bungee;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;

public final class BungeeRequests {
    private BungeeRequests() {
    }

    public static String bungeeIp(SocketAddress address) {
        if (!(address instanceof InetSocketAddress inetAddress)) {
            return "unknown";
        }
        InetAddress resolved = inetAddress.getAddress();
        return resolved != null ? resolved.getHostAddress() : inetAddress.getHostString();
    }
}
