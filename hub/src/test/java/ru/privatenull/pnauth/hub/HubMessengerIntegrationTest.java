package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthClusterApi;
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator;
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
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
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubMessengerIntegrationTest {
    @Test
    void exchangesRawBytesBetweenProxyAndHubAddonWithoutHttpBoilerplate(@TempDir Path dir) throws Exception {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("hub-msg.db");
        String secret = "m".repeat(32);
        HubConfig.Runtime runtime = new HubConfig.Runtime(
                "127.0.0.1",
                0,
                65_536,
                30,
                600,
                dbUrl,
                "",
                "",
                Map.of("proxy-1", secret)
        );
        ScheduledExecutorService proxyExec = Executors.newScheduledThreadPool(2);
        EventDispatcher dispatcher = new EventDispatcher((l, e, err) -> {});

        try (JdbcAuthRepository hubRepo = new JdbcAuthRepository(dbUrl, "", "");
             HubHttpServer server = new HubHttpServer(
                     runtime,
                     new HubCredentialService(
                             hubRepo,
                             new TotpService(hubRepo, TotpKeyStore.loadOrCreate(dir.resolve("hub.key"))),
                             AuthSettings.defaults()
                     )
             )) {
            HubAddonManager addonManager = new HubAddonManager(dir.resolve("addons"), hubRepo, server);
            addonManager.register(new HubAddon() {
                @Override
                public String id() {
                    return "bin-echo";
                }

                @Override
                public void onEnable(HubAddonContext context) {
                    AddonStorage storage = context.addonStorage("bin-echo");
                    context.messaging().listen("demo:bytes", msg -> {
                        byte[] incoming = msg.data();
                        storage.putBytes("last", incoming).join();
                        byte[] reversed = new byte[incoming.length];
                        for (int i = 0; i < incoming.length; i++) {
                            reversed[i] = incoming[incoming.length - 1 - i];
                        }
                        msg.reply(reversed);
                    });
                }
            });
            addonManager.enableAll();
            server.start();

            String baseUrl = "http://127.0.0.1:" + server.port();
            AuthRepository emptyRepo = emptyRepo();
            AuthService proxyAuth = new AuthService(
                    emptyRepo,
                    AuthSettings.defaults(),
                    new TotpService(emptyRepo, TotpKeyStore.loadOrCreate(dir.resolve("proxy.key"))),
                    FeatureSettings.defaults(),
                    dispatcher.scope(PluginId.of("proxy-msg-test")),
                    new DefaultAuthExtensionRegistry(),
                    proxyExec
            );

            try (addonManager;
                 proxyAuth;
                 HubApiClient hubClient = new HubApiClient(new ClusterSettings.Hub(baseUrl, "proxy-1", secret, 2000));
                 HubClusterTransport transport = new HubClusterTransport(hubClient, "proxy-1");
                 AuthClusterCoordinator coordinator = new AuthClusterCoordinator("proxy-1", proxyAuth, transport, dir.resolve("outbox"), proxyExec)) {
                proxyAuth.installAddonDataAuthority(new HubCredentialAuthority(hubClient));

                CountDownLatch replyLatch = new CountDownLatch(1);
                AtomicReference<String> replyFrom = new AtomicReference<>();
                AtomicReference<byte[]> replyData = new AtomicReference<>();
                try (AutoCloseable sub = proxyAuth.messaging().listen("demo:bytes", (from, bytes) -> {
                    replyFrom.set(from);
                    replyData.set(bytes);
                    replyLatch.countDown();
                })) {
                    byte[] sent = "Hello-PN!".getBytes(StandardCharsets.UTF_8);
                    proxyAuth.messaging().send(AuthClusterApi.HUB_TARGET, "demo:bytes", sent);

                    assertTrue(replyLatch.await(4, TimeUnit.SECONDS));
                    assertEquals(AuthClusterApi.HUB_TARGET, replyFrom.get());
                    assertArrayEquals("!NP-olleH".getBytes(StandardCharsets.UTF_8), replyData.get());
                    assertArrayEquals(
                            sent,
                            proxyAuth.addonStorage("bin-echo").getBytes("last").join().orElseThrow()
                    );
                }
            }
        } finally {
            dispatcher.close();
            proxyExec.shutdownNow();
        }
    }

    private static AuthRepository emptyRepo() {
        return new AuthRepository() {
            @Override public Optional<AuthRecord> findByUniqueId(UUID uniqueId) { return Optional.empty(); }
            @Override public Optional<AuthRecord> findByUsername(String username) { return Optional.empty(); }
            @Override public boolean create(AuthRecord record) { return false; }
            @Override public boolean updateUsername(UUID uniqueId, String username) { return false; }
            @Override public void updateLastLogin(UUID uniqueId, long timestamp) {}
            @Override public void updatePassword(UUID uniqueId, PasswordHash passwordHash) {}
        };
    }
}
