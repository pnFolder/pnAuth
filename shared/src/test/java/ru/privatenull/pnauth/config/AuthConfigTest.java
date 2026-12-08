package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.files.LimboFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthConfigTest extends ConfigTestSupport {
    @Test
    void invalidReloadRetainsTheLastValidatedLibraryValue(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("config.yml");
        PnAuthConfiguration config = configuration(file);
        config.load();
        for (String invalid : List.of("locale: [broken", "locale: unknown-locale\n")) {
            Files.writeString(file, invalid);
            assertThrows(IOException.class, config::reload);
            assertEquals("ru", config.document().getValue().LOCALE);
            assertEquals(invalid, Files.readString(file));
        }
        Files.writeString(file, "locale: en\n");
        assertEquals("en", config.reload().locale());
        assertEquals("en", config.document().getValue().LOCALE);
    }

    @Test
    void nativeValidationAlsoPreservesTheLastLibraryValue(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("config.yml");
        PnAuthConfiguration config = configuration(file, loaded -> {
            if ("en".equals(loaded.locale())) {
                throw new IllegalArgumentException("Native target unavailable");
            }
        });
        config.load();
        Files.writeString(file, "locale: en\n");
        assertThrows(IOException.class, config::reload);
        assertEquals("ru", config.document().getValue().LOCALE);
    }

    @Test
    void registeredFileHasSecretMetadataAndFollowsScopeLifetime(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("config.yml");
        PnAuthConfiguration config = configuration(file);
        config.load();
        assertEquals("pnauth-test", config.document().getId().getPlugin().getValue());
        assertEquals("main", config.document().getId().getModule().getValue());
        assertEquals("config.yml", config.document().getId().getPath());
        long proxyFiles = ConfigLayout.FILES.stream().filter(f -> !f.paperOnly()).count();
        assertEquals(proxyFiles, registrations.size());
        assertTrue(secretPaths("config.yml").contains("database.connection.password"));
        assertTrue(secretPaths("config.yml").containsAll(
            List.of("network.cluster.hub.client-secret", "network.cluster.redis.uri", "network.proxy.address")));
        for (String bot : List.of("telegram", "vk", "discord")) {
            assertTrue(secretPaths("messengers/" + bot + ".yml").contains("bot.token"), bot);
        }
        String contents = Files.readString(file);
        closeConfigurations();
        assertFalse(config.document().isLoaded());
        assertTrue(registrations.isEmpty());
        assertEquals(contents, Files.readString(file));
    }

    @Test
    void freshFolderCreatesNewLayout(@TempDir Path directory) throws Exception {
        AuthConfig config = loadConfig(directory.resolve("config.yml"));

        assertEquals("ru", config.locale());
        assertTrue(config.files().database.address(directory).url().endsWith("auth.db"));
        assertTrue(config.security().NICKNAME.matches("Player_123"));
        assertFalse(config.security().NICKNAME.matches("bad name"));
        assertFalse(config.security().PASSWORD.isValid("1234567"));
        assertTrue(config.files().servers.REQUIRE_AUTH_BEFORE_SERVER);
        assertTrue(config.security().PASSWORD.FORBID_COMMON);
        assertFalse(config.files().main.INTERFACE.DIALOGS.REOPEN_ON_FAILURE);
        assertEquals(MessageFormat.MINI_MESSAGE, config.messageFormat());

        for (ConfigLayout.File file : ConfigLayout.FILES) {
            assertEquals(!file.paperOnly(), Files.isRegularFile(directory.resolve(file.path())), file.path());
        }
        for (String old : List.of("texts", "database.yml", "messengers.yml", "old-config")) {
            assertFalse(Files.exists(directory.resolve(old)), old);
        }
        String main = Files.readString(directory.resolve("config.yml"));
        assertTrue(main.startsWith("# pnAuth: главный файл"), main);
        assertTrue(main.contains("config-version: 1"), main);
        String password = Files.readString(directory.resolve("login/password.yml"));
        assertTrue(password.contains("timeout: 3m") && password.contains("cooldown: 700ms"), password);
        String security = Files.readString(directory.resolve("protection/passwords.yml"));
        assertTrue(security.contains("check-on-register: true") && security.contains("lockout: 1m"), security);
    }

    @Test
    void numberWithoutUnitIsSeconds(@TempDir Path directory) throws Exception {
        Files.createDirectories(directory.resolve("login"));
        Files.writeString(directory.resolve("login/2fa.yml"), "totp:\n  lockout: 90\n");
        AuthConfig config = loadConfig(directory.resolve("config.yml"));
        assertEquals(90, config.files().methods.TOTP.LOCKOUT.toSeconds());
    }

    @Test
    void addsMissingFieldsWithoutOverwritingEdits(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        PnAuthConfiguration manager = configuration(configFile);
        manager.load();
        try (Stream<Path> files = Files.list(directory)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }

        Files.writeString(configFile, "## моя заметка\nlocale: en\ntext-format: PLAIN\n");
        AuthConfig updated = manager.load();

        assertEquals("en", updated.locale());
        assertEquals(MessageFormat.PLAIN, updated.messageFormat());
        String synced = Files.readString(configFile);
        assertTrue(synced.contains("# моя заметка"));
        assertTrue(synced.contains("locale: en"));
        assertTrue(synced.contains("text-format: PLAIN"));
        assertTrue(synced.contains("database:"));
        assertEquals("en", manager.load().locale());
        assertEquals(synced, Files.readString(configFile));
    }

    @Test
    void invalidYamlFailsWithoutTouchingSourceOrLeavingTemporaryFiles(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String invalid = "locale: [this is not closed\n";
        Files.writeString(configFile, invalid);

        assertThrows(IOException.class, () -> configuration(configFile).load());

        assertEquals(invalid, Files.readString(configFile));
        try (Stream<Path> files = Files.list(directory)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
    }


    @Test
    void rejectsUnsupportedLocale(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(configFile, "locale: de\n");

        IOException error = assertThrows(IOException.class, () -> loadConfig(configFile));

        assertTrue(error.getMessage() != null && error.getMessage().contains("Доступные значения: ru, en"));
        assertFalse(error.getMessage().contains("Invalid pnAuth configuration"));
    }

    @Test
    void buildsDriverSpecificTlsDatabaseUrls(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Path database = configFile;
        Files.writeString(database, """
                database:
                  type: MYSQL
                  connection:
                    host: db.example.test
                    database: pnauth
                """);
        String mysql = loadConfig(configFile).files().database.address(configFile.getParent()).url();
        assertTrue(mysql.contains("sslMode=VERIFY_IDENTITY") && mysql.contains(":3306/"), mysql);

        Files.writeString(database, """
                database:
                  type: POSTGRESQL
                  connection:
                    host: db.example.test
                    database: pnauth
                """);
        String postgresUrl = loadConfig(configFile).files().database.address(configFile.getParent()).url();
        assertTrue(postgresUrl.contains("sslmode=verify-full") && postgresUrl.contains(":5432/"), postgresUrl);
        assertFalse(postgresUrl.contains("serverTimezone"));
    }

    @Test
    void migratesLegacyForkedPicoLimboDownload(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("limbo.yml"), """
                download-base-url: "https://github.com/pnFolder/PicoLimbo/releases/download/v1.13.2-pn.2%2Bmc26.2/"
                download-sha-256: "701ad39c987e01edc659198d166e91d91a3182b8ae7df3bcc7c8366629089e13"
                """);

        AuthConfig config = loadConfig(directory.resolve("config.yml"));

        assertEquals(LimboFile.OFFICIAL_DOWNLOAD_BASE_URL, config.files().limbo.DOWNLOAD_BASE_URL);
        assertEquals(LimboFile.OFFICIAL_DOWNLOAD_SHA256, config.files().limbo.DOWNLOAD_SHA256);
    }

    @Test
    void loadsBossBarTimerSettingsWithDefaultsAndCustomValues(@TempDir Path directory) throws Exception {
        Path defaultsDir = directory.resolve("defaults");
        Files.createDirectories(defaultsDir);
        AuthConfig defaults = loadConfig(defaultsDir.resolve("config.yml"));
        assertFalse(defaults.files().main.INTERFACE.BOSSBAR.ENABLED);
        assertEquals(BossBarColor.GREEN, defaults.files().main.INTERFACE.BOSSBAR.color());
        assertEquals(BossBarOverlay.PROGRESS, defaults.files().main.INTERFACE.BOSSBAR.overlay());
        assertTrue(defaults.files().main.INTERFACE.BOSSBAR.DYNAMIC_COLOR);

        Path customDir = directory.resolve("custom");
        Files.createDirectories(customDir);
        Path customFile = customDir.resolve("config.yml");
        Files.createDirectories(customDir.resolve("login"));
        Files.writeString(customDir.resolve("login/screen.yml"), """
            interface:
              bossbar:
                enabled: true
                color: RED
                overlay: NOTCHED_10
                dynamic-color: false
            """);
        AuthConfig custom = loadConfig(customFile);
        assertTrue(custom.files().main.INTERFACE.BOSSBAR.ENABLED);
        assertEquals(BossBarColor.RED, custom.files().main.INTERFACE.BOSSBAR.color());
        assertEquals(BossBarOverlay.NOTCHED_10, custom.files().main.INTERFACE.BOSSBAR.overlay());
        assertFalse(custom.files().main.INTERFACE.BOSSBAR.DYNAMIC_COLOR);
    }

    @Test
    void paperFileOnlyOnPaper(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        configuration(configFile, true).load();
        assertTrue(Files.isRegularFile(directory.resolve("paper.yml")));
    }

    private List<String> secretPaths(String path) {
        return registrations.stream()
                .filter(file -> file.getPath().replace('\\', '/').equals(path))
                .findFirst()
                .orElseThrow()
                .getSecretPaths()
                .stream()
                .toList();
    }
}
