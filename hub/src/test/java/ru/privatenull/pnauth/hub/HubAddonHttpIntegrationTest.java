package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubAddonHttpIntegrationTest {
    @Test
    void supportsAddonStorageAndCustomEventsOverSignedHubHttp(@TempDir Path dir) throws Exception {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secretA = "a".repeat(32);
        String secretB = "b".repeat(32);
        HubConfig.Runtime runtime = new HubConfig.Runtime(
                "127.0.0.1",
                0,
                65_536,
                30,
                600,
                dbUrl,
                "",
                "",
                Map.of("proxy-a", secretA, "proxy-b", secretB)
        );
        try (JdbcAuthRepository repository = new JdbcAuthRepository(dbUrl, "", "");
             HubHttpServer server = new HubHttpServer(
                     runtime,
                     new HubCredentialService(
                             repository,
                             new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                             AuthSettings.defaults()
                     )
             )) {
            server.start();
            String baseUrl = "http://127.0.0.1:" + server.port();

            try (HubApiClient clientA = new HubApiClient(new ClusterSettings.Hub(baseUrl, "proxy-a", secretA, 2000));
                 HubApiClient clientB = new HubApiClient(new ClusterSettings.Hub(baseUrl, "proxy-b", secretB, 2000));
                 HubClusterTransport transportA = new HubClusterTransport(clientA, "proxy-a");
                 HubClusterTransport transportB = new HubClusterTransport(clientB, "proxy-b")) {
                HubCredentialAuthority authA = new HubCredentialAuthority(clientA);
                HubCredentialAuthority authB = new HubCredentialAuthority(clientB);

                UUID playerId = UUID.randomUUID();
                authA.put("twofa", playerId.toString(), "provider", "DISCORD", Duration.ofMinutes(5))
                        .toCompletableFuture().join();
                authA.put("twofa", playerId.toString(), "discord_id", "987654321", null)
                        .toCompletableFuture().join();

                assertEquals(
                        "DISCORD",
                        authB.get("twofa", playerId.toString(), "provider").toCompletableFuture().join().orElseThrow()
                );
                assertEquals(
                        Map.of("discord_id", "987654321", "provider", "DISCORD"),
                        authB.entries("twofa", playerId.toString()).toCompletableFuture().join()
                );
                assertTrue(authB.delete("twofa", playerId.toString(), "provider").toCompletableFuture().join());
                assertTrue(authA.get("twofa", playerId.toString(), "provider").toCompletableFuture().join().isEmpty());

                CountDownLatch eventLatch = new CountDownLatch(1);
                AtomicReference<ClusterEvent> received = new AtomicReference<>();
                try (var ignored = transportB.subscribe(event -> {
                    if (event.type() == ClusterEvent.Type.CUSTOM) {
                        received.set(event);
                        eventLatch.countDown();
                    }
                })) {
                    transportA.publish(new ClusterEvent(
                            UUID.randomUUID(),
                            ClusterEvent.Type.CUSTOM,
                            "proxy-a",
                            playerId,
                            "2fa:linked",
                            Instant.now(),
                            Map.of("provider", "DISCORD")
                    ));
                    assertTrue(eventLatch.await(4, TimeUnit.SECONDS));
                    assertEquals("2fa:linked", received.get().ticketId());
                    assertEquals("DISCORD", received.get().attributes().get("provider"));
                    assertEquals(playerId, received.get().playerId());
                }
            }
        }
    }
}
