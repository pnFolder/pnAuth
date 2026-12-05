package ru.privatenull.pnauth.hub;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.files.NetworkFile;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

class HubPremiumTest {
    @Test
    void trialSetByProxyTurnsPremiumOffInHubWhenNoLicensedLoginHappened(@TempDir Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        try (JdbcAuthRepository repository = new JdbcAuthRepository(url, "", "")) {
            HubCredentialService service = new HubCredentialService(repository,
                new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("k"))), SecurityFile.plain());
            try (HubHttpServer server = new HubHttpServer(new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 60, url, "", "",
                Map.of("proxy-1", secret)), service)) {
                server.start();
                try (HubApiClient client = new HubApiClient(new NetworkFile.HubAddress(
                    "http://127.0.0.1:" + server.port(), "proxy-1", secret, 2000))) {
                    HubCredentialAuthority authority = new HubCredentialAuthority(client);
                    wait(authority.forceRegister("Steve", "password-123"));

                    wait(authority.togglePremium("Steve"));
                    Assertions.assertTrue(wait(authority.premiumTrial("Steve", 1)));
                    Assertions.assertTrue(admission(authority).forceOnlineMode());
                    Thread.sleep(1_100);
                    Assertions.assertFalse(admission(authority).forceOnlineMode());
                    Assertions.assertFalse(repository.findByUsername("steve").orElseThrow().premium());

                    // Лицензионный вход снимает пробу.
                    wait(authority.togglePremium("Steve"));
                    Assertions.assertTrue(wait(authority.premiumTrial("Steve", 1)));
                    Assertions.assertTrue(wait(authority.premiumTrial("Steve", 0)));
                    Thread.sleep(1_100);
                    Assertions.assertTrue(admission(authority).forceOnlineMode());
                }
            }
        }
    }

    private static ru.privatenull.pnauth.api.AdmissionDecision admission(HubCredentialAuthority authority) throws Exception {
        return wait(authority.checkAdmission("Steve", "10.0.0.1", 0, 10, 10, false));
    }

    private static <T> T wait(java.util.concurrent.CompletionStage<T> stage) throws Exception {
        return stage.toCompletableFuture().get(5, TimeUnit.SECONDS);
    }
}
