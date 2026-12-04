package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthClusterApi;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.hub.addon.HubAccountInfo;
import ru.privatenull.pnauth.hub.addon.HubAddon;
import ru.privatenull.pnauth.hub.addon.HubAddonContext;
import ru.privatenull.pnauth.hub.addon.HubAddonManager;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubAddonIntegrationTest {
    @Test
    void hubAddonHandlesStorageAccountLookupHttpRouteAndTargetedReply(@TempDir Path dir) throws Exception {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("hub-addons.db");
        String secretA = "a".repeat(32);
        String secretB = "b".repeat(32);
        UUID playerId = UUID.randomUUID();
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
        AtomicBoolean disabled = new AtomicBoolean();
        AtomicReference<Path> addonDirRef = new AtomicReference<>();

        try (JdbcAuthRepository repository = new JdbcAuthRepository(dbUrl, "", "");
             HubHttpServer server = new HubHttpServer(
                     runtime,
                     new HubCredentialService(
                             repository,
                             new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                             AuthSettings.defaults()
                     )
             )) {
            repository.create(new AuthRecord(playerId, "steve", new PasswordHash("s", "h", 10), 1000L, null));

            HubAddonManager addonManager = new HubAddonManager(dir.resolve("addons"), repository, server);
            addonManager.loadFromDirectory();
            addonManager.register(new HubAddon() {
                @Override
                public String id() {
                    return "twofa";
                }

                @Override
                public void onEnable(HubAddonContext context) throws Exception {
                    addonDirRef.set(context.dataFolder());
                    ManagedConfig<TestBotConfig> cfg = context.config("config.yml", TestBotConfig.class, TestBotConfig::new);
                    TestBotConfig loaded = cfg.loadValue();
                    assertEquals("default-bot", loaded.botUsername);
                    AddonStorage storage = context.addonStorage("twofa");
                    context.subscribe("2fa:request", event -> {
                        Optional<HubAccountInfo> account = context.findAccount(event.playerId());
                        String chatId = storage.get(event.playerId(), "chat_id").join().orElse("");
                        String approved = (account.isPresent() && "tg-777".equals(chatId)) ? "true" : "false";
                        context.publishEvent(
                                "2fa:decision",
                                event.sourceNode(),
                                event.playerId(),
                                Map.of("allow", approved, "user", account.map(HubAccountInfo::realName).orElse(""))
                        );
                    });
                    context.registerHttpRoute("/health", exchange -> {
                        byte[] ok = "addon-ok".getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(200, ok.length);
                        try (OutputStream out = exchange.getResponseBody()) {
                            out.write(ok);
                        }
                    });
                }

                @Override
                public void onDisable() {
                    disabled.set(true);
                }
            });
            addonManager.enableAll();
            server.start();

            try (addonManager;
                 HubApiClient clientA = new HubApiClient(new ClusterSettings.Hub("http://127.0.0.1:" + server.port(), "proxy-a", secretA, 2000));
                 HubApiClient clientB = new HubApiClient(new ClusterSettings.Hub("http://127.0.0.1:" + server.port(), "proxy-b", secretB, 2000));
                 HubClusterTransport transportA = new HubClusterTransport(clientA, "proxy-a");
                 HubClusterTransport transportB = new HubClusterTransport(clientB, "proxy-b")) {
                new HubCredentialAuthority(clientA)
                        .put("twofa", playerId.toString(), "chat_id", "tg-777", null)
                        .toCompletableFuture()
                        .join();

                CountDownLatch replyLatch = new CountDownLatch(1);
                AtomicReference<ClusterEvent> replyOnA = new AtomicReference<>();
                AtomicBoolean leakedToB = new AtomicBoolean();
                try (var subA = transportA.subscribe(event -> {
                         if ("2fa:decision".equals(event.ticketId())) {
                             replyOnA.set(event);
                             replyLatch.countDown();
                         }
                     });
                     var subB = transportB.subscribe(event -> {
                         if ("2fa:decision".equals(event.ticketId())) {
                             leakedToB.set(true);
                         }
                     })) {
                    transportA.publish(new ClusterEvent(
                            UUID.randomUUID(),
                            ClusterEvent.Type.CUSTOM,
                            "proxy-a",
                            AuthClusterApi.HUB_TARGET,
                            playerId,
                            "2fa:request",
                            Instant.now(),
                            Map.of()
                    ));
                    assertTrue(replyLatch.await(4, TimeUnit.SECONDS));
                    assertEquals("true", replyOnA.get().attributes().get("allow"));
                    assertEquals("steve", replyOnA.get().attributes().get("user"));
                    assertEquals("proxy-a", replyOnA.get().targetNode());
                    assertFalse(leakedToB.get());
                }

                HttpResponse<String> httpResponse = HttpClient.newHttpClient().send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + "/addons/twofa/health")).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(200, httpResponse.statusCode());
                assertEquals("addon-ok", httpResponse.body());
            }
            assertTrue(disabled.get());
            assertTrue(addonDirRef.get().endsWith(Path.of("addons", "twofa")));
            assertTrue(Files.exists(addonDirRef.get().resolve("config.yml")));
            assertTrue(Files.readString(addonDirRef.get().resolve("config.yml")).contains("bot-username"));
        }
    }

    public static class TestBotConfig {
        @ConfigComment("Имя Telegram-бота для 2FA.")
        public String botUsername = "default-bot";
    }
}
