package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.HubConfigSync;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.hub.client.wire.HubConfigBundle;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.config.HubProxyFiles;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubConfigTest {
    @Test
    void proxyGetsSharedFilesWithItsOwnDifferencesAndKeepsACopy(@TempDir Path dir) throws Exception {
        Path central = Files.createDirectories(dir.resolve("central"));
        Files.writeString(central.resolve("servers.yml"), "backend: lobby\nkeep: 1\n");
        Files.writeString(central.resolve("messengers.yml"), "telegram:\n  token: SECRET123\n");
        Files.writeString(central.resolve("database.yml"), "password: nope\n");
        Files.createDirectories(central.resolve("proxies/eu"));
        Files.writeString(central.resolve("proxies/eu/servers.yml"), "backend: eu-lobby\n");
        HubProxyFiles files = new HubProxyFiles(central);

        HubConfigBundle common = files.bundle("ru");
        HubConfigBundle eu = files.bundle("eu");
        assertTrue(common.files.get("servers.yml").contains("lobby"));
        assertTrue(eu.files.get("servers.yml").contains("eu-lobby"));
        assertTrue(eu.files.get("servers.yml").contains("keep: 1"));
        assertNotEquals(common.version, eu.version);
        assertFalse(common.files.get("messengers.yml").contains("SECRET123"));
        assertFalse(common.files.containsKey("database.yml"));

        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        Path proxy = Files.createDirectories(dir.resolve("proxy"));
        Files.writeString(proxy.resolve("servers.yml"), "backend: mine\n");
        try (JdbcAuthRepository repository = new JdbcAuthRepository(url, "", "")) {
            HubHttpServer server = new HubHttpServer(new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 60, url, "", "",
                Map.of("eu", secret)), new HubCredentialService(repository,
                new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("k"))), AuthSettings.defaults()));
            server.serveConfig(files::bundle);
            server.start();
            Files.writeString(proxy.resolve("network.yml"), "cluster:\n  mode: HUB\n  hub:\n    url: http://127.0.0.1:"
                + server.port() + "\n    client-id: eu\n    client-secret: " + secret + "\n");
            HubConfigSync.pull(proxy, null);
            assertTrue(Files.readString(proxy.resolve("servers.yml")).contains("eu-lobby"));
            assertEquals("backend: mine\n", Files.readString(proxy.resolve("before-hub/servers.yml")));

            // Сломанный файл в Hub не доходит до прокси.
            Files.writeString(central.resolve("servers.yml"), "backend: [\n");
            HubConfigSync.pull(proxy, null);
            assertTrue(Files.readString(proxy.resolve("servers.yml")).contains("eu-lobby"));
            server.close();
            // Hub выключен: остаётся последняя копия.
            HubConfigSync.pull(proxy, null);
            assertTrue(Files.readString(proxy.resolve("servers.yml")).contains("eu-lobby"));
        }
    }
}
