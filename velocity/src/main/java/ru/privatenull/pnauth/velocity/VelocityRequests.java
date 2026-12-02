package ru.privatenull.pnauth.velocity;

import java.net.InetAddress;
import java.net.InetSocketAddress;

public final class VelocityRequests {
    private VelocityRequests() {
    }

    public static String velocityIp(InetSocketAddress address) {
        if (address == null) {
            return "unknown";
        }
        InetAddress resolved = address.getAddress();
        return resolved != null ? resolved.getHostAddress() : address.getHostString();
    }
}
