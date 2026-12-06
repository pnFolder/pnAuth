package ru.privatenull.pnauth.scout;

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
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

/** Следопыт должен сам разбирать известные схемы и не переносить, пока пароль не проверен. */
class ScoutTest {
    private static String hex(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private static String database(Path dir, String name, String... statements) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve(name);
        try (Connection connection = DriverManager.getConnection(url); Statement sql = connection.createStatement()) {
            for (String statement : statements) {
                sql.execute(statement);
            }
        }
        return url;
    }

    private static String column(Scout scout, ScoutRole role) {
        Scout.Field field = scout.fields().get(role);
        return field == null ? null : field.column();
    }

    @Test
    void understandsFilesFoldersAndAddresses(@TempDir Path dir) throws Exception {
        database(dir, "auth.db", "CREATE TABLE a(x TEXT)");
        assertTrue(ScoutAddress.resolve(dir.toString(), "", "").url().startsWith("jdbc:sqlite:"));
        ScoutAddress server = ScoutAddress.resolve("mysql://root:p%40ss@localhost:3306/auth", "", "");
        assertEquals("jdbc:mysql://localhost:3306/auth", server.url());
        assertEquals("p@ss", server.password());
        assertEquals("jdbc:postgresql://db/auth", ScoutAddress.resolve("postgres://db/auth", "", "").url());
        assertEquals("mongodb://localhost/auth", ScoutAddress.resolve("mongodb://localhost/auth", "", "").url());
        assertEquals(ScoutAddress.Problem.NO_FILE, refusal(dir.resolve("typo.db").toString()));
        assertFalse(java.nio.file.Files.exists(dir.resolve("typo.db")), "a typo must not create a database");
    }

    private static ScoutAddress.Problem refusal(String input) {
        return org.junit.jupiter.api.Assertions.assertThrows(ScoutAddress.Refused.class,
            () -> ScoutAddress.resolve(input, "", "")).problem();
    }

    @Test
    void readsMongoExportCsvAndYamlPerPlayer(@TempDir Path dir) throws Exception {
        String bcrypt = BCrypt.withDefaults().hashToString(4, "secret123".toCharArray());
        Path export = dir.resolve("users.json");
        java.nio.file.Files.writeString(export, "{\"_id\":{\"$oid\":\"65a1\"},\"username\":\"Steve\",\"password\":\"" + bcrypt
            + "\",\"regDate\":{\"$date\":\"2026-01-02T10:00:00Z\"}}\n{\"username\":\"Alex\",\"password\":\"" + bcrypt + "\"}\n");
        Path csv = dir.resolve("users.csv");
        java.nio.file.Files.writeString(csv, "nickname;password\n\"Steve\";" + bcrypt + "\n");
        Path players = java.nio.file.Files.createDirectories(dir.resolve("plugin/players"));
        java.nio.file.Files.writeString(players.resolve("Steve.yml"), "password: '" + bcrypt + "'\nip: 1.2.3.4\n");
        java.nio.file.Files.writeString(players.resolve("Alex.yml"), "password: '" + bcrypt + "'\nip: 5.6.7.8\n");

        for (Path input : new Path[] {export, csv, dir.resolve("plugin")}) {
            Scout scout = Scout.look(ScoutAddress.resolve(input.toString(), "", ""));
            assertEquals("password", column(scout, ScoutRole.PASSWORD), input.toString());
            assertTrue(scout.test("steve", "secret123"), input.toString());
        }
        Scout scout = Scout.look(ScoutAddress.resolve(export.toString(), "", ""));
        assertTrue(scout.test("steve", "secret123"));
        scout.fields().forEach((role, field) -> scout.set(role, field.column()));
        assertTrue(scout.test("steve", "secret123"));
        try (JdbcAuthRepository target = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             AuthMigrationService migration = new AuthMigrationService(target)) {
            assertEquals(2, scout.transfer(migration, false).join());
            assertEquals(java.time.Instant.parse("2026-01-02T10:00:00Z").toEpochMilli(),
                target.findByUsername("steve").orElseThrow().registeredAt());
        }
        var document = new org.bson.Document("_id", new org.bson.types.ObjectId()).append("login", "Steve")
            .append("auth", new org.bson.Document("hash", "x"));
        assertEquals("x", MongoSource.row(document).get("auth.hash"));
    }

