package ru.privatenull.pnauth.hub;

import ru.privatenull.pnauth.hub.addon.HubAddonManager;
import ru.privatenull.pnauth.hub.bot.HubBots;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;

import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import ru.privatenull.pnauth.hub.config.HubProxyFiles;

public final class PnAuthHub {
    private PnAuthHub() {
    }

    public static void main(String[] args) throws Exception {
        // Встроенный HTTP-сервер JDK по умолчанию не обрывает медленные соединения: без этого несколько
        // «висящих» клиентов (slowloris) занимают все потоки. Свойства читаются при создании сервера.
        System.getProperties().putIfAbsent("sun.net.httpserver.maxReqTime", "30");
        System.getProperties().putIfAbsent("sun.net.httpserver.maxRspTime", "120");
        System.getProperties().putIfAbsent("sun.net.httpserver.idleInterval", "30");
        Path dataFolder = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        HubConfig.Runtime config = HubConfig.loadRuntime(dataFolder.resolve("hub.yml"));
        JdbcAuthRepository repository = new JdbcAuthRepository(
                config.databaseUrl(),
                config.databaseUsername(),
                config.databasePassword()
        );
        TotpService totp = new TotpService(repository, TotpKeyStore.loadOrCreate(dataFolder.resolve("totp.key")));
        HubCredentialService credentials = new HubCredentialService(repository, totp);
        HubHttpServer server = new HubHttpServer(config, credentials);
        HubBots bots = new HubBots(dataFolder.resolve("pnauth"), repository, totp, server,
                (level, message, failure, fields) -> {
                    System.out.println("[" + level + "] " + message);
                    if (failure != null) {
                        failure.printStackTrace();
                    }
                });
        // Правила паролей, лимиты и блокировки — из тех же настроек, что получают прокси.
        credentials.configure(bots.config().security(), bots.config().files().methods);
        bots.watchSecurity(credentials::configure);
        server.serveBackups(bots.backups());
        HubAddonManager addons = new HubAddonManager(dataFolder.resolve("addons"), repository, server,
                bots.verification());
        addons.loadFromDirectory();
        addons.enableAll();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            addons.close();
            bots.close();
            server.close();
            repository.close();
        }));
        server.serveConfig(new HubProxyFiles(dataFolder.resolve("pnauth"))::bundle);
        server.start();
        System.out.println("pnAuth Hub запущен на " + config.host() + ":" + config.port()
                + " (аддонов: " + addons.addons().size() + ")");
        new CountDownLatch(1).await();
    }
}
