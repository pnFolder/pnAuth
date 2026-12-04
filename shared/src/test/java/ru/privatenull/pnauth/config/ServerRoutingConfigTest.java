package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.chat.style.ChatTone;
import org.pnfolder.pnlibrary.api.logging.ConsoleCardBuilder;
import org.pnfolder.pnlibrary.api.logging.LogLevel;
import org.pnfolder.pnlibrary.api.logging.MessageBox;
import org.pnfolder.pnlibrary.api.platform.PlatformType;
import org.pnfolder.pnlibrary.api.plugin.ModuleId;
import org.pnfolder.pnlibrary.api.plugin.metadata.PluginMessages;
import org.pnfolder.pnlibrary.api.plugin.metadata.PluginMetadata;
import org.pnfolder.pnlibrary.core.logging.DiagnosticLogBuffer;
import org.pnfolder.pnlibrary.core.logging.ModuleLogging;
import org.pnfolder.pnlibrary.spi.platform.PlatformIdentity;
import org.pnfolder.pnlibrary.spi.platform.diagnostics.PlatformSnapshotProvider;
import org.pnfolder.pnlibrary.spi.platform.logging.PlatformLogging;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.config.settings.ServerTargetType;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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

        String generated = Files.readString(directory.resolve("servers.yml"));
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
        String synced = Files.readString(directory.resolve("servers.yml"));
        assertTrue(synced.contains("auth-1"));
        assertTrue(synced.contains("lobby-2"));
        assertTrue(synced.contains("LOWEST_LOAD_PERCENT"));
        assertEquals(synced, Files.readString(directory.resolve("servers.yml")));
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

        String migrated = Files.readString(directory.resolve("servers.yml"));
        assertFalse(migrated.contains("auth-server:"));
        assertTrue(migrated.contains("auth-a"));
        assertFalse(Files.readString(configFile).contains("servers:"));
        assertEquals(legacy.stripTrailing(), readString(directory.resolve("old-config").resolve(LegacyConfigSplit.BACKUP)).stripTrailing());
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
        String synced = Files.readString(directory.resolve("servers.yml"));
        assertTrue(synced.contains("type: LIMBO"));
        assertTrue(synced.contains("type: SERVER"));
        assertTrue(Files.readString(directory.resolve("limbo.yml")).contains("server-name: auth"));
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
        assertTrue(error.getMessage().contains("указан и в auth, и в backend (servers.yml)"));
        assertFalse(error.getMessage().contains("Invalid configuration"));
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
        assertTrue(error.getMessage().contains("совпадает с именем Limbo"));
    }

    @Test
    void logsRussianRedConsoleCardInsteadOfFailingWhenProxyServersMissing(@TempDir Path directory) throws Exception {
        AuthConfig config = loadConfig(directory.resolve("config.yml"));
        List<String> consoleLines = new ArrayList<>();
        List<LogLevel> printedLevels = new ArrayList<>();
        DiagnosticLogBuffer blackBox = new DiagnosticLogBuffer();
        PluginMessages messages = testMessages(consoleLines, printedLevels, blackBox);

        ProxyAuthFlow.warnUnregisteredServers(config, name -> false, "velocity.toml", messages);

        assertTrue(printedLevels.isEmpty(), "console card should not emit [WARN] log lines");
        assertFalse(blackBox.snapshot().isEmpty(), "summary should be recorded in diagnostic black box");
        assertTrue(consoleLines.stream().anyMatch(line -> line.contains("ПРОВЕРКА МАРШРУТИЗАЦИИ")));
        assertTrue(consoleLines.stream().anyMatch(line -> line.contains("( x.x )")));
        assertTrue(consoleLines.stream().anyMatch(line -> line.contains("pnAuth@pnauth 1.3.3")));
        assertTrue(consoleLines.stream().anyMatch(line -> line.contains("Что проверить")));
        assertTrue(consoleLines.stream().anyMatch(line -> line.contains("Как исправить")));
        assertTrue(consoleLines.stream().anyMatch(line -> line.contains("Плагин продолжает работу")));
        assertTrue(consoleLines.stream().filter(line -> !line.isEmpty()).allMatch(line -> line.startsWith("§c")));
    }

    @Test
    void emitsNoWarningsWhenServersOrEmbeddedLimboMatch(@TempDir Path directory) throws Exception {
        Path configFile = directory.resolve("config.yml");
        Files.writeString(
            configFile,
            """
            config-version: 13
            servers:
              auth:
                - server: auth
                  online: 100
              backend:
                - server: lobby
                  online: 200
            limbo:
              enabled: true
              server-name: auth
            """.stripTrailing()
        );
        AuthConfig config = loadConfig(configFile);
        List<String> consoleLines = new ArrayList<>();
        List<LogLevel> printedLevels = new ArrayList<>();
        DiagnosticLogBuffer blackBox = new DiagnosticLogBuffer();
        PluginMessages messages = testMessages(consoleLines, printedLevels, blackBox);

        ProxyAuthFlow.warnUnregisteredServers(config, "lobby"::equals, "velocity.toml", messages);

        assertTrue(consoleLines.isEmpty());
        assertTrue(printedLevels.isEmpty());
        assertTrue(blackBox.snapshot().isEmpty());
    }

    @Test
    void rendersRedRussianCardForReloadAndStartupConfigErrors(@TempDir Path directory) {
        Path configFile = directory.resolve("config.yml");
        List<String> consoleLines = new ArrayList<>();
        List<LogLevel> printedLevels = new ArrayList<>();
        DiagnosticLogBuffer blackBox = new DiagnosticLogBuffer();
        PluginMessages messages = testMessages(consoleLines, printedLevels, blackBox);

        IOException wrapped = new IOException(
            "Invalid pnAuth configuration at plugins\\pnauth\\config.yml: Invalid configuration: config.yml: "
                + "Сервер 'lobby' указан одновременно в servers.auth и servers.backend. "
                + "Оставьте каждый сервер только в одной группе маршрутизации."
        );

        ConfigErrorNotice.showReloadError(messages, null, configFile, "/auth reload", wrapped);

        assertTrue(printedLevels.isEmpty());
        String fullText = String.join(" ", consoleLines).replaceAll("§.", "").replaceAll("\\s+", " ");
        assertTrue(fullText.contains("ОШИБКА ПЕРЕЗАГРУЗКИ"));
        assertTrue(fullText.contains("Сервер 'lobby' указан одновременно в servers.auth и servers.backend."));
        assertTrue(fullText.contains("Оставьте каждый сервер только в одной группе маршрутизации и выполните /auth reload."));
        assertFalse(fullText.contains("Invalid configuration"));
        assertTrue(consoleLines.stream().filter(line -> !line.isEmpty()).allMatch(line -> line.startsWith("§c")));
    }

    private PluginMessages testMessages(List<String> consoleLines, List<LogLevel> printedLevels, DiagnosticLogBuffer blackBox) {
        PlatformLogging platformLogging = new PlatformLogging() {
            @Override
            public void log(Object owner, LogLevel level, String message, Throwable error) {
                printedLevels.add(level);
            }

            @Override
            public void console(Object owner, String message) {
                consoleLines.add(message);
            }
        };
        PlatformOwnership ownership = new PlatformOwnership() {
            @Override
            public Map<String, String> ownerDetails(Object owner) {
                return Map.of("id", "pnauth", "name", "pnAuth");
            }
        };
        ModuleLogging logging = new ModuleLogging(
            platformLogging,
            ownership,
            stub(PlatformSnapshotProvider.class),
            stub(PlatformIdentity.class),
            blackBox
        );
        PluginMetadata metadata = new PluginMetadata(
            ModuleId.of("pnauth"),
            "pnAuth",
            "1.3.3",
            "privatenull",
            PlatformType.VELOCITY,
            "Velocity",
            "17",
            17,
            null
        );
        return new PluginMessages() {
            @Override
            public MessageBox box(String title) {
                return logging.box(ServerRoutingConfigTest.this, title);
            }

            @Override
            public ConsoleCardBuilder card(String title) {
                return logging.card(ServerRoutingConfigTest.this, metadata, null, title);
            }

            @Override
            public ConsoleCardBuilder card(ChatTone tone, String title) {
                return logging.card(ServerRoutingConfigTest.this, metadata, tone, title);
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type) {
        return (T) Proxy.newProxyInstance(
            type.getClassLoader(),
            new Class<?>[]{type},
            (proxy, method, args) -> null
        );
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
