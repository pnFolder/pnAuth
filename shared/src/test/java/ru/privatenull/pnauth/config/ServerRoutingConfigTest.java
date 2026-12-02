package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.config.settings.ServerTargetType;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerRoutingConfigTest extends ConfigTestSupport {
    @Test
    void generatesStructuredServerGroups(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");

        AuthConfig config = loadConfig(configFile);

        assertEquals(List.of("auth"), config.proxy().authServers());
        assertEquals(List.of("hub"), config.proxy().backendServers());
        assertEquals(100, config.proxy().serverLimits().get("auth"));
        assertEquals(200, config.proxy().serverLimits().get("hub"));

        String generated = Files.readString(configFile);
        assertTrue(generated.contains("auth:"));
        assertTrue(generated.contains("backend:"));
        assertTrue(generated.contains("server:"));
        assertTrue(generated.contains("online:"));
        assertFalse(generated.contains("type: SERVER"));
        assertFalse(generated.contains("type: LIMBO"));
        assertFalse(generated.contains("auth-server:"));
        assertFalse(generated.contains("backend-server:"));
    }

    @Test
    void readsMultipleAuthAndBackendTargets(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String currentConfig = """
                config-version: 13
                servers:
                  auth:
                    - server: auth-1
                      online: 80
                    - server: auth-2
                      online: 120
                  backend:
                    - server: lobby-1
                      online: 200
                    - server: lobby-2
                      online: 250
                  balancer-mode: LOWEST_LOAD_PERCENT
                  require-auth-before-server: true
                """.stripTrailing();
        Files.writeString(configFile, currentConfig);

        AuthConfig config = loadConfig(configFile);

        assertEquals(List.of("auth-1", "auth-2"), config.proxy().authServers());
        assertEquals(List.of("lobby-1", "lobby-2"), config.proxy().backendServers());
        assertEquals(80, config.proxy().serverLimits().get("auth-1"));
        assertEquals(120, config.proxy().serverLimits().get("auth-2"));
        assertEquals(200, config.proxy().serverLimits().get("lobby-1"));
        assertEquals(250, config.proxy().serverLimits().get("lobby-2"));
        assertTrue(config.proxy().isAuthServer("AUTH-2"));
        assertTrue(config.proxy().isBackendServer("Lobby-2"));
        assertEquals(currentConfig, Files.readString(configFile));
        assertFalse(Files.exists(configFile.resolveSibling("config.yml.bak")));
    }

    @Test
    void migratesLegacyV12ServerFieldsWithoutLosingTargets(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String legacy = """
                config-version: 12
                servers:
                  auth-server: auth-main
                  auth-servers:
                    - auth-a
                    - auth-b
                  backend-server: hub-main
                  backend-servers:
                    - lobby-a
                    - lobby-b
                  max-players-per-server: 150
                  server-limits:
                    auth-a: 75
                    lobby-b: 300
                  balancer-mode: LEAST_PLAYERS
                  require-auth-before-server: true
                """.stripTrailing();
        Files.writeString(configFile, legacy);

        AuthConfig config = loadConfig(configFile);

        assertEquals(List.of("auth-a", "auth-b"), config.proxy().authServers());
        assertEquals(List.of("lobby-a", "lobby-b"), config.proxy().backendServers());
        assertEquals(75, config.proxy().serverLimits().get("auth-a"));
        assertEquals(150, config.proxy().serverLimits().get("auth-b"));
        assertEquals(150, config.proxy().serverLimits().get("lobby-a"));
        assertEquals(300, config.proxy().serverLimits().get("lobby-b"));

        String migrated = Files.readString(configFile);
        assertTrue(migrated.contains("_config-version: 2"));
        assertFalse(migrated.contains("auth-server:"));
        try (Stream<Path> files = Files.list(directory)) {
            assertTrue(files.filter(path -> path.getFileName().toString().endsWith(".bak"))
                    .anyMatch(path -> readString(path).stripTrailing().equals(legacy.stripTrailing())));
        }
    }

    @Test
    void detectsEnabledLimboRouteByConfiguredName(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
                configFile,
                """
                config-version: 13
                servers:
                  auth:
                    - server: auth
                      online: 100
                    - server: auth-2
                      online: 120
                  backend:
                    - server: lobby
                      online: 200
                limbo:
                  enabled: true
                  server-name: auth
                """.stripTrailing()
        );

        AuthConfig config = loadConfig(configFile);

        assertEquals(ServerTargetType.LIMBO, config.proxy().serverType("auth"));
        assertEquals(ServerTargetType.SERVER, config.proxy().serverType("auth-2"));
        assertEquals(ServerTargetType.SERVER, config.proxy().serverType("lobby"));
    }

    @Test
    void acceptsOldTypeFieldsButLeavesThemUntouched(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        String oldConfig = """
                config-version: 13
                servers:
                  auth:
                    - server: auth
                      online: 100
                      type: LIMBO
                  backend:
                    - server: lobby
                      online: 200
                      type: SERVER
                limbo:
                  enabled: true
                  server-name: auth
                """.stripTrailing();
        Files.writeString(configFile, oldConfig);

        AuthConfig config = loadConfig(configFile);

        assertEquals(ServerTargetType.LIMBO, config.proxy().serverType("auth"));
        assertEquals(ServerTargetType.SERVER, config.proxy().serverType("lobby"));
        assertEquals(oldConfig, Files.readString(configFile));
    }

    @Test
    void rejectsSameServerInAuthAndBackendBeforeOnlineLimitConflict(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
                configFile,
                """
                config-version: 13
                servers:
                  auth:
                    - server: lobby
                      online: 100
                  backend:
                    - server: lobby
                      online: 200
                """.stripTrailing()
        );

        IOException error = assertThrows(IOException.class, () -> loadConfig(configFile));
        assertTrue(error.getMessage().contains("cannot be both AUTH"));
    }

    @Test
    void rejectsBackendNameThatConflictsWithEnabledLimbo(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
                configFile,
                """
                config-version: 13
                servers:
                  auth:
                    - server: auth-real
                      online: 100
                  backend:
                    - server: auth
                      online: 100
                limbo:
                  enabled: true
                  server-name: auth
                """.stripTrailing()
        );

        IOException error = assertThrows(IOException.class, () -> loadConfig(configFile));
        assertTrue(error.getMessage().contains("conflicts with enabled Limbo"));
    }

    @Test
    void keepsLegacyProxySettingsConstructorForInternalCompatibility() {
        ProxySettings settings = new ProxySettings(true, "auth", "hub", Map.of());

        assertEquals(List.of("auth"), settings.authServers());
        assertEquals(List.of("hub"), settings.backendServers());
    }

    private static String readString(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
