package ru.privatenull.pnauth.dependency;

import ru.privatenull.pnauth.config.settings.HttpSettings;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/** Downloads a verified, platform-specific PacketEvents plugin on the first proxy start. */
public final class PacketEventsBootstrap {
    /** Версия, с которой собран pnAuth. Поднимая её, обновите SHA-256 всех трёх платформ. */
    static final String VERSION = "2.13.0";
    private static final String RELEASES = "https://github.com/retrooper/packetevents/releases/download/v" + VERSION + "/";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final Pattern PLUGIN_ID = Pattern.compile("(?mi)(\"id\"\\s*:\\s*\"packetevents\"|^name\\s*:\\s*['\"]?packetevents['\"]?\\s*$)");
    private static final Pattern PLUGIN_VERSION = Pattern.compile("(?m)(?:\"version\"|^version)\\s*:\\s*['\"]?(\\d+(?:\\.\\d+)*)");

    static {
        HttpSettings.ensureProxyTunnelingAllowed();
    }

    private PacketEventsBootstrap() {
    }

    /**
     * Использует уже установленный PacketEvents (под любым именем файла), а если его нет — скачивает.
     * Чужой файл не трогает: о старой версии только предупреждает.
     */
    public static Result ensure(
        Platform platform,
        Path dataDirectory,
        Path pluginsDirectory,
        Consumer<String> log
    ) throws Exception {
        // Настройки загрузчика переехали в код, старый файл больше не читается.
        Files.deleteIfExists(dataDirectory.resolve("dependencies.yml"));

        String installed = installedVersion(pluginsDirectory, platform);
        if (installed != null) {
            if (older(installed, VERSION)) {
                log.accept("WARNING: PacketEvents " + installed + " устарел, нужен " + VERSION
                    + " или новее. Обновите его: " + RELEASES + platform.fileName());
            }
            return Result.AVAILABLE;
        }

        Files.createDirectories(pluginsDirectory);
        Path target = pluginsDirectory.resolve(platform.fileName());
        Path temporary = Files.createTempFile(pluginsDirectory, ".pnauth-packetevents-", ".download");
        try {
            URI downloadUri = URI.create(RELEASES + platform.fileName());
            HttpSettings http = HttpSettings.loadQuick(dataDirectory.resolve("config.yml"));
            String route = http.describeRoute(HttpSettings.DOWNLOADS);
            log.accept("Downloading PacketEvents for " + platform.configKey() + " from " + downloadUri
                + ("напрямую".equals(route) ? "" : " (via proxy " + route + ")"));
            Duration timeout = http.connectTimeout().compareTo(TIMEOUT) > 0 ? http.connectTimeout() : TIMEOUT;
            HttpClient client = http.client(HttpSettings.DOWNLOADS, null)
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
            HttpRequest request = HttpRequest.newBuilder(downloadUri).timeout(timeout).GET().build();
            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(temporary));
            if (response.statusCode() < 200 || response.statusCode() > 299) {
                throw new IllegalStateException("PacketEvents download returned HTTP " + response.statusCode());
            }
            verify(temporary, platform.sha256(), platform.descriptor());
            moveAtomically(temporary, target);
            log.accept("Installed verified PacketEvents plugin at " + target);
            return Result.INSTALLED_RESTART_REQUIRED;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Версия PacketEvents среди jar в папке плагинов, самая новая; {@code null} — его нет. */
    static String installedVersion(Path pluginsDirectory, Platform platform) throws IOException {
        if (Files.notExists(pluginsDirectory)) {
            return null;
        }
        String best = null;
        try (DirectoryStream<Path> jars = Files.newDirectoryStream(pluginsDirectory, "*.jar")) {
            for (Path jar : jars) {
                try (ZipFile zip = new ZipFile(jar.toFile())) {
                    ZipEntry entry = zip.getEntry(platform.descriptor());
                    if (entry == null) {
                        continue;
                    }
                    String descriptor = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
                    if (!PLUGIN_ID.matcher(descriptor).find()) {
                        continue;
                    }
                    Matcher version = PLUGIN_VERSION.matcher(descriptor);
                    String found = version.find() ? version.group(1) : VERSION;
                    if (best == null || older(best, found)) {
                        best = found;
                    }
                } catch (ZipException brokenJar) {
                    // Битый чужой jar — не наше дело, прокси сообщит о нём сам.
                }
            }
        }
        return best;
    }

    static boolean older(String version, String than) {
        String[] left = version.split("\\.");
        String[] right = than.split("\\.");
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            int a = i < left.length ? Integer.parseInt(left[i]) : 0;
            int b = i < right.length ? Integer.parseInt(right[i]) : 0;
            if (a != b) {
                return a < b;
            }
        }
        return false;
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

    public enum Platform {
        BUNGEECORD("bungeecord", "plugin.yml", "bungeecord", "F37CE9320B2E009E9D3A1E405992DE47B41AC5805A6F83147EFD4B869DB25494"),
        VELOCITY("velocity", "velocity-plugin.json", "velocity", "E797F84ABC349C137396E511CE4F0D7B85E385727A2E82E2FFB6BED0D2FE5C05"),
        PAPER("paper", "plugin.yml", "spigot", "6D9ECE0D87EE727A79A20B7FFBD432021609C6F52BAFCB654FC2D3E9B6F064C5");

        private final String configKey;
        private final String descriptor;
        private final String artifact;
        private final String sha256;

        Platform(String configKey, String descriptor, String artifact, String sha256) {
            this.configKey = configKey;
            this.descriptor = descriptor;
            this.artifact = artifact;
            this.sha256 = sha256;
        }

        public String configKey() {
            return configKey;
        }

        public String descriptor() {
            return descriptor;
        }

        String fileName() {
            return "packetevents-" + artifact + "-" + VERSION + ".jar";
        }

        String sha256() {
            return sha256;
        }
    }

    public enum Result {
        AVAILABLE,
        INSTALLED_RESTART_REQUIRED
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
        warn.accept("============================================================");
    }
}
