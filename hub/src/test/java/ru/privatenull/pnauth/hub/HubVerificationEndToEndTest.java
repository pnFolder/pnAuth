package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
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
import ru.privatenull.pnauth.verification.VerificationEndReason;
import ru.privatenull.pnauth.verification.VerificationLinkCode;
import ru.privatenull.pnauth.verification.VerificationProvider;
import ru.privatenull.pnauth.verification.VerificationRequest;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.io.CleanupMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubVerificationEndToEndTest {
    @Test
    void verificationProviderOnHubAuthenticatesPlayerAcrossProxyAndHub(@TempDir(cleanup = CleanupMode.NEVER) Path dir) throws Exception {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("hub-e2e.db");
        String secret = "s".repeat(32);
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

        try (JdbcAuthRepository hubRepo = new JdbcAuthRepository(dbUrl, "", "");
             HubHttpServer server = new HubHttpServer(
                     runtime,
                     new HubCredentialService(
                             hubRepo,
                             new TotpService(hubRepo, TotpKeyStore.loadOrCreate(dir.resolve("hub.key"))),
                             AuthSettings.defaults()
                     )
             )) {
            CountDownLatch hubPromptLatch = new CountDownLatch(1);
            CountDownLatch hubFinishedLatch = new CountDownLatch(1);
            AtomicReference<VerificationRequest> hubReqRef = new AtomicReference<>();
            AtomicReference<VerificationEndReason> hubEndReason = new AtomicReference<>();

            HubAddonManager addonManager = new HubAddonManager(dir.resolve("addons"), hubRepo, server);
            addonManager.register(new HubAddon() {
                @Override
                public String id() {
                    return "telegram-e2e";
                }

                @Override
                public void onEnable(HubAddonContext context) {
                    context.verification().registerProvider(new VerificationProvider() {
                        @Override
                        public String id() {
                            return "telegram";
                        }

                        @Override
                        public String displayName() {
                            return "Telegram";
                        }

                        @Override
                        public void verify(VerificationRequest request) {
                            hubReqRef.set(request);
                            hubPromptLatch.countDown();
                        }

                        @Override
                        public void onClose(VerificationRequest request, VerificationEndReason reason) {
                            hubEndReason.set(reason);
                            hubFinishedLatch.countDown();
                        }
                    });
                }
            });
            addonManager.enableAll();
            server.start();

            String baseUrl = "http://127.0.0.1:" + server.port();
            AuthRepository emptyProxyRepo = noopRepo();
            AuthService proxyAuth = new AuthService(
                    emptyProxyRepo,
                    AuthSettings.defaults(),
                    new TotpService(emptyProxyRepo, TotpKeyStore.loadOrCreate(dir.resolve("proxy.key"))),
                    FeatureSettings.defaults(),
                    new EventDispatcher((listener, event, error) -> {}).scope(PluginId.of("pnauth-hub-test")),
                    new DefaultAuthExtensionRegistry(),
                    proxyExec
            );
            try (addonManager;
                 proxyAuth;
                 HubApiClient hubClient = new HubApiClient(new ClusterSettings.Hub(baseUrl, "proxy-1", secret, 2000));
                 HubClusterTransport transport = new HubClusterTransport(hubClient, "proxy-1");
                 AuthClusterCoordinator coordinator = new AuthClusterCoordinator("proxy-1", proxyAuth, transport, dir.resolve("outbox"), proxyExec)) {
                HubCredentialAuthority authority = new HubCredentialAuthority(hubClient);
                proxyAuth.installCredentialAuthority(authority);
                proxyAuth.installSecondFactorAuthority(authority);
                proxyAuth.installCentralAccountAuthority(authority);
                proxyAuth.installAddonDataAuthority(authority);
                proxyAuth.enableHubVerificationDelegation();

                UUID playerId = UUID.randomUUID();
                proxyAuth.onJoin(playerId, "Notch", "127.0.0.1").join();
                assertEquals(AuthResult.SUCCESS, proxyAuth.register(playerId, "Notch", "secret123", "secret123").join());
                proxyAuth.logout(playerId).join();

                // Proxy issues link code; Hub consumes & binds player exclusively to telegram
                VerificationLinkCode link = proxyAuth.verification().issueLinkCode(playerId, "telegram", Duration.ofMinutes(5)).join();
                VerificationLinkCode consumed = addonManager.verification().consumeLinkCode(link.code()).join().orElseThrow();
                addonManager.verification().bind(consumed.uniqueId(), "telegram", "tg-555", Map.of("tag", "@notch")).join();

                // Player logs in on proxy -> Hub verification provider receives start()
                proxyAuth.onJoin(playerId, "Notch", "127.0.0.1").join();
                assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, proxyAuth.login(playerId, "secret123").join());
                assertEquals(AuthStatus.UNAUTHENTICATED, proxyAuth.status(playerId));

                assertTrue(hubPromptLatch.await(4, TimeUnit.SECONDS));
                VerificationRequest hubReq = hubReqRef.get();
                assertEquals("tg-555", hubReq.binding().target());
                assertEquals("@notch", hubReq.binding().meta("tag").orElseThrow());

                // User confirms in Telegram on Hub -> Proxy automatically receives approval and completes login
                assertTrue(addonManager.verification().findRequest(hubReq.requestId()).orElseThrow().approve());
                assertTrue(hubFinishedLatch.await(4, TimeUnit.SECONDS));
                assertEquals(VerificationEndReason.APPROVED, hubEndReason.get());

                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
                while (proxyAuth.status(playerId) != AuthStatus.AUTHENTICATED && System.nanoTime() < deadline) {
                    Thread.sleep(20);
                }
                assertEquals(AuthStatus.AUTHENTICATED, proxyAuth.status(playerId));
            }
        } finally {
            proxyExec.shutdownNow();
        }
    }

    private static AuthRepository noopRepo() {
        return new AuthRepository() {
            @Override
            public Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
                return Optional.empty();
            }

            @Override
            public Optional<AuthRecord> findByUsername(String username) {
                return Optional.empty();
            }

            @Override
            public boolean create(AuthRecord record) {
                return false;
            }

            @Override
            public boolean updateUsername(UUID uniqueId, String username) {
                return false;
            }

            @Override
            public void updateLastLogin(UUID uniqueId, long timestamp) {
            }

            @Override
            public void updatePassword(UUID uniqueId, PasswordHash passwordHash) {
            }
        };
    }
}
