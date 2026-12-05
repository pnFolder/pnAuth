package ru.privatenull.pnauth.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.favre.lib.crypto.bcrypt.BCrypt;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.security.password.PasswordHasher;

/** Пароли из JPremium и LibreLogin должны подходить после переноса: иначе игроки не войдут. */
class OtherPluginImportTest {
    private static String hex(String algorithm, String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static String salted(String algorithm, String password, String salt) throws Exception {
        return hex(algorithm, hex(algorithm, password) + salt);
    }

    private static boolean passwordWorks(AuthRepository repository, String name) {
        return PasswordHasher.matches("secret123", repository.findByUsername(name).orElseThrow().passwordHash());
    }

    @Test
    void jpremiumKeepsUuidAndPasswords(@TempDir Path dir) throws Exception {
        String source = "jdbc:sqlite:" + dir.resolve("jp.db");
        String bcrypt = "BCRYPT" + BCrypt.withDefaults().hashToString(4, "secret123".toCharArray()).substring(3);
        UUID id = UUID.randomUUID();
        try (Connection connection = DriverManager.getConnection(source); Statement sql = connection.createStatement()) {
            sql.execute("CREATE TABLE user_profiles(uniqueId TEXT, premiumId TEXT, lastNickname TEXT, hashedPassword TEXT,"
                + " firstSeen TIMESTAMP, lastSeen TIMESTAMP)");
            sql.execute("INSERT INTO user_profiles VALUES('" + id.toString().replace("-", "") + "', NULL, 'Sha', 'SHA256$ab12$"
                + salted("SHA-256", "secret123", "ab12") + "', 1000000, 2000000)");
            sql.execute("INSERT INTO user_profiles VALUES('" + "1".repeat(32) + "', NULL, 'Long', 'SHA512$cd34$"
                + salted("SHA-512", "secret123", "cd34") + "', 1000000, 2000000)");
            sql.execute("INSERT INTO user_profiles VALUES('" + "2".repeat(32) + "', NULL, 'Crypt', '" + bcrypt
                + "', 1000000, 2000000)");
            sql.execute("INSERT INTO user_profiles VALUES('" + "3".repeat(32) + "', '" + "4".repeat(32)
                + "', 'Paid', NULL, 1000000, 2000000)");
            sql.execute("INSERT INTO user_profiles VALUES('broken', NULL, 'Bad', NULL, 1000000, 2000000)");
        }
        try (JdbcAuthRepository target = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             AuthMigrationService migration = new AuthMigrationService(target)) {
            assertEquals(4, migration.migrate(AuthMigrationService.Source.JPREMIUM, source, "", "", true).join());
            assertTrue(target.findByUsername("sha").isEmpty(), "dry run must not write");

            assertEquals(4, migration.migrate(AuthMigrationService.Source.JPREMIUM, source, "", "").join());
            assertEquals(id, target.findByUsername("sha").orElseThrow().uniqueId());
            assertTrue(passwordWorks(target, "sha"));
            assertTrue(passwordWorks(target, "long"));
            assertTrue(passwordWorks(target, "crypt"));
            assertTrue(target.findByUsername("paid").orElseThrow().premium());
            assertEquals(java.util.List.of("Paid"), migration.lastReport().noPassword());
            assertEquals(1, migration.lastReport().failed().size());

            assertEquals(0, migration.migrate(AuthMigrationService.Source.JPREMIUM, source, "", "").join());
            assertEquals(4, migration.lastReport().existing());
        }
    }

    @Test
    void libreLoginBcryptIsAssembledFromHashAndSalt(@TempDir Path dir) throws Exception {
        String source = "jdbc:sqlite:" + dir.resolve("ll.db");
        // $2a$04$<22 соль><31 хеш>
        String full = BCrypt.withDefaults().hashToString(4, "secret123".toCharArray());
        try (Connection connection = DriverManager.getConnection(source); Statement sql = connection.createStatement()) {
            sql.execute("CREATE TABLE librepremium_data(uuid TEXT, premium_uuid TEXT, hashed_password TEXT, salt TEXT,"
                + " algo TEXT, last_nickname TEXT, joined TIMESTAMP, last_seen TIMESTAMP, ip TEXT, last_authentication TIMESTAMP)");
            sql.execute("INSERT INTO librepremium_data VALUES('" + UUID.randomUUID() + "', NULL, '04$" + full.substring(29)
                + "', '" + full.substring(7, 29) + "', 'BCrypt-2A', 'Libre', 1000000, 2000000, '1.2.3.4', NULL)");
            sql.execute("INSERT INTO librepremium_data VALUES('" + UUID.randomUUID() + "', '" + UUID.randomUUID()
                + "', 'x', 'y', 'Argon-2ID', 'Argon', 1000000, 2000000, NULL, NULL)");
        }
        try (JdbcAuthRepository target = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             AuthMigrationService migration = new AuthMigrationService(target)) {
            assertEquals(2, migration.migrate(AuthMigrationService.Source.LIBRELOGIN, source, "", "").join());
            assertTrue(passwordWorks(target, "libre"));
            assertFalse(target.findByUsername("argon").orElseThrow().premium());
            assertEquals(java.util.List.of("Argon"), migration.lastReport().noPassword());
        }
    }
}
