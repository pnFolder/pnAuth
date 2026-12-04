package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 2FA через Hub: включить, ошибиться паролем, войти по коду. */
class HubTotpTest {
    @Test
    void totpCanBeEnabledAndUsedThroughHub(@TempDir(cleanup = CleanupMode.NEVER) Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("hub.db");
        String secret = "s".repeat(32);
        HubConfig.Runtime runtime = new HubConfig.Runtime("127.0.0.1", 0, 65_536, 30, 100, url, "", "",
            Map.of("proxy-1", secret));
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        try (JdbcAuthRepository repository = new JdbcAuthRepository(url, "", "");
             JdbcAuthRepository local = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             HubHttpServer server = new HubHttpServer(runtime, new HubCredentialService(repository,
                 new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("k"))), AuthSettings.defaults()))) {
            server.start();
            ClusterSettings.Hub settings = new ClusterSettings.Hub("http://127.0.0.1:" + server.port(), "proxy-1",
                secret, 5000);
            try (HubApiClient client = new HubApiClient(settings, executor);
                 AuthService auth = new AuthService(local, AuthSettings.defaults(),
                     new TotpService(local, TotpKeyStore.loadOrCreate(dir.resolve("p"))), FeatureSettings.defaults(),
                     new EventDispatcher((listener, event, error) -> {
                     }).scope(PluginId.of("pnauth-totp-test")))) {
                HubCredentialAuthority authority = new HubCredentialAuthority(client);
                auth.installCredentialAuthority(authority);
                auth.installSecondFactorAuthority(authority);
                auth.installCentralAccountAuthority(authority);
                auth.installAddonDataAuthority(authority);

                UUID player = UUID.randomUUID();
                auth.onJoin(player, "Steve", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS,
                    auth.register(player, "Steve", "correct-horse-9", "correct-horse-9").join());

                CompletionException refused = assertThrows(CompletionException.class,
                    () -> auth.beginTotpSetup(player, "wrong-password", "pnAuth").join());
                assertInstanceOf(AuthOperationRejectedException.class, refused.getCause());

                String key = auth.beginTotpSetup(player, "correct-horse-9", "pnAuth").join().secret();
                assertEquals(AuthResult.TOTP_ENABLED, auth.verifyTotp(player, code(key)).join());

                auth.logout(player).join();
                assertEquals(AuthResult.TOTP_REQUIRED, auth.login(player, "correct-horse-9").join());
                assertEquals(AuthResult.SUCCESS, auth.verifyTotp(player, code(key)).join());
                assertEquals(AuthStatus.AUTHENTICATED, auth.status(player));
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static String code(String secret) throws Exception {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        byte[] key = new byte[secret.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int index = 0;
        for (char character : secret.toCharArray()) {
            buffer = (buffer << 5) | alphabet.indexOf(character);
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                key[index++] = (byte) (buffer >> bits);
            }
        }
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(System.currentTimeMillis() / 30_000L).array());
        int offset = hash[hash.length - 1] & 0x0f;
        int binary = ByteBuffer.wrap(hash, offset, 4).getInt() & 0x7fffffff;
        return String.format("%06d", binary % 1_000_000);
    }
}
