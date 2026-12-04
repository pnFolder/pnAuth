package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.flow.PresenceStore;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.client.HubPresenceStore;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assertions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubPresenceTest {
    @Test
    void oneNameOneProxyAndFreezeIsSeenByEveryProxy(@TempDir Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        try (JdbcAuthRepository hub = new JdbcAuthRepository(url, "", "");
             HubHttpServer server = new HubHttpServer(new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 100, url, "", "",
                 Map.of("a", secret)), new HubCredentialService(hub,
                 new TotpService(hub, TotpKeyStore.loadOrCreate(dir.resolve("k"))), AuthSettings.defaults()));
             JdbcAuthRepository local = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            server.start();
            try (HubApiClient client = new HubApiClient(new ClusterSettings.Hub(
                    "http://127.0.0.1:" + server.port(), "a", secret, 2000), executor)) {
                PresenceStore store = new HubPresenceStore(client);
                long now = System.currentTimeMillis();
                assertEquals("a#1", store.claim("pnauth-presence", "notch", "node", "a#1", now + 30_000, now));
                assertEquals("a#1", store.claim("pnauth-presence", "notch", "node", "b#2", now + 30_000, now));
                assertEquals("a#1", store.find("pnauth-presence", "notch", "node", now).orElseThrow());
                store.release("pnauth-presence", "notch", "node", "a#1", now);
                assertEquals("b#2", store.claim("pnauth-presence", "notch", "node", "b#2", now + 30_000, now));

                UUID player = UUID.randomUUID();
                hub.create(AuthRecord.registered(player, "steve", "Steve", PasswordHash.pbkdf2("c2FsdA==", "aGFzaA==", 1000), now, null));
                // Сессия: Hub отдаёт прошлый вход, а выход его забывает.
                hub.updateLastLogin(player, System.currentTimeMillis() - 60_000);
                hub.updateLastIp(player, "1.2.3.4");
                var known = new HubCredentialAuthority(client).lookup(player, "steve").toCompletableFuture()
                    .get(5, TimeUnit.SECONDS);
                assertEquals("1.2.3.4", known.lastIp());
                assertTrue(known.sessionAge() >= 60_000);
                new HubCredentialAuthority(client).forgetSession(player).toCompletableFuture().get(5, TimeUnit.SECONDS);
                Assertions.assertNull(new HubCredentialAuthority(client).lookup(player, "steve")
                    .toCompletableFuture().get(5, TimeUnit.SECONDS).lastIp());

                AccountProtection protection = new AccountProtection(local, Clock.systemUTC());
                HubCredentialAuthority authority = new HubCredentialAuthority(client);
                protection.use(authority);
                protection.freeze(player);
                assertTrue(new AccountProtection(hub, Clock.systemUTC()).frozen(player));
                assertEquals("FROZEN", authority.checkAdmission("Steve", "1.2.3.4", 0, 5, 5, false)
                    .toCompletableFuture().get(5, TimeUnit.SECONDS).reason().name());
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
