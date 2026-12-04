package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.IpBanStore;
import ru.privatenull.pnauth.security.SharedLimits;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Два прокси без общей базы: баны и счёт ошибок живут в Hub. */
class HubLimitsTest {
    @Test
    void banAndAttemptsFromOneProxyApplyOnAnother(@TempDir Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        // Лимит в 1 запрос: хранилище в него не считается.
        HubConfig.Runtime runtime = new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 1, url, "", "",
            Map.of("proxy-1", secret));
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        Clock clock = Clock.systemUTC();
        try (JdbcAuthRepository hubRepo = new JdbcAuthRepository(url, "", "");
             HubHttpServer server = new HubHttpServer(runtime, new HubCredentialService(hubRepo,
                 new TotpService(hubRepo, TotpKeyStore.loadOrCreate(dir.resolve("k"))), AuthSettings.defaults()));
             JdbcAuthRepository first = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             JdbcAuthRepository second = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("b.db"), "", "")) {
            server.start();
            ClusterSettings.Hub settings = new ClusterSettings.Hub("http://127.0.0.1:" + server.port(), "proxy-1",
                secret, 2000);
            try (HubApiClient client = new HubApiClient(settings, executor)) {
                SharedLimits one = new SharedLimits(first, clock);
                SharedLimits two = new SharedLimits(second, clock);
                one.use(new HubCredentialAuthority(client));
                two.use(new HubCredentialAuthority(client));
                new IpBanStore(clock).share(one).ban("1.2.3.4", Duration.ofMinutes(1));
                IpBanStore other = new IpBanStore(clock).share(two);
                assertTrue(other.isBanned("1.2.3.4"));
                one.strike("login", "player", Duration.ofMinutes(1));
                assertTrue(two.strike("login", "player", Duration.ofMinutes(1)) == 2);
                other.unban("1.2.3.4");
                assertFalse(new IpBanStore(clock).share(one).isBanned("1.2.3.4"));
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
