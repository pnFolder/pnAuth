package ru.privatenull.pnauth.hub;

import ru.privatenull.pnauth.config.files.SecurityFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.HubConfigSync;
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
        Files.createDirectories(central.resolve("login"));
        Files.createDirectories(central.resolve("messengers"));
        Files.writeString(central.resolve("login/session.yml"), "backend: lobby\nkeep: 1\n");
        Files.writeString(central.resolve("messengers/telegram.yml"), "bot:\n  token: SECRET123\nmessages:\n  ask-password: text\n");
        Files.writeString(central.resolve("config.yml"), "locale: en\ndatabase:\n  password: nope\n");
        Files.createDirectories(central.resolve("proxies/eu/login"));
        Files.writeString(central.resolve("proxies/eu/login/session.yml"), "backend: eu-lobby\n");
        HubProxyFiles files = new HubProxyFiles(central);

        HubConfigBundle common = files.bundle("ru");
        HubConfigBundle eu = files.bundle("eu");
        assertTrue(common.files.get("login/session.yml").contains("lobby"));
        assertTrue(eu.files.get("login/session.yml").contains("eu-lobby"));
        assertTrue(eu.files.get("login/session.yml").contains("keep: 1"));
        assertNotEquals(common.version, eu.version);
        assertFalse(common.files.get("messengers/telegram.yml").contains("SECRET123"));
        assertTrue(common.files.get("messengers/telegram.yml").contains("ask-password: text"));
        assertFalse(common.files.get("config.yml").contains("nope"));

        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        Path proxy = Files.createDirectories(dir.resolve("proxy"));
        Files.createDirectories(proxy.resolve("login"));
        Files.writeString(proxy.resolve("login/session.yml"), "backend: mine\n");
        try (JdbcAuthRepository repository = new JdbcAuthRepository(url, "", "")) {
            HubHttpServer server = new HubHttpServer(new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 60, url, "", "",
                Map.of("eu", secret)), new HubCredentialService(repository,
                new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("k"))), SecurityFile.plain()));
            server.serveConfig(files::bundle);
            server.start();
            Files.writeString(proxy.resolve("config.yml"), "database:\n  file: mine.db\nnetwork:\n  cluster:\n    mode: HUB\n    hub:\n"
                + "      url: http://127.0.0.1:" + server.port() + "\n      client-id: eu\n      client-secret: " + secret + "\n");
            HubConfigSync.pull(proxy, null);
            String own = Files.readString(proxy.resolve("config.yml"));
            assertTrue(own.contains("mine.db") && own.contains("mode: HUB") && own.contains("locale: en"), own);
            assertTrue(Files.readString(proxy.resolve("login/session.yml")).contains("eu-lobby"));
            assertEquals("backend: mine\n", Files.readString(proxy.resolve("before-hub/login/session.yml")));

            // Сломанный файл в Hub не доходит до прокси.
            Files.writeString(central.resolve("login/session.yml"), "backend: [\n");
            HubConfigSync.pull(proxy, null);
            assertTrue(Files.readString(proxy.resolve("login/session.yml")).contains("eu-lobby"));
            server.close();
            // Hub выключен: остаётся последняя копия.
            HubConfigSync.pull(proxy, null);
            assertTrue(Files.readString(proxy.resolve("login/session.yml")).contains("eu-lobby"));
        }
    }
}
