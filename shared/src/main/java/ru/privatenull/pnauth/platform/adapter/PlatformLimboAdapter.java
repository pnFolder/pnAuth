package ru.privatenull.pnauth.platform.adapter;

import ru.privatenull.pnauth.limbo.LimboServer;

/** Standardized multi-platform adapter for embedded PicoLimbo authentication routes. */
public interface PlatformLimboAdapter extends AutoCloseable {
    boolean isEnabled();

    LimboServer limboServer();

    void registerRoute(String serverName, String host, int port);

    void unregisterRoute(String serverName);
}
