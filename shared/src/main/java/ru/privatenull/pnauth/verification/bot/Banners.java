package ru.privatenull.pnauth.verification.bot;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.Objects;

/**
 * Картинки над сообщениями бота. Свои лежат в папке {@code banners/} плагина (png или jpg с именем картинки),
 * встроенные при первом запуске копируются туда же. Нет своего файла — берётся встроенный.
 */
public final class Banners {
    public enum Banner {
        WELCOME, LINK, LINKED, ACCOUNT, LOGIN, DENIED, PASSWORD, WARNING, ADMIN;

        public String file() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** {@code stamp} меняется вместе с файлом: по нему бот решает, загружать ли картинку заново. */
    public record Image(String fileName, byte[] bytes, String stamp) {
    }

    public static final Banners NONE = new Banners(null, false, List.of());

    private static final List<String> EXTENSIONS = List.of("png", "jpg", "jpeg");
    /** Ограничение Telegram на загрузку фото. */
    private static final long MAX_BYTES = 10L * 1024 * 1024;

    private final Path folder;
    private final boolean enabled;
    private final Set<String> off;

    public Banners(Path folder, boolean enabled, List<String> off) {
        this.folder = folder;
        this.enabled = enabled;
        this.off = off == null ? Set.of() : off.stream().filter(Objects::nonNull)
            .map(name -> name.trim().toLowerCase(Locale.ROOT).replaceAll("\\.(png|jpe?g)$", ""))
            .collect(Collectors.toUnmodifiableSet());
    }

    /** Создаёт папку с копиями встроенных картинок, если её ещё нет, и возвращает опечатки из списка off. */
    public List<String> prepare() throws IOException {
        List<String> unknown = new ArrayList<>(off);
        Arrays.stream(Banner.values()).map(Banner::file).forEach(unknown::remove);
        if (enabled && folder != null && !Files.exists(folder)) {
            Files.createDirectories(folder);
            for (Banner banner : Banner.values()) {
                byte[] bytes = builtin(banner);
                if (bytes != null) {
                    Files.write(folder.resolve(banner.file() + ".jpg"), bytes);
                }
            }
        }
        return unknown;
    }

    /** Картинка или пусто, если она выключена. */
    public Optional<Image> find(Banner banner) {
        if (!enabled || banner == null || off.contains(banner.file())) {
            return Optional.empty();
        }
        if (folder != null) {
            for (String extension : EXTENSIONS) {
                Path file = folder.resolve(banner.file() + "." + extension);
                try {
                    if (Files.isRegularFile(file) && Files.size(file) <= MAX_BYTES) {
                        String stamp = file + ":" + Files.size(file) + ":" + Files.getLastModifiedTime(file).toMillis();
                        return Optional.of(new Image(file.getFileName().toString(), Files.readAllBytes(file), stamp));
                    }
                } catch (IOException unreadable) {
                    // Берём следующий вариант или встроенную.
                }
            }
        }
        byte[] bytes = builtin(banner);
        return bytes == null ? Optional.empty()
            : Optional.of(new Image(banner.file() + ".jpg", bytes, "builtin:" + banner.file()));
    }

    private static byte[] builtin(Banner banner) {
        try (InputStream stream = Banners.class.getResourceAsStream("/banners/" + banner.file() + ".jpg")) {
            return stream == null ? null : stream.readAllBytes();
        } catch (IOException unreadable) {
            return null;
        }
    }
}
