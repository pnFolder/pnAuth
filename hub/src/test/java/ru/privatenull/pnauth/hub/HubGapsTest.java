package ru.privatenull.pnauth.hub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.hub.wire.request.CredentialRequest;
import ru.privatenull.pnauth.hub.wire.request.PlayerRequest;
import ru.privatenull.pnauth.hub.wire.request.TotpCodeRequest;
import ru.privatenull.pnauth.security.SharedLimits;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.core.AuthAttempts;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Дыры режима HUB: подбор, вход до подтверждения, разблокировка, смена UUID. */
class HubGapsTest {
    @Test
    void guessingIsLimitedAndLoginIsRememberedOnlyWhenFinished(@TempDir Path dir) throws Exception {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("hub.db"), "", "")) {
            TotpService totp = new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("k")));
            AuthSettings settings = AuthSettings.defaults();
            HubCredentialService hub = new HubCredentialService(repository, totp, settings);
            UUID player = UUID.randomUUID();
            assertEquals("SUCCESS", hub.register(request(player, "Steve", "correct-horse-9", null)).status());
            repository.updateLastIp(player, null);

            // Верный пароль сам по себе сессию не создаёт: ещё может быть подтверждение в боте.
            assertEquals("SUCCESS", hub.verify(request(player, "Steve", "correct-horse-9", "1.2.3.4")).status());
            assertNull(repository.findByUniqueId(player).orElseThrow().lastIp());
            hub.recordLogin(request(player, "Steve", null, "1.2.3.4"));
            assertEquals("1.2.3.4", repository.findByUniqueId(player).orElseThrow().lastIp());

            // Коды 2FA нельзя перебирать без конца.
            totp.replaceTotpData(player, totp.encrypt(totp.generateSecret()), List.of("recovery-code"));
            TotpCodeRequest code = new TotpCodeRequest();
            code.uniqueId = player.toString();
            code.code = "wrong";
            String last = "";
            for (int attempt = 0; attempt < 50 && !"LOCKED_OUT".equals(last); attempt++) {
                last = hub.verifyTotp(code).status();
            }
            assertEquals("LOCKED_OUT", last);

            // Блокировка пароля переживает перезапуск Hub и снимается /pnauth unlock.
            for (int attempt = 0; attempt < settings.maxLoginAttempts(); attempt++) {
                hub.verify(request(player, "Steve", "nope-nope-nope", "5.6.7.8"));
            }
            HubCredentialService restarted = new HubCredentialService(repository, totp, settings);
            assertEquals("LOCKED_OUT",
                restarted.verify(request(player, "Steve", "correct-horse-9", "1.2.3.4")).status());
            new SharedLimits(repository, Clock.systemUTC()).release("login", player.toString());
            assertEquals("TOTP_REQUIRED",
                hub.verify(request(player, "Steve", "correct-horse-9", "1.2.3.4")).status());

            UUID other = UUID.randomUUID();
            PlayerRequest move = new PlayerRequest();
            move.uniqueId = other.toString();
            move.username = "steve";
            assertEquals("SUCCESS", hub.reassign(move).status());
            assertTrue(repository.findByUniqueId(other).isPresent());
        }
    }

    @Test
    void unlockOnOneProxyClearsMemoryOfAnother(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            SharedLimits limits = new SharedLimits(repository, Clock.systemUTC());
            AuthAttempts first = new AuthAttempts(1, Duration.ofMinutes(5), Clock.systemUTC()).share(limits, "login");
            AuthAttempts second = new AuthAttempts(1, Duration.ofMinutes(5), Clock.systemUTC()).share(limits, "login");
            UUID player = UUID.randomUUID();
            assertTrue(first.fail(player, "1.1.1.1"));
            second.reset(player);
            assertFalse(first.isLocked(player));
        }
    }

    private static CredentialRequest request(UUID id, String name, String password, String ip) {
        CredentialRequest request = new CredentialRequest();
        request.uniqueId = id.toString();
        request.username = name;
        request.password = password;
        request.ip = ip;
        return request;
    }
}
