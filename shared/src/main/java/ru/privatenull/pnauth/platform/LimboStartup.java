package ru.privatenull.pnauth.platform;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Supplier;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.LimboServerRegistry;

/** Встроенный Limbo: запуск и маршрут к нему на прокси. */
final class LimboStartup {
    private LimboStartup() {
    }

    static LimboServer start(AuthConfig config, Path dataFolder, NetworkProxy proxyAdapter, LimboServer retainedLimbo,
                             List<LimboServerProvider> limboProviders, Supplier<ScheduledExecutorService> background,
                             StartupResources resources, PnLogger logger) {
        ProxySettings proxySettings = config.proxy();
        LimboServerRegistry limboRegistry = new LimboServerRegistry();
        for (LimboServerProvider provider : limboProviders) {
            limboRegistry.register(provider);
        }

        LimboServer limboServer = retainedLimbo;
        if (config.limbo().enabled()) {
            try {
                LimboServer created = limboServer;
                if (created == null) {
                    created = limboRegistry.create(
                        config.limbo().provider(),
                        new LimboServerContext(dataFolder, config.limbo(), background.get())
                    );
                    limboServer = created;
                    resources.own(created);
                    created.start();
                }

                NetworkProxy network = proxyAdapter;
                if (network != null) {
                    InetSocketAddress address = new InetSocketAddress(created.host(), created.port());
                    NetworkServer existing = network.server(config.limbo().serverName());
                    if (existing != null && retainedLimbo != null) {
                        if (!Objects.equals(existing.getAddress(), address)) {
                            throw new IllegalStateException("Retained limbo route has a different address");
                        }
                    } else {
                        NetworkServer route = network.addServer(config.limbo().serverName(), address);
                        resources.own(() -> network.removeServer(route));
                    }
                }

                logger.info(
                    "Embedded Limbo route '" + config.limbo().serverName()
                        + "' active at " + created.host() + ":" + created.port() + "."
                );
                if (!proxySettings.isAuthServer(config.limbo().serverName())) {
                    logger.warning(
                        "Embedded Limbo '" + config.limbo().serverName() + "' is enabled but is not listed in servers.auth. "
                            + "It will stay available as a route but pnAuth will use the configured ordinary auth servers instead."
                    );
                }
            } catch (Exception exception) {
                throw new IllegalStateException("Встроенный Limbo (" + config.limbo().provider() + ") не запустился: " + exception.getMessage(), exception);
            }
        }
        return limboServer;
    }
}
