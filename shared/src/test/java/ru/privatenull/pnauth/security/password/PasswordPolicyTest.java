package ru.privatenull.pnauth.security.password;

import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.files.SecurityFile;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.event.AuthEvents;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordPolicyTest {
    private static final SecurityFile.Password LOCAL = local();

    private static SecurityFile.Password local() {
        SecurityFile.Password rules = SecurityFile.plain().PASSWORD;
        rules.FORBID_USERNAME = true;
        rules.FORBID_COMMON = true;
        rules.FORBIDDEN_WORDS = List.of("PnCraft");
        return rules;
    }

    private static SecurityFile.Password leakCheck(String url, Duration timeout) {
        SecurityFile.Password rules = SecurityFile.plain().PASSWORD;
        rules.LEAKS.CHECK_ON_REGISTER = true;
        rules.LEAKS.URL = url;
        rules.LEAKS.FALLBACK_URL = "";
        rules.LEAKS.TIMEOUT = timeout;
        return rules;
    }

    @Test
    void requiresDigitsAndLettersWhenConfigured() {
        SecurityFile.Password strict = SecurityFile.plain().PASSWORD;
        strict.FORBID_ONLY_DIGITS = true;
        strict.MIN_DIGITS = 2;
        strict.MIN_LETTERS = 3;
        assertEquals(AuthResult.PASSWORD_ONLY_DIGITS, PasswordPolicy.check(strict, "Alex", "20081999"));
        assertEquals(AuthResult.PASSWORD_NEEDS_DIGITS, PasswordPolicy.check(strict, "Alex", "garden7lamp"));
        assertEquals(AuthResult.PASSWORD_NEEDS_LETTERS, PasswordPolicy.check(strict, "Alex", "go-77-99"));
        assertNull(PasswordPolicy.check(strict, "Alex", "garden77lamp"));
        assertNull(PasswordPolicy.check(LOCAL, "Alex", "20081999"), "off by default");
    }

    @Test
    void rejectsNameCommonAndForbiddenWords() {
        assertEquals(AuthResult.PASSWORD_CONTAINS_USERNAME, PasswordPolicy.check(LOCAL, "Alex", "myALEX2024"));
        assertEquals(AuthResult.PASSWORD_CONTAINS_USERNAME, PasswordPolicy.check(LOCAL, "Alex", "xela_rocks"));
        assertEquals(AuthResult.PASSWORD_TOO_COMMON, PasswordPolicy.check(LOCAL, "Alex", "Qwerty123"));
        assertEquals(AuthResult.PASSWORD_TOO_COMMON, PasswordPolicy.check(LOCAL, "Alex", "aaaaaaaa"));
        assertEquals(AuthResult.PASSWORD_TOO_COMMON, PasswordPolicy.check(LOCAL, "Alex", "123123123"));
        assertEquals(AuthResult.PASSWORD_TOO_COMMON, PasswordPolicy.check(LOCAL, "Alex", "12345678"));
        assertEquals(AuthResult.PASSWORD_TOO_COMMON, PasswordPolicy.check(LOCAL, "Alex", "87654321"));
        assertEquals(AuthResult.PASSWORD_TOO_COMMON, PasswordPolicy.check(LOCAL, "Alex", "ilovepncraft"));
        assertNull(PasswordPolicy.check(LOCAL, "Alex", "KotletaBoom42"));
        assertNull(PasswordPolicy.check(LOCAL, "Al", "Al-is-short-name-7"));
        assertNull(PasswordPolicy.check(SecurityFile.plain().PASSWORD, "Alex", "alex"));
    }

    @Test
    void checksLeaksByHashPrefixOnlyAndIgnoresUnavailableService() throws Exception {
        String leaked = "KotletaBoom42";
        String hash = HexFormat.of().withUpperCase().formatHex(
            MessageDigest.getInstance("SHA-1").digest(leaked.getBytes(StandardCharsets.UTF_8)));
        List<String> requested = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/range/", exchange -> {
            requested.add(exchange.getRequestURI().getPath());
            String body = "0000000000000000000000000000000000A:0\r\n" + hash.substring(5) + ":31\r\n";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        try {
            SecurityFile.Password rules = leakCheck(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/range/", Duration.ofSeconds(2));
            assertEquals(AuthResult.PASSWORD_LEAKED, PasswordPolicy.check(rules, "Alex", leaked));
            assertNull(PasswordPolicy.check(rules, "Alex", "Another-Strong-77"));
            assertEquals("/range/" + hash.substring(0, 5), requested.get(0));
            assertFalse(requested.stream().anyMatch(path -> path.contains(hash.substring(5))), "хвост хеша не уходит в сеть");
        } finally {
            server.stop(0);
        }

        SecurityFile.Password offline = leakCheck("http://127.0.0.1:1/range/", Duration.ofMillis(500));
        assertNull(PasswordPolicy.check(offline, "Alex", leaked), "без ответа сайта пароль пропускается");
    }

    @Test
    void registrationAndPasswordChangeFollowTheRules(@TempDir Path dir) throws Exception {
        SecurityFile settings = SecurityFile.plain();
        settings.PASSWORD = LOCAL;
        settings.PASSWORD.MIN_LENGTH = 6;
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
        UUID playerId = UUID.randomUUID();
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("p.db"), "", "");
             AuthService service = new AuthService(
                 repository,
                 settings,
                 new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                 PnAuthYamlConfig.plain(),
                 AuthEvents.authEvents(),
                 new DefaultAuthExtensionRegistry(),
                 executor)) {
            service.onJoin(playerId, "Alex", "1.2.3.4").join();
            assertEquals(AuthResult.PASSWORD_CONTAINS_USERNAME, service.register(playerId, "Alex", "alex777", "alex777").join());
            assertEquals(AuthResult.PASSWORD_TOO_COMMON, service.register(playerId, "Alex", "qwerty123", "qwerty123").join());
            // Несовпадение повторов сообщается раньше, чем слабость пароля.
            assertEquals(AuthResult.PASSWORDS_DO_NOT_MATCH, service.register(playerId, "Alex", "qwerty123", "other").join());
            assertEquals(AuthResult.SUCCESS, service.register(playerId, "Alex", "KotletaBoom42", "KotletaBoom42").join());
            assertEquals(AuthResult.PASSWORD_TOO_COMMON, service.changePassword(playerId, "KotletaBoom42", "password1").join());
            assertEquals(AuthResult.SUCCESS, service.changePassword(playerId, "KotletaBoom42", "Pelmen-Zavod-9").join());
            // Администратор может выдать любой пароль длины из настроек.
            assertTrue(service.adminChangePassword("Alex", "alex12345").join() == AuthResult.SUCCESS);
        } finally {
            executor.shutdownNow();
        }
    }
}
