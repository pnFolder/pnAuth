package ru.privatenull.pnauth.limbo;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Все встроенные Limbo одним объектом: основной (если включён) и дополнительные.
 * Как {@link LimboServer} ведёт себя первый из них; остальное — через {@link #entries()}.
 */
public final class LimboServers implements LimboServer {
    private final Map<String, LimboServer> entries;

    public LimboServers(Map<String, LimboServer> entries) {
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("Нужен хотя бы один Limbo");
        }
        this.entries = new LinkedHashMap<>(entries);
    }

    /** Имя на прокси → сервер, в порядке запуска. */
    public Map<String, LimboServer> entries() {
        return java.util.Collections.unmodifiableMap(entries);
    }

    private LimboServer first() {
        return entries.values().iterator().next();
    }

    @Override
    public String id() {
        return first().id();
    }

    @Override
    public String host() {
        return first().host();
    }

    @Override
    public int port() {
        return first().port();
    }

    @Override
    public LimboServerState state() {
        return first().state();
    }

    @Override
    public void start() {
        entries.values().forEach(LimboServer::start);
    }

    @Override
    public void stop() {
        RuntimeException failure = null;
        for (LimboServer server : entries.values()) {
            try {
                server.stop();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }
}
