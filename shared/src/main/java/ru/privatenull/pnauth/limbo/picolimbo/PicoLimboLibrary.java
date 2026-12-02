package ru.privatenull.pnauth.limbo.picolimbo;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import ru.privatenull.pnauth.config.settings.LimboSettings;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class PicoLimboLibrary {
    private static final int DOWNLOAD_CONNECT_TIMEOUT_MILLIS = 15_000;
    private static final int DOWNLOAD_READ_TIMEOUT_MILLIS = 30_000;
    private static final long MAX_DOWNLOAD_BYTES = 128L * 1024 * 1024;

    private PicoLimboLibrary() {
    }

    static NativeApi load(Path dataDirectory, LimboSettings settings) throws Exception {
        String wrapperName = "pico_limbo_java_wrapper.jar";
        Path wrapper = dataDirectory.resolve(wrapperName);
        Files.createDirectories(dataDirectory);
        boolean wrapperChanged = Files.notExists(wrapper)
            || (settings.autoDownload() && !sha256(wrapper).equalsIgnoreCase(settings.downloadSha256()));
        if (wrapperChanged) {
            downloadAndVerify(wrapper, settings.downloadBaseUrl() + wrapperName, settings.downloadSha256());
        }
        Path nativeLibrary = dataDirectory.resolve(nativeFileName());
        if (wrapperChanged || Files.notExists(nativeLibrary)) {
            extractNativeLibrary(wrapper, nativeLibrary);
        }
        return Native.load(
            nativeLibrary.toAbsolutePath().toString(),
            NativeApi.class,
            Map.of(Library.OPTION_STRING_ENCODING, StandardCharsets.UTF_8.name())
        );
    }

    private static void downloadAndVerify(Path target, String url, String expected) throws IOException {
        Path temporary = target.resolveSibling(target.getFileName().toString() + ".download");
        try {
            URI uri = validateDownloadUri(url);
            URLConnection connection = uri.toURL().openConnection();
            connection.setConnectTimeout(DOWNLOAD_CONNECT_TIMEOUT_MILLIS);
            connection.setReadTimeout(DOWNLOAD_READ_TIMEOUT_MILLIS);
            if (connection.getContentLengthLong() > MAX_DOWNLOAD_BYTES) {
                throw new IOException("PicoLimbo wrapper exceeds maximum download size");
            }
            try (InputStream input = connection.getInputStream();
                 OutputStream output = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                long downloaded = 0L;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    downloaded += read;
                    if (downloaded > MAX_DOWNLOAD_BYTES) {
                        throw new IOException("PicoLimbo wrapper exceeds maximum download size");
                    }
                    output.write(buffer, 0, read);
                }
            }
            String actual = sha256(temporary);
            if (!actual.equalsIgnoreCase(expected)) {
                throw new SecurityException("PicoLimbo checksum mismatch");
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static URI validateDownloadUri(String url) throws IOException {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (RuntimeException exception) {
            throw new IOException("Invalid PicoLimbo download URL: " + url, exception);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IOException("PicoLimbo download URL must be https:// and contain a host");
        }
        return uri;
    }

    private static void extractNativeLibrary(Path wrapper, Path target) throws IOException {
        String entryName = nativeResourcePath();
        Path temporary = target.resolveSibling(target.getFileName().toString() + ".extract");
        try {
            try (ZipFile zip = new ZipFile(wrapper.toFile())) {
                ZipEntry entry = zip.getEntry(entryName);
                if (entry == null) {
                    throw new IllegalStateException("PicoLimbo wrapper does not contain " + entryName);
                }
                try (InputStream input = zip.getInputStream(entry)) {
                    Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static String sha256(Path file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) {
            result.append(String.format("%02x", value));
        }
        return result.toString();
    }

    private static String nativeFileName() {
        String architecture = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        if ("amd64".equals(architecture) || "x86_64".equals(architecture)) {
            architecture = "x86_64";
        }
        if (Platform.isWindows() && "x86_64".equals(architecture)) {
            return "pico_limbo_lib.dll";
        }
        if (Platform.isLinux() && ("x86_64".equals(architecture) || "aarch64".equals(architecture))) {
            return "libpico_limbo_lib.so";
        }
        if (Platform.isMac() && "aarch64".equals(architecture)) {
            return "libpico_limbo_lib.dylib";
        }
        throw new UnsupportedOperationException(
            "Unsupported PicoLimbo platform: " + System.getProperty("os.name") + "/" + architecture
        );
    }

    private static String nativeResourcePath() {
        String architecture = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        if ("amd64".equals(architecture) || "x86_64".equals(architecture)) {
            architecture = "x86_64";
        }
        if (Platform.isWindows() && "x86_64".equals(architecture)) {
            return "windows/x86_64/pico_limbo_lib.dll";
        }
        if (Platform.isLinux() && ("x86_64".equals(architecture) || "aarch64".equals(architecture))) {
            return "linux/" + architecture + "/libpico_limbo_lib.so";
        }
        if (Platform.isMac() && "aarch64".equals(architecture)) {
            return "macos/aarch64/libpico_limbo_lib.dylib";
        }
        throw new UnsupportedOperationException(
            "Unsupported PicoLimbo platform: " + System.getProperty("os.name") + "/" + architecture
        );
    }

    public interface NativeApi extends Library {
        void start_app(Pointer token, int argc, String[] argv);

        void stop_app(Pointer token);

        Pointer get_cancellation_token();

        void cleanup_token(Pointer token);
    }
}
