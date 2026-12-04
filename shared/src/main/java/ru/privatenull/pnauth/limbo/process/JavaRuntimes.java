package ru.privatenull.pnauth.limbo.process;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Находит или скачивает Java (Eclipse Temurin JRE) для встроенного сервера. */
public final class JavaRuntimes {
    private JavaRuntimes() {
    }

    /** @param setting {@code automatic}, {@code current} или путь к java */
    public static Path resolve(String setting, int feature, Path folder) throws IOException {
        if ("current".equalsIgnoreCase(setting)) {
            return current();
        }
        if (!"automatic".equalsIgnoreCase(setting)) {
            Path custom = Path.of(setting);
            if (!Files.isRegularFile(custom)) {
                throw new IOException("java: файл не найден: " + custom);
            }
            return custom;
        }
        String os = os();
        String arch = arch();
        if (os == null || arch == null) {
            if (Runtime.version().feature() >= feature) {
                return current();
            }
            throw new IOException("Для этой системы нет автоматической Java, укажите путь в настройке java");
        }
        Path home = folder.resolve("java-" + feature);
        // Метка ставится после полной распаковки: оборванную распаковку повторяем.
        Path ready = home.resolve(".ready");
        if (Files.exists(ready)) {
            Path found = find(home);
            if (found != null) {
                return found;
            }
        }
        JsonNode pack = Downloads.json("https://api.adoptium.net/v3/assets/latest/" + feature
            + "/hotspot?image_type=jre&vendor=eclipse&architecture=" + arch + "&os=" + os)
            .path(0).path("binary").path("package");
        if (pack.path("link").asText().isEmpty()) {
            throw new IOException("Adoptium не отдал Java " + feature + " для " + os + "/" + arch);
        }
        Path archive = folder.resolve(pack.path("name").asText().replaceAll("[^A-Za-z0-9._+-]", "_"));
        Downloads.file(pack.path("link").asText(), pack.path("checksum").asText(), archive);
        Files.createDirectories(home);
        if (archive.toString().endsWith(".zip")) {
            unzip(archive, home);
        } else {
            untar(archive, home);
        }
        Files.delete(archive);
        Path found = find(home);
        if (found == null) {
            throw new IOException("В архиве Java нет bin/java: " + home);
        }
        Files.writeString(ready, "");
        return found;
    }

    private static Path current() {
        String name = "windows".equals(os()) ? "java.exe" : "java";
        return Path.of(System.getProperty("java.home"), "bin", name);
    }

    private static Path find(Path home) throws IOException {
        try (Stream<Path> files = Files.walk(home, 6)) {
            return files.filter(path -> {
                String name = path.getFileName().toString();
                return (name.equals("java") || name.equals("java.exe")) && Files.isRegularFile(path)
                    && path.getParent().getFileName().toString().equals("bin");
            }).findFirst().orElse(null);
        }
    }

    private static void unzip(Path archive, Path target) throws IOException {
        Path root = target.toAbsolutePath().normalize();
        try (InputStream raw = Files.newInputStream(archive); ZipInputStream zip = new ZipInputStream(raw)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                Path out = root.resolve(entry.getName()).normalize();
                if (!out.startsWith(root)) {
                    throw new IOException("Архив пытается писать вне папки: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(zip, out, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void untar(Path archive, Path target) throws IOException {
        Process tar = new ProcessBuilder("tar", "-xzf", archive.toAbsolutePath().toString(),
            "-C", target.toAbsolutePath().toString()).inheritIO().start();
        try {
            if (!tar.waitFor(5, TimeUnit.MINUTES) || tar.exitValue() != 0) {
                tar.destroyForcibly();
                throw new IOException("Не удалось распаковать Java: " + archive);
            }
        } catch (InterruptedException interrupted) {
            tar.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("Распаковка Java прервана", interrupted);
        }
    }

    private static String os() {
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (name.startsWith("windows")) {
            return "windows";
        }
        if (name.startsWith("mac")) {
            return "mac";
        }
        if (!name.startsWith("linux")) {
            return null;
        }
        return Files.exists(Path.of("/etc/alpine-release")) ? "alpine-linux" : "linux";
    }

    private static String arch() {
        return switch (System.getProperty("os.arch", "").toLowerCase(Locale.ROOT)) {
            case "amd64", "x86_64" -> "x64";
            case "aarch64", "arm64" -> "aarch64";
            default -> null;
        };
    }
}
