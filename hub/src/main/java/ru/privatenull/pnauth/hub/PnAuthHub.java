package ru.privatenull.pnauth.hub;

import ru.privatenull.pnauth.hub.addon.HubAddonManager;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;

import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;

public final class PnAuthHub {
    private PnAuthHub() {
    }

    public static void main(String[] args) throws Exception {
        Path dataFolder = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        HubConfig.Runtime config = HubConfig.loadRuntime(dataFolder.resolve("hub.yml"));
        JdbcAuthRepository repository = new JdbcAuthRepository(
                config.databaseUrl(),
                config.databaseUsername(),
                config.databasePassword()
        );
        TotpService totp = new TotpService(repository, TotpKeyStore.loadOrCreate(dataFolder.resolve("totp.key")));
        HubHttpServer server = new HubHttpServer(config, new HubCredentialService(repository, totp));
        HubAddonManager addons = new HubAddonManager(dataFolder.resolve("addons"), repository, server);
        addons.loadFromDirectory();
        addons.enableAll();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            addons.close();
            server.close();
            repository.close();
        }));
        server.start();
        System.out.println("pnAuth Hub запущен на " + config.host() + ":" + config.port()
                + " (аддонов: " + addons.addons().size() + ")");
        new CountDownLatch(1).await();
    }
}
