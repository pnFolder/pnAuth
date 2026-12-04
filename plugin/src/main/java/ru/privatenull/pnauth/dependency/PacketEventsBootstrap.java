package ru.privatenull.pnauth.dependency;

import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Collections;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Downloads a verified, platform-specific PacketEvents plugin on the first proxy start. */
public final class PacketEventsBootstrap {
    private static final String BUNGEE_URL = "https://github.com/retrooper/packetevents/releases/download/"
        + "v2.13.0/packetevents-bungeecord-2.13.0.jar";
    private static final String BUNGEE_SHA = "F37CE9320B2E009E9D3A1E405992DE47B41AC5805A6F83147EFD4B869DB25494";
    private static final String VELOCITY_URL = "https://github.com/retrooper/packetevents/releases/download/"
        + "v2.13.0/packetevents-velocity-2.13.0.jar";
    private static final String VELOCITY_SHA = "E797F84ABC349C137396E511CE4F0D7B85E385727A2E82E2FFB6BED0D2FE5C05";
    private static final String PAPER_URL = "https://github.com/retrooper/packetevents/releases/download/"
        + "v2.13.0/packetevents-spigot-2.13.0.jar";
    private static final String PAPER_SHA = "6D9ECE0D87EE727A79A20B7FFBD432021609C6F52BAFCB654FC2D3E9B6F064C5";
    private static final Pattern PAPER_SECTION_PATTERN = Pattern.compile("(?m)^\\s{2}paper:\\s*$");

    static {
        HttpSettings.ensureProxyTunnelingAllowed();
    }

    private PacketEventsBootstrap() {
    }

