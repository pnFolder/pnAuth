package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.LimboSettings;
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
            assertEquals("ru", config.document().getValue().locale);
            assertEquals(invalid, Files.readString(file));
        }
        Files.writeString(file, "locale: en\n");
        assertEquals("en", config.reload().locale());
        assertEquals("en", config.document().getValue().locale);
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
        assertEquals("ru", config.document().getValue().locale);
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
        assertEquals(proxyFiles + MessageLayout.FILES.size(), registrations.size());
        assertTrue(secretPaths("database.yml").contains("connection.password"));
        assertTrue(secretPaths("network.yml").containsAll(
            List.of("cluster.hub.client-secret", "cluster.redis.uri", "proxy.address")));
        assertTrue(secretPaths("messengers.yml").containsAll(List.of("telegram.token", "vk.token", "discord.token")));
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
        assertTrue(config.storage().url().endsWith("auth.db"));
        assertTrue(config.security().isUsernameValid("Player_123"));
        assertFalse(config.security().isUsernameValid("bad name"));
        assertFalse(config.security().isPasswordValid("1234567"));
        assertTrue(config.proxy().requireServerAuth());
        assertTrue(config.security().passwordRules().forbidCommon());
        assertFalse(config.features().dialogs().reopenOnFailure());
        assertEquals(MessageFormat.MINI_MESSAGE, config.messageFormat());

        Set<String> top;
        try (Stream<Path> files = Files.list(directory)) {
            top = files.map(path -> path.getFileName().toString()).collect(Collectors.toSet());
        }
        for (ConfigLayout.File file : ConfigLayout.FILES) {
            assertEquals(!file.paperOnly(), top.contains(file.path()), file.path());
        }
        for (String old : List.of("security", "methods", "system", "network", "messengers", "messages", "old-config")) {
            assertFalse(top.contains(old), old + " " + top);
        }
        for (MessageLayout.TextFile text : MessageLayout.FILES) {
            assertTrue(Files.isRegularFile(directory.resolve(text.path())), text.path());
        }
        String main = Files.readString(directory.resolve("config.yml"));
        assertTrue(main.startsWith("# pnAuth: главные настройки."), main);
        assertFalse(main.contains("config-version"), main);
        assertFalse(main.contains("texts:"), main);
        assertTrue(main.contains("timeout: 3m"), main);
        assertTrue(main.contains("interface:"), main);
        String commands = Files.readString(directory.resolve("commands.yml"));
        assertTrue(commands.contains("cooldown: 700ms"), commands);
        assertEquals(1, commands.split("cooldown   —", -1).length - 1, "описание полей один раз в шапке");
        String security = Files.readString(directory.resolve("security.yml"));
        assertTrue(security.contains("check-on-register: true") && security.contains("lockout: 1m"), security);
    }

    @Test
    void numberWithoutUnitIsSeconds(@TempDir Path directory) throws Exception {
        Files.writeString(directory.resolve("login-methods.yml"), "totp:\n  lockout: 90\n");
        AuthConfig config = loadConfig(directory.resolve("config.yml"));
        assertEquals(90, config.features().totpLockoutDuration().toSeconds());
    }

    @Test
    void addsMissingFieldsWithoutOverwritingEdits(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        PnAuthConfiguration manager = configuration(configFile);
        manager.load();
        try (Stream<Path> files = Files.list(directory)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }

        Files.writeString(configFile, "# моя заметка\nlocale: en\ntext-format: PLAIN\n");
        AuthConfig updated = manager.load();

        assertEquals("en", updated.locale());
        assertEquals(MessageFormat.PLAIN, updated.messageFormat());
        String synced = Files.readString(configFile);
        assertTrue(synced.contains("# моя заметка"));
        assertTrue(synced.contains("locale: en"));
        assertTrue(synced.contains("text-format: PLAIN"));
        assertTrue(synced.contains("bossbar:"));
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
    void release133SingleConfigMovesToNewLayout(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(configFile, """
                # This comment belongs to the old file.
                locale: en
                config-version: 2
                database:
                  type: SQLITE
                  file: old.db
                servers:
                  backend-server: custom-hub
                  auth-server: custom-auth
                security:
                  password:
                    min-length: 10
                  hashing:
                    algorithm: BCRYPT
                features:
                  totp:
                    enabled: false
                    setup-lifetime-seconds: 420
                  session:
                    reminder-seconds: 0
                validation:
                  username-pattern: '^player_[0-9]+$'
                ui:
                  actionbar: true
                access:
                  block-horizontal-movement: false
                """);
        PnAuthConfiguration manager = configuration(configFile);
        AuthConfig loaded = manager.load();

        assertEquals("en", loaded.locale());
        assertTrue(loaded.storage().url().endsWith("old.db"), loaded.storage().url());
        assertFalse(loaded.security().isPasswordValid("123456789"));
        assertTrue(loaded.security().isPasswordValid("1234567890"));
        assertEquals(List.of("custom-auth"), loaded.proxy().authServers());
        assertEquals(List.of("custom-hub"), loaded.proxy().backendServers());
        assertFalse(loaded.features().totpEnabled());
        assertEquals(420L, loaded.features().totpSetupLifetime().toSeconds());
        assertTrue(loaded.features().reminderInterval().isZero());
        assertTrue(loaded.security().isUsernameValid("player_42"));
        assertTrue(loaded.features().actionBarEnabled());
        assertFalse(loaded.access().blockHorizontalMovement());

        String main = Files.readString(configFile);
        assertFalse(main.contains("config-version") || main.contains("database:") || main.contains("security:"), main);
        assertTrue(main.contains("actionbar: true"), main);
        assertTrue(Files.readString(directory.resolve("security.yml")).contains("BCRYPT"));
        assertTrue(Files.readString(directory.resolve("login-methods.yml")).contains("setup-time: 7m"));
        assertTrue(Files.readString(directory.resolve("old-config/config.yml.before-split")).contains("min-length: 10"));
        assertFalse(Files.exists(directory.resolve("security")));

        String settled = Files.readString(configFile);
        for (int i = 0; i < 3; i++) {
            manager.reload();
            assertEquals(settled, Files.readString(configFile));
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
        Path database = directory.resolve("database.yml");
        Files.writeString(database, """
                type: MYSQL
                connection:
                  host: db.example.test
                  database: pnauth
                """);
        String mysql = loadConfig(configFile).storage().url();
        assertTrue(mysql.contains("sslMode=VERIFY_IDENTITY") && mysql.contains(":3306/"), mysql);

        Files.writeString(database, """
                type: POSTGRESQL
                connection:
                  host: db.example.test
                  database: pnauth
                """);
        String postgresUrl = loadConfig(configFile).storage().url();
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

        assertEquals(LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL, config.limbo().downloadBaseUrl());
        assertEquals(LimboSettings.OFFICIAL_DOWNLOAD_SHA256, config.limbo().downloadSha256());
    }

    @Test
    void loadsBossBarTimerSettingsWithDefaultsAndCustomValues(@TempDir Path directory) throws Exception {
        Path defaultsDir = directory.resolve("defaults");
        Files.createDirectories(defaultsDir);
        AuthConfig defaults = loadConfig(defaultsDir.resolve("config.yml"));
        assertFalse(defaults.features().bossBar().enabled());
        assertEquals(BossBarColor.GREEN, defaults.features().bossBar().color());
        assertEquals(BossBarOverlay.PROGRESS, defaults.features().bossBar().overlay());
        assertTrue(defaults.features().bossBar().dynamicColor());

        Path customDir = directory.resolve("custom");
        Files.createDirectories(customDir);
        Path customFile = customDir.resolve("config.yml");
        Files.writeString(customFile, """
            interface:
              bossbar:
                enabled: true
                color: RED
                overlay: NOTCHED_10
                dynamic-color: false
            """);
        AuthConfig custom = loadConfig(customFile);
        assertTrue(custom.features().bossBar().enabled());
        assertEquals(BossBarColor.RED, custom.features().bossBar().color());
        assertEquals(BossBarOverlay.NOTCHED_10, custom.features().bossBar().overlay());
        assertFalse(custom.features().bossBar().dynamicColor());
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
