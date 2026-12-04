package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

public record CaptchaSettings(boolean enabled, Duration lifetime,
                              List<String> types, List<String> styles,
                              List<String> modes, CaptchaImageSettings image, CaptchaProtection protection) {
    public static final List<String> MODES = List.of("map", "chat");
    public static final List<String> TYPES = List.of("math", "code", "sequence");
    public static final List<String> STYLES = List.of("lines", "dots", "blocks");

    public CaptchaSettings(boolean enabled, Duration lifetime) {
        this(enabled, lifetime, TYPES, STYLES,
            List.of("chat"), CaptchaImageSettings.defaults(), CaptchaProtection.defaults());
    }

    public CaptchaSettings {
        // "largest" и "smallest" убраны; если остались в файле, они пропускаются.
        if (types != null) {
            types = types.stream().filter(value -> !value.trim().toLowerCase(Locale.ROOT).matches("largest|smallest")).toList();
            types = types.isEmpty() ? TYPES : types;
        }
        types = known("types", types, TYPES);
        // "slant", "round" и "hologram" убраны как нечитаемые; если остались в файле, они пропускаются.
        if (styles != null) {
            styles = styles.stream().filter(value -> !value.trim().toLowerCase(Locale.ROOT).matches("slant|round|hologram")).toList();
            styles = styles.isEmpty() ? STYLES : styles;
        }
        styles = known("styles", styles, STYLES);
        modes = known("modes", modes, MODES);
        image = image == null ? CaptchaImageSettings.defaults() : image;
        protection = protection == null ? CaptchaProtection.defaults() : protection;
        if (lifetime == null || lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalArgumentException("Invalid captcha settings");
        }
    }

    private static List<String> known(String key, List<String> chosen, List<String> allowed) {
        List<String> result = chosen == null ? List.of() : chosen.stream()
            .map(value -> value.trim().toLowerCase(Locale.ROOT)).distinct().toList();
        if (result.isEmpty() || !allowed.containsAll(result)) {
            throw new IllegalArgumentException("captcha " + key + ": " + result + ", можно " + allowed);
        }
        return result;
    }

    public static CaptchaSettings defaults() {
        return new CaptchaSettings(false, Duration.ofSeconds(60));
    }
}