    public static Result ensure(
        Platform platform,
        Path dataDirectory,
        Path pluginsDirectory,
        Consumer<String> log
    ) throws Exception {
        Path configFile = dataDirectory.resolve("dependencies.yml");
        if (Files.notExists(configFile)) {
            writeDefaults(configFile);
        }
        ensurePlatformDefaults(configFile, platform);
        Settings settings = load(configFile, platform);
        if (!settings.enabled()) {
            return Result.DISABLED;
        }

        Path target = pluginsDirectory.resolve(settings.fileName()).toAbsolutePath().normalize();
        if (!target.getParent().equals(pluginsDirectory.toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("PacketEvents file-name must not leave the plugins directory");
        }
        if (Files.exists(target)) {
            verify(target, settings.sha256(), platform.descriptor());
            return Result.AVAILABLE;
        }

        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), ".pnauth-packetevents-", ".download");
        try {
            URI downloadUri = validateDownloadUri(settings.url(), log);
            Path networkFile = dataDirectory.resolve("network.yml");
            HttpSettings http = HttpSettings.loadQuick(Files.isRegularFile(networkFile)
                ? networkFile : dataDirectory.resolve("network/proxy.yml"));
            String route = http.describeRoute(HttpSettings.DOWNLOADS);
            log.accept("Downloading PacketEvents for " + platform.configKey() + " from " + downloadUri
                + ("напрямую".equals(route) ? "" : " (via proxy " + route + ")"));
            long timeoutSeconds = Math.max(settings.timeoutSeconds(), http.connectTimeout().toSeconds());
            HttpClient client = http.client(HttpSettings.DOWNLOADS, null)
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
            HttpRequest request = HttpRequest.newBuilder(downloadUri)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .GET()
                .build();
            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(temporary));
            if (response.statusCode() < 200 || response.statusCode() > 299) {
                throw new IllegalStateException("PacketEvents download returned HTTP " + response.statusCode());
            }
            verify(temporary, settings.sha256(), platform.descriptor());
            moveAtomically(temporary, target);
            log.accept("Installed verified PacketEvents plugin at " + target);
            return Result.INSTALLED_RESTART_REQUIRED;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Settings load(Path file, Platform platform) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            Map<?, ?> loaded = SafeYaml.create().load(input);
            Map<?, ?> root = loaded != null ? loaded : Collections.emptyMap();
            boolean enabled = booleanValue(root.get("auto-install"), true);
            int timeout = integerValue(root.get("timeout-seconds"), 30);
            Map<?, ?> packetEvents = map(root.get("packet-events"), "packet-events");
            Map<?, ?> selected = map(packetEvents.get(platform.configKey()), platform.configKey());
            return new Settings(
                enabled,
                string(selected, "url"),
                string(selected, "sha-256"),
                string(selected, "file-name"),
                Math.max(timeout, 5)
            );
        }
    }

    private static URI validateDownloadUri(String url, Consumer<String> log) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid PacketEvents URL: " + url, exception);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("PacketEvents URL must be https:// and contain a host");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        boolean trusted = "github.com".equals(host) || host.endsWith(".github.com")
            || "objects.githubusercontent.com".equals(host) || host.endsWith(".githubusercontent.com");
        if (!trusted) {
            log.accept("WARNING: PacketEvents download host is not a GitHub domain: " + host);
        }
        return uri;
    }

    private static void writeDefaults(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        String yaml = String.join(
            "\n",
            "# pnAuth: PacketEvents — библиотека пакетов, без неё не работают окно входа и запреты до входа.",
            "# Если её нет, pnAuth один раз скачивает её, проверяет SHA-256 и останавливает сервер.",
            "# Запустите сервер ещё раз (или поставьте автоперезапуск), чтобы PacketEvents загрузился.",
            "# Прокси для скачивания — в network.yml (services: downloads).",
            "",
            "# Скачать PacketEvents, если его нет. false — поставите сами.",
            "auto-install: true",
            "# Сколько секунд ждать скачивания.",
            "timeout-seconds: 30",
            "# Откуда качать для каждой платформы. Меняйте только для своего зеркала: sha-256 должен совпасть с файлом.",
            "packet-events:",
            "  bungeecord:",
            "    url: \"" + BUNGEE_URL + "\"",
            "    sha-256: \"" + BUNGEE_SHA + "\"",
            "    file-name: \"packetevents-bungeecord-2.13.0.jar\"",
            "  velocity:",
            "    url: \"" + VELOCITY_URL + "\"",
            "    sha-256: \"" + VELOCITY_SHA + "\"",
            "    file-name: \"packetevents-velocity-2.13.0.jar\"",
            "  paper:",
            "    url: \"" + PAPER_URL + "\"",
            "    sha-256: \"" + PAPER_SHA + "\"",
            "    file-name: \"packetevents-spigot-2.13.0.jar\""
        );
        Files.writeString(file, yaml);
    }

    /** Adds newly supported platforms without replacing administrator-defined dependency settings. */
    private static void ensurePlatformDefaults(Path file, Platform platform) throws IOException {
        if (platform != Platform.PAPER) {
            return;
        }
        String source = Files.readString(file);
        if (PAPER_SECTION_PATTERN.matcher(source).find()) {
            return;
        }
        String paperDefaults = String.join(
            "\n",
            "paper:",
            "  url: \"" + PAPER_URL + "\"",
            "  sha-256: \"" + PAPER_SHA + "\"",
            "  file-name: \"packetevents-spigot-2.13.0.jar\""
        );
        Files.writeString(file, trimEnd(source) + System.lineSeparator() + paperDefaults + System.lineSeparator());
    }

    private static String trimEnd(String value) {
        int end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }

    private static void verify(Path file, String expectedHash, String descriptor) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
        }
        String actual = HexFormat.of().formatHex(digest.digest()).toUpperCase(Locale.ROOT);
        if (!MessageDigest.isEqual(
            actual.getBytes(StandardCharsets.UTF_8),
            expectedHash.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
        )) {
            throw new SecurityException("PacketEvents SHA-256 mismatch: expected " + expectedHash + ", got " + actual);
        }
        try (ZipFile zip = new ZipFile(file.toFile())) {
            if (zip.getEntry(descriptor) == null) {
                throw new SecurityException("Downloaded file is not a " + descriptor + " PacketEvents plugin");
            }
        }
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target);
        }
    }

    private static Map<?, ?> map(Object value, String key) {
        if (value instanceof Map<?, ?> map) {
            return map;
        }
        throw new IllegalArgumentException("Missing dependency configuration section: " + key);
    }

    private static String string(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value instanceof String s && !s.isBlank()) {
            return s;
        }
        throw new IllegalArgumentException("Missing dependency configuration value: " + key);
    }

    private static boolean booleanValue(Object value, boolean fallback) {
        return value instanceof Boolean b ? b : fallback;
    }

    private static int integerValue(Object value, int fallback) {
        return value instanceof Number n ? n.intValue() : fallback;
    }

    public enum Platform {
        BUNGEECORD("bungeecord", "plugin.yml"),
        VELOCITY("velocity", "velocity-plugin.json"),
        PAPER("paper", "plugin.yml");

        private final String configKey;
        private final String descriptor;

        Platform(String configKey, String descriptor) {
            this.configKey = configKey;
            this.descriptor = descriptor;
        }

        public String configKey() {
            return configKey;
        }

        public String getConfigKey() {
            return configKey;
        }

        public String descriptor() {
            return descriptor;
        }

        public String getDescriptor() {
            return descriptor;
        }
    }

    public enum Result {
        AVAILABLE,
        INSTALLED_RESTART_REQUIRED,
        DISABLED
    }

    /**
     * Prints a standard first-run notice when PacketEvents was installed automatically.
     *
     * This message is intentionally identical across proxy platforms except for the platform name,
     * so runtimes do not have to duplicate the same logging boilerplate.
     */
    public static void logRestartNotice(Platform platform, Consumer<String> warn) {
        String proxyName = switch (platform) {
            case BUNGEECORD -> "BungeeCord";
            case VELOCITY -> "Velocity";
            case PAPER -> "Paper/Folia";
        };
        warn.accept("============================================================");
        warn.accept(" pnAuth: ПЕРВЫЙ ЗАПУСК");
        warn.accept(" PacketEvents скачан, SHA-256 совпал.");
        warn.accept(" Сервер останавливается нарочно, чтобы " + proxyName + " загрузил PacketEvents.");
        warn.accept(" ЗАПУСТИТЕ СЕРВЕР ЕЩЁ РАЗ, и pnAuth включится.");
        warn.accept(" Сам сервер перезапустится, только если стоит автоперезапуск (скрипт или панель).");
        warn.accept(" Настройки: plugins/pnAuth/dependencies.yml");
        warn.accept("============================================================");
    }

    private record Settings(boolean enabled, String url, String sha256, String fileName, int timeoutSeconds) {
    }
}
