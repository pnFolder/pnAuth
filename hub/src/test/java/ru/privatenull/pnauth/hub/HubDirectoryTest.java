package ru.privatenull.pnauth.hub;

import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.config.files.NetworkFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubBackupService;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Прокси видит аккаунты и копии базы Hub. */
class HubDirectoryTest {
    @Test
    void accountsAndBackupsComeFromHub(@TempDir Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        HubConfig.Runtime runtime = new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 100, url, "", "",
            Map.of("proxy-1", secret));
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        try (JdbcAuthRepository repository = new JdbcAuthRepository(url, "", "");
             JdbcAuthRepository local = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             HubHttpServer server = new HubHttpServer(runtime, new HubCredentialService(repository,
                 new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("k"))), SecurityFile.plain()))) {
            server.serveBackups(new AuthBackupService(repository, dir.resolve("backups"), Clock.systemUTC(), executor));
            server.start();
            NetworkFile.HubAddress settings = new NetworkFile.HubAddress("http://127.0.0.1:" + server.port(), "proxy-1",
                secret, 5000);
            try (HubApiClient client = new HubApiClient(settings, executor)) {
                HubCredentialAuthority authority = new HubCredentialAuthority(client);
                authority.register(UUID.randomUUID(), "Steve", "correct-horse-9", "1.2.3.4").toCompletableFuture()
                    .get(10, TimeUnit.SECONDS);
                var found = authority.accounts("ip", "1.2.3.4").toCompletableFuture().get(5, TimeUnit.SECONDS);
                assertEquals("Steve", found.get(0).realName());
                assertEquals(HashAlgorithm.REMOTE, found.get(0).passwordHash().algorithm());

                HubBackupService backups = new HubBackupService(client, local, executor);
                var created = backups.create().get(5, TimeUnit.SECONDS);
                assertEquals(1, created.accounts());
                assertEquals(created.name(), backups.list().get(5, TimeUnit.SECONDS).get(0).name());
                assertEquals(1, backups.restore(created.name()).get(5, TimeUnit.SECONDS).skipped());
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