    @Test
    void readsAuthMeAndImportsAfterThePasswordTest(@TempDir Path dir) throws Exception {
        String first = "$SHA$ab12cd34$" + hex(hex("secret123") + "ab12cd34");
        String second = "$SHA$99ff00aa$" + hex(hex("other-pass") + "99ff00aa");
        String url = database(dir, "am.db",
            "CREATE TABLE settings(k TEXT, v TEXT)",
            "CREATE TABLE authme(id INTEGER, username TEXT, realname TEXT, password TEXT, ip TEXT, lastlogin BIGINT, regip TEXT,"
                + " regdate BIGINT)",
            "INSERT INTO authme VALUES(1,'steve','Steve','" + first + "','1.2.3.4',1700000000000,'1.2.3.4',1600000000000)",
            "INSERT INTO authme VALUES(2,'alex','Alex','" + second + "','5.6.7.8',1700000001000,'5.6.7.8',1600000001000)");

        Scout scout = Scout.look(url, "", "");

        assertEquals("authme", scout.tableName());
        assertEquals("username", column(scout, ScoutRole.NAME));
        assertEquals("password", column(scout, ScoutRole.PASSWORD));
        assertEquals("regip", column(scout, ScoutRole.REGISTERED_IP));
        assertEquals("ip", column(scout, ScoutRole.LAST_IP));
        assertEquals("regdate", column(scout, ScoutRole.REGISTERED_AT));
        assertEquals("lastlogin", column(scout, ScoutRole.LAST_LOGIN));
        assertFalse(scout.ready(), "no import before the password test");
        assertFalse(scout.test("steve", "wrong"));
        assertTrue(scout.test("Steve", "secret123"));
        scout.fields().forEach((role, field) -> scout.set(role, field.column()));
        assertTrue(scout.test("steve", "secret123"));
        assertTrue(scout.ready());

        try (JdbcAuthRepository target = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "");
             AuthMigrationService migration = new AuthMigrationService(target)) {
            assertEquals(2, scout.transfer(migration, false).join());
            assertTrue(PasswordHasher.matches("other-pass", target.findByUsername("alex").orElseThrow().passwordHash()));
            assertEquals("5.6.7.8", target.findByUsername("alex").orElseThrow().lastIp());
        }
    }

    @Test
    void findsUnusualNamesWithASeparateSalt(@TempDir Path dir) throws Exception {
        String url = database(dir, "own.db",
            "CREATE TABLE auth_accounts(player_name TEXT, pwd TEXT, pass_salt TEXT, account_uuid TEXT)",
            "INSERT INTO auth_accounts VALUES('Steve','" + hex("secret123" + "qwerty12") + "','qwerty12','" + UUID.randomUUID() + "')",
            "INSERT INTO auth_accounts VALUES('Alex','" + hex("x" + "asdfgh34") + "','asdfgh34','" + UUID.randomUUID() + "')");

        Scout scout = Scout.look(url, "", "");

        assertEquals("player_name", column(scout, ScoutRole.NAME));
        assertEquals("pwd", column(scout, ScoutRole.PASSWORD));
        assertEquals("pass_salt", column(scout, ScoutRole.SALT));
        assertEquals("account_uuid", column(scout, ScoutRole.UUID));
        assertTrue(scout.test("steve", "secret123"));
        assertEquals(PasswordRecipe.SHA256_PASSWORD_SALT, scout.recipe());
    }

    @Test
    void readsNLoginAndLibreLoginShapes(@TempDir Path dir) throws Exception {
        String bcrypt = BCrypt.withDefaults().hashToString(4, "secret123".toCharArray());
        Scout nlogin = Scout.look(database(dir, "nl.db",
            "CREATE TABLE nlogin(last_name TEXT, password TEXT, last_ip TEXT, last_seen TEXT, creation_date TEXT)",
            "INSERT INTO nlogin VALUES('Steve','" + bcrypt + "','1.1.1.1','2026-01-02 10:00:00','2025-01-02 10:00:00')"), "", "");
        assertEquals("last_name", column(nlogin, ScoutRole.NAME));
        assertEquals("password", column(nlogin, ScoutRole.PASSWORD));
        assertTrue(nlogin.test("steve", "secret123"));

        Scout libre = Scout.look(database(dir, "ll.db",
            "CREATE TABLE librepremium_data(uuid TEXT, hashed_password TEXT, salt TEXT, algo TEXT, last_nickname TEXT)",
            "INSERT INTO librepremium_data VALUES('" + UUID.randomUUID() + "','04$" + bcrypt.substring(29) + "','"
                + bcrypt.substring(7, 29) + "','BCrypt-2A','Steve')"), "", "");
        assertEquals("last_nickname", column(libre, ScoutRole.NAME));
        assertEquals("hashed_password", column(libre, ScoutRole.PASSWORD));
        assertEquals("salt", column(libre, ScoutRole.SALT));
        assertTrue(libre.test("Steve", "secret123"));
    }
}
