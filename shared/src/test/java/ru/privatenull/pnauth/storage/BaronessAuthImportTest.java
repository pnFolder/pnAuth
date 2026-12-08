package ru.privatenull.pnauth.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.favre.lib.crypto.bcrypt.BCrypt;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.security.password.PasswordHasher;

/**
 * Пароли из BaronessAuth (bcrypt, SHA256 без соли, SHA256-с-солью и цепочка LEGACY_COMPOSITE) должны
 * подходить после переноса. Таблица и формат колонки {@code PASSWORD} — см. {@code docs/baronessauth-hash-algorithms.md}.
 */
class BaronessAuthImportTest {
    private static final String PASSWORD = "secret123";

    private static String hex(String algorithm, byte[] value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(value));
    }

    private static String hex(String algorithm, String value) throws Exception {
        return hex(algorithm, value.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] tag(long value) {
        byte[] bytes = new byte[8];
        for (int i = 7; i >= 0; i--) {
            bytes[i] = (byte) (value & 0xFF);
            value >>>= 8;
        }
        return bytes;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] result = new byte[a.length + b.length];
        System.arraycopy(a, 0, result, 0, a.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }

    /** Tag 0 (GENERIC_BCRYPT): {@code [tag 8][utf8 MCF-строка]}. */
    private static byte[] genericBcrypt(String password) {
        String mcf = BCrypt.withDefaults().hashToString(4, password.toCharArray());
        return concat(tag(0), mcf.getBytes(StandardCharsets.UTF_8));
    }

    /** Tag 4 (PLAIN_SHA256): {@code [tag 8][utf8 hex(sha256(password))]}. */
    private static byte[] plainSha256(String password) throws Exception {
        return concat(tag(4), hex("SHA-256", password).getBytes(StandardCharsets.UTF_8));
    }

    /** Tag 8 (GENERIC_SALTED_SHA256): {@code [tag 8][writeUTF(соль)][writeUTF(hex(sha256(hex(sha256(password))+соль)))]}. */
    private static byte[] genericSaltedSha256(String password, String salt) throws Exception {
        String hash = hex("SHA-256", (hex("SHA-256", password) + salt).getBytes(StandardCharsets.UTF_8));
        return concat(tag(8), writeUtf(salt, hash));
    }

    /** Tag 6 (LEGACY_COMPOSITE): соль, затем SALT(1), SHA256(8) по нумерации BaronessAuth. */
    private static byte[] legacyComposite(String password, String salt) throws Exception {
        String afterSalt = password + salt;
        String expected = hex("SHA-256", afterSalt);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DataOutputStream data = new DataOutputStream(out)) {
            data.writeUTF(salt);
            data.writeUTF(expected);
            data.writeInt(2);
            data.writeInt(1); // SALT
            data.writeInt(8); // SHA256
        }
        return concat(tag(6), out.toByteArray());
    }

    private static byte[] writeUtf(String... values) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DataOutputStream data = new DataOutputStream(out)) {
            for (String value : values) {
                data.writeUTF(value);
            }
        }
        return out.toByteArray();
    }

    private static boolean passwordWorks(AuthRepository repository, String name) {
        return PasswordHasher.matches(PASSWORD, repository.findByUsername(name).orElseThrow().passwordHash());
    }

    @Test
    void baronessAuthPasswordFormatsAreUnderstood(@TempDir Path dir) throws Exception {
        String source = "jdbc:sqlite:" + dir.resolve("baj.db");
        UUID bcryptId = UUID.randomUUID();
        UUID shaId = UUID.randomUUID();
        UUID saltedId = UUID.randomUUID();
        UUID chainId = UUID.randomUUID();
        try (Connection connection = DriverManager.getConnection(source); Statement sql = connection.createStatement()) {
            sql.execute("CREATE TABLE \"BARONESSAUTH_PROFILES\"(\"ID\" INTEGER PRIMARY KEY, \"UUID\" TEXT, \"NAME\" TEXT,"
                + " \"PASSWORD\" BLOB, \"PREMIUM\" INTEGER)");
            sql.execute("CREATE TABLE \"BARONESSAUTH_LOGINS\"(\"ID\" INTEGER PRIMARY KEY, \"PROFILE_ID\" INTEGER,"
                + " \"ADDRESS\" INTEGER, \"date\" TIMESTAMP)");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO \"BARONESSAUTH_PROFILES\" VALUES(?, ?, ?, ?, ?)")) {
                Object[][] rows = {
                    {1, bcryptId.toString(), "Bcrypt", genericBcrypt(PASSWORD), 0},
                    {2, shaId.toString(), "Sha", plainSha256(PASSWORD), 1},
                    {3, saltedId.toString(), "Salted", genericSaltedSha256(PASSWORD, "ab12"), 0},
                    {4, chainId.toString(), "Chain", legacyComposite(PASSWORD, "cd34"), 0},
                };
                for (Object[] row : rows) {
                    insert.setInt(1, (Integer) row[0]);
                    insert.setString(2, (String) row[1]);
                    insert.setString(3, (String) row[2]);
                    insert.setBytes(4, (byte[]) row[3]);
                    insert.setInt(5, (Integer) row[4]);
                    insert.executeUpdate();
                }
            }
            try (PreparedStatement login = connection.prepareStatement(
                    "INSERT INTO \"BARONESSAUTH_LOGINS\" VALUES(?, ?, ?, ?)")) {
                login.setInt(1, 1);
                login.setInt(2, 1);
                login.setInt(3, 0x01020304);
                login.setNull(4, Types.TIMESTAMP);
                login.executeUpdate();
            }
        }
        try (JdbcAuthRepository target = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             AuthMigrationService migration = new AuthMigrationService(target)) {
            assertEquals(4, migration.migrate(AuthMigrationService.Source.BARONESSAUTH, source, "", "").join());

            assertEquals(bcryptId, target.findByUsername("bcrypt").orElseThrow().uniqueId());
            assertTrue(passwordWorks(target, "bcrypt"));
            assertTrue(passwordWorks(target, "sha"));
            assertTrue(passwordWorks(target, "salted"));
            assertTrue(passwordWorks(target, "chain"));
            assertTrue(target.findByUsername("sha").orElseThrow().premium());
            assertEquals("1.2.3.4", target.findByUsername("bcrypt").orElseThrow().lastIp());
        }
    }
}
