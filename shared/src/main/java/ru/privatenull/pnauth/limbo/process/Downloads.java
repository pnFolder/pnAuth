package ru.privatenull.pnauth.limbo.process;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.libs.DownloadProgress;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

/** Скачивание файлов встроенных серверов: только HTTPS и только с проверкой SHA-256. */
public final class Downloads {
    private Downloads() {
    }

    public static JsonNode json(String url) throws IOException {
        try (InputStream body = open(url).body()) {
            return new ObjectMapper().readTree(body);
        }
    }

    /** Ничего не качает, если файл уже есть и его сумма совпадает. */
    public static void file(String url, String sha256, Path target) throws IOException {
        file(url, "SHA-256", sha256, target);
    }

    /** То же с любой суммой JCE: Modrinth, например, отдаёт только SHA-1 и SHA-512. */
    public static void file(String url, String algorithm, String expected, Path target) throws IOException {
        if (Files.isRegularFile(target) && digest(target, algorithm).equalsIgnoreCase(expected)) {
            return;
        }
        Files.createDirectories(target.toAbsolutePath().getParent());
        Path temporary = target.resolveSibling(target.getFileName() + ".download");
        try {
            HttpResponse<InputStream> response = open(url);
            try (InputStream body = response.body();
                 OutputStream output = Files.newOutputStream(temporary)) {
                DownloadProgress.copy("Загрузка " + target.getFileName(), body, output,
                    response.headers().firstValueAsLong("Content-Length").orElse(-1L), Long.MAX_VALUE);
            }
            if (!digest(temporary, algorithm).equalsIgnoreCase(expected)) {
                throw new IOException("Контрольная сумма не совпала: " + url);
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static HttpResponse<InputStream> open(String url) throws IOException {
        URI uri = URI.create(url);
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IOException("Скачивание только по https: " + url);
        }
        HttpClient client = HttpSettings.active().client(HttpSettings.DOWNLOADS, null)
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
        HttpRequest request = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofMinutes(5))
            .header("User-Agent", "pnAuth")
            .GET()
            .build();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                response.body().close();
                throw new IOException("HTTP " + response.statusCode() + ": " + url);
            }
            return response;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Скачивание прервано: " + url, interrupted);
        }
    }

    private static String digest(Path file, String algorithm) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] buffer = new byte[65_536];
            for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
