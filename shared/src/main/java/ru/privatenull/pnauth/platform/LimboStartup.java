package ru.privatenull.pnauth.platform;

import ru.privatenull.pnauth.config.Config;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Supplier;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.limbo.LimboDownloads;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.LimboServerRegistry;
import ru.privatenull.pnauth.limbo.LimboServers;
import ru.privatenull.pnauth.limbo.paper.PaperLimboProvider;

/** Встроенные Limbo: запуск основного и дополнительных и маршруты к ним на прокси. */
final class LimboStartup {
    private LimboStartup() {
    }

    /** @return все запущенные Limbo одним объектом {@link LimboServers}; {@code null}, если ни один не включён */
    static LimboServer start(AuthConfig config, Path dataFolder, NetworkProxy proxyAdapter, LimboServer retainedLimbo,
                             List<LimboServerProvider> limboProviders, Supplier<ScheduledExecutorService> background,
                             StartupResources resources, PnLogger logger) {
        LimboServerRegistry limboRegistry = new LimboServerRegistry();
        for (LimboServerProvider provider : limboProviders) {
            limboRegistry.register(provider);
        }

        Map<String, LimboFile> wanted = Config.LIMBO.enabledServers();
        if (wanted.isEmpty()) {
            return null;
        }
        if (proxyAdapter == null) {
            // Без прокси перевести игрока в Limbo нечем: он входит прямо на этом сервере.
            logger.info("Это сервер без прокси: встроенный Limbo не нужен и не запускается.");
            return null;
        }
        Map<String, LimboServer> retained = retainedLimbo instanceof LimboServers group
            ? group.entries() : Map.of();
        // С какими настройками эти серверы запущены: сравниваем, чтобы при /auth reload перезапустить только изменённый.
        Map<String, LimboFile> retainedSettings = retainedLimbo instanceof LimboServers group
            ? group.settings() : Map.of();
        LimboDownloads.clear();
        Map<String, LimboServer> servers = new LinkedHashMap<>();
        String current = null;
        try {
            for (Map.Entry<String, LimboFile> entry : wanted.entrySet()) {
                current = entry.getKey();
                String name = current;
                LimboFile settings = entry.getValue();
                boolean main = name.equals(Config.LIMBO.SERVER_NAME);
                LimboServer created = retained.get(name);
                LimboFile previous = retainedSettings.get(name);
                // Тот же сервер уже работает и его настройки не менялись — оставляем как есть (игроков не трогаем).
                boolean reused = created != null && previous != null && previous.sameAs(settings);
                // Поменялись только правила лобби: агент перечитывает файл сам, сервер и игроков не трогаем.
                if (created != null && !reused && previous != null && previous.sameApartFromRules(settings)
                    && "paper".equalsIgnoreCase(settings.PROVIDER)) {
                    try {
                        PaperLimboProvider.refreshRules(
                            new LimboServerContext(dataFolder, settings, background.get(), main ? "" : name));
                        logger.info("Правила лобби '" + name + "' обновлены без перезапуска.");
                        reused = true;
                    } catch (IOException failed) {
                        logger.warning("Не удалось обновить правила лобби '" + name + "', перезапускаю: " + failed.getMessage());
                    }
                }
                if (created != null && !reused) {
                    // Настройки изменились при reload — перезапускаем только этот Limbo, не весь прокси.
                    logger.info("Embedded Limbo '" + name + "' settings changed on reload — restarting just this server.");
                    try {
                        created.close();
                    } catch (RuntimeException error) {
                        logger.warning("Embedded Limbo '" + name + "' did not stop cleanly before restart: " + error.getMessage());
                    }
                    if (proxyAdapter != null) {
                        NetworkServer old = proxyAdapter.server(name);
                        if (old != null) {
                            proxyAdapter.removeServer(old);
                        }
                    }
                    created = null;
                }
                if (created == null) {
                    created = limboRegistry.create(settings.PROVIDER,
                        new LimboServerContext(dataFolder, settings, background.get(), main ? "" : name));
                    resources.own(created);
                    try {
                        created.start();
                    } catch (Exception failed) {
                        var download = LimboDownloads.find(failed);
                        if (download.isEmpty()) {
                            throw failed;
                        }
                        // Нет файла — не повод ронять прокси: подскажем, что делать, в конце запуска.
                        LimboDownloads.failed(download.get());
                        continue;
                    }
                }
                servers.put(name, created);

                NetworkProxy network = proxyAdapter;
                if (network != null) {
                    InetSocketAddress address = new InetSocketAddress(created.host(), created.port());
                    NetworkServer existing = network.server(name);
                    if (existing != null && reused) {
                        if (!Objects.equals(existing.getAddress(), address)) {
                            throw new IllegalStateException("Retained limbo route has a different address");
                        }
                    } else {
                        NetworkServer route = network.addServer(name, address);
                        resources.own(() -> network.removeServer(route));
                    }
                }

                logger.info("Embedded Limbo route '" + name + "' active at " + created.host() + ":" + created.port() + ".");
                if (!Config.SERVERS.isAuthServer(name)) {
                    logger.warning(
                        "Embedded Limbo '" + name + "' is enabled but is not listed in servers.auth. "
                            + "It will stay available as a route but pnAuth will use the configured ordinary auth servers instead."
                    );
                }
            }
        } catch (Exception exception) {
            String provider = current != null && wanted.get(current) != null ? wanted.get(current).PROVIDER : Config.LIMBO.PROVIDER;
            throw new IllegalStateException("Встроенный Limbo '" + current + "' (" + provider + ") не запустился: "
                + exception.getMessage(), exception);
        }
        return servers.isEmpty() ? null : new LimboServers(servers, wanted);
    }
}
