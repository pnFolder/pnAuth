package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.limbo.process.Downloads;

import java.io.IOException;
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
 * встроенные докачиваются туда же с GitHub. Нет сети и нет файла — сообщения идут без картинки.
 */
public final class Banners {
    public enum Banner {
        WELCOME("2811fa6d75753454358b4a0570c0833256ca5c8a59184449a57f8825b23a2a23"),
        LINK("b63f00853d5160ad90f8bb2177155e91d45cef93b0a98c4568714c5da039a757"),
        LINKED("d975d275622cbb0b8e1a062eddae2d74fb13814c8aa0a2e5292ca6ecad5daf6b"),
        ACCOUNT("8b8265a8b15ceb367386ddc225e3d77e03ea98eb88bc3b99fd71943c96173a4e"),
        LOGIN("5aa7a608e765eea5190f023887e68c27ac46ce36b7cfc32bdb7857c4c3fd221a"),
        DENIED("bacb3d67eda54ad3184aaa2dad811b29d78aad8fc3c28d2a79acf8009c0d8bf5"),
        PASSWORD("36947ea374df3f29c2ceb6123ef79c62af8139cbc6cadb82134bc5db5f6308d5"),
        WARNING("05da6753eeb03318162b795062c8d695ba32cbb0a841a72e7e828e3f03d70a91"),
        ADMIN("b25f19cfcfb682f6707cc5489fd5de6f101941b6771e927747d8b2433f7c68b5");

        private final String sha256;

        Banner(String sha256) {
            this.sha256 = sha256;
        }

        public String sha256() {
            return sha256;
        }

        /** Адрес встроенной картинки в репозитории: в jar она не лежит. */
        public String url() {
            return SOURCE + file() + ".jpg";
        }

        public String file() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** {@code stamp} меняется вместе с файлом: по нему бот решает, загружать ли картинку заново. */
    public record Image(String fileName, byte[] bytes, String stamp) {
    }

    private static final String SOURCE =
        "https://raw.githubusercontent.com/pnFolder/pnAuth/main/shared/src/main/resources/banners/";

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

    /** Докачивает недостающие встроенные картинки с GitHub (с проверкой SHA-256) и возвращает опечатки из списка off. */
    public List<String> prepare() throws IOException {
        List<String> unknown = new ArrayList<>(off);
        Arrays.stream(Banner.values()).map(Banner::file).forEach(unknown::remove);
        if (enabled && folder != null) {
            Files.createDirectories(folder);
            for (Banner banner : Banner.values()) {
                Path target = folder.resolve(banner.file() + ".jpg");
                if (off.contains(banner.file()) || hasCustom(banner) || Files.exists(target)) {
                    continue;
                }
                try {
                    Downloads.file(banner.url(), banner.sha256, target);
                } catch (IOException offline) {
                    // Нет сети или репозиторий закрыт: картинки не будет, сообщения уйдут без неё.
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
        return Optional.empty();
    }

    private boolean hasCustom(Banner banner) {
        return EXTENSIONS.stream().anyMatch(extension -> Files.isRegularFile(folder.resolve(banner.file() + "." + extension)));
    }
}
