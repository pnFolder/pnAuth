package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
        assertEquals(1, registrations.size());
        assertTrue(
                registrations.get(0).getSecretPaths().containsAll(
                        List.of(
                                "database.password",
                                "database.mysql.password",
                                "external-verification.telegram.bot-token",
                                "external-verification.discord.webhook-url",
                                "cluster.hub.client-secret",
                                "cluster.redis.uri"
                        )
                )
        );
        String contents = Files.readString(file);
        closeConfigurations();
        assertFalse(config.document().isLoaded());
        assertTrue(registrations.isEmpty());
        assertEquals(contents, Files.readString(file));
    }

    @Test
    void createsReadableDefaultConfiguration(@TempDir Path directory) throws Exception {
        AuthConfig config = loadConfig(directory.resolve("config.yml"));

        assertEquals("ru", config.locale());
        assertTrue(config.storage().url().endsWith("auth.db"));
        assertTrue(config.security().isUsernameValid("Player_123"));
        assertFalse(config.security().isUsernameValid("bad name"));
        assertFalse(config.security().isPasswordValid("1234567"));
        assertTrue(config.proxy().requireServerAuth());
        String generated = Files.readString(directory.resolve("config.yml"));
        assertTrue(generated.contains("servers:"));
        assertTrue(generated.contains("security:"));
        assertTrue(generated.contains("Поддерживаемые значения: ru, en"));
        assertTrue(generated.contains("limbo:"));
        assertTrue(generated.contains("messages:"));
        assertTrue(generated.contains("processing-title:"));
        assertTrue(generated.contains("reopen-on-failure:"));
        assertEquals(ProcessingTitleSettings.Type.GRADIENT, config.processingTitle().animation().type());
        assertEquals(48, config.processingTitle().animation().frameCount());
        assertEquals(100L, config.processingTitle().timings().frameInterval().toMillis());
        assertFalse(config.features().dialogs().reopenOnFailure());
        assertEquals(MessageFormat.MINI_MESSAGE, config.messageFormat());
    }

    @Test
    void configManagerCreatesDocumentedConfigurationAndNeverRewritesExistingFile(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        PnAuthConfiguration manager = configuration(configFile);

        AuthConfig created = manager.load();
        String generated = Files.readString(configFile);

        assertEquals("ru", created.locale());
        assertTrue(generated.contains("config-version"));
        assertTrue(generated.contains("Версия схемы"));
        try (Stream<Path> files = Files.list(directory)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }

        String edited = "locale: en\nmessages:\n  format: PLAIN\n";
        Files.writeString(configFile, edited);
        AuthConfig updated = manager.load();

        assertEquals("en", updated.locale());
        assertEquals(MessageFormat.PLAIN, updated.messageFormat());
        assertEquals(edited, Files.readString(configFile));
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")));
    }

    @Test
    void legacyMigrationKeepsUnknownValuesAndThenLeavesTheFileStable(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String original = """
                # This comment and the custom ordering must survive every reload.
                locale: en
                config-version: 2
                unknown-extension-setting: keep-me
                servers:
                  backend-server: custom-hub
                  auth-server: custom-auth
                """.stripTrailing();
        Files.writeString(configFile, original);
        PnAuthConfiguration manager = configuration(configFile);

        manager.load();
        String migrated = Files.readString(configFile);
        assertTrue(migrated.contains("unknown-extension-setting: keep-me"));
        try (Stream<Path> files = Files.list(directory)) {
            assertTrue(files.filter(path -> path.getFileName().toString().endsWith(".bak"))
                    .anyMatch(path -> readString(path).stripTrailing().equals(original.stripTrailing())));
        }

        for (int i = 0; i < 5; i++) {
            AuthConfig loaded = manager.load();
            assertEquals(List.of("custom-auth"), loaded.proxy().authServers());
            assertEquals(List.of("custom-hub"), loaded.proxy().backendServers());
            assertEquals(migrated, Files.readString(configFile));
        }

        try (Stream<Path> files = Files.list(directory)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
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
    void appliesOlderSchemaDefaultsWithoutRewritingUserFile(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String original = "config-version: 1\nlocale: en\n";
        Files.writeString(configFile, original);

        AuthConfig loaded = configuration(configFile).load();

        assertEquals("en", loaded.locale());
        assertEquals(original, Files.readString(configFile));
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")));
    }

    @Test
    void suppliesMissingRuntimeDefaultsWithoutRepairingUserFile(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String original = """
                config-version: 3
                locale: en
                features:
                  totp:
                    setup-lifetime-seconds: 300
                """.stripTrailing();
        Files.writeString(configFile, original);

        AuthConfig loaded = configuration(configFile).load();

        assertFalse(loaded.features().restoreSessionOnSameIp());
        assertEquals(original, Files.readString(configFile));
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")));
    }

    @Test
    void readsCustomUsernameRule(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
                configFile,
                """
                locale: en
                messages:
                  format: MINI_MESSAGE
                database:
                  type: SQLITE
                  file: auth.db
                validation:
                  username-pattern: '^player_[0-9]+$'
                """.stripTrailing()
        );

        AuthConfig config = loadConfig(configFile);

        assertEquals("en", config.locale());
        assertEquals(MessageFormat.MINI_MESSAGE, config.messageFormat());
        assertTrue(config.security().isUsernameValid("player_42"));
        assertFalse(config.security().isUsernameValid("Player_42"));
    }

    @Test
    void rejectsUnsupportedLocale(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(configFile, "locale: de\n");

        IOException error = assertThrows(IOException.class, () -> loadConfig(configFile));

        assertTrue(error.getMessage() != null && error.getMessage().contains("Supported locales: ru, en"));
    }

    @Test
    void allowsDisablingAuthenticationReminders(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(configFile, "features:\n  session:\n    reminder-seconds: 0\n");

        AuthConfig config = loadConfig(configFile);

        assertTrue(config.features().reminderInterval().isZero());
    }

    @Test
    void buildsDriverSpecificTlsDatabaseUrls(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
                configFile,
                """
                database:
                  type: MYSQL
                  mysql:
                    host: db.example.test
                    port: 3306
                    database: pnauth
                    use-ssl: true
                    server-timezone: UTC
                """.stripTrailing()
        );
        assertTrue(loadConfig(configFile).storage().url().contains("sslMode=VERIFY_IDENTITY"));

        Files.writeString(
                configFile,
                """
                database:
                  type: POSTGRESQL
                  postgresql:
                    host: db.example.test
                    port: 5432
                    database: pnauth
                    use-ssl: true
                """.stripTrailing()
        );
        String postgresUrl = loadConfig(configFile).storage().url();
        assertTrue(postgresUrl.contains("sslmode=verify-full"));
        assertFalse(postgresUrl.contains("serverTimezone"));
    }

    @Test
    void migratesLegacyForkedPicoLimboDownload(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
                configFile,
                """
                limbo:
                  download-base-url: "https://github.com/pnFolder/PicoLimbo/releases/download/v1.13.2-pn.2%2Bmc26.2/"
                  download-sha-256: "701ad39c987e01edc659198d166e91d91a3182b8ae7df3bcc7c8366629089e13"
                """.stripTrailing()
        );

        AuthConfig config = loadConfig(configFile);

        assertEquals(LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL, config.limbo().downloadBaseUrl());
        assertEquals(LimboSettings.OFFICIAL_DOWNLOAD_SHA256, config.limbo().downloadSha256());
        String persisted = Files.readString(configFile);
        assertTrue(persisted.contains("github.com/pnFolder/PicoLimbo"));
        assertFalse(persisted.contains("github.com/Quozul/PicoLimbo"));
    }

    private static String readString(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
