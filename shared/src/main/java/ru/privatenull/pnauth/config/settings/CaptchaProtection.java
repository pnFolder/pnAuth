package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/** Сколько ошибок прощается и на сколько потом блокируется адрес. */
public record CaptchaProtection(boolean enabled, int maxFailures, Duration window, List<Duration> blocks,
                                Duration forgetAfter, int freeRerolls, Set<String> exemptIps) {
    public CaptchaProtection {
        blocks = blocks == null ? List.of() : List.copyOf(blocks);
        exemptIps = exemptIps == null ? Set.of() : Set.copyOf(exemptIps);
        if (maxFailures < 1 || freeRerolls < 0 || blocks.isEmpty()
            || window == null || window.isNegative() || window.isZero() || forgetAfter == null
            || blocks.stream().anyMatch(block -> block.isNegative() || block.isZero())) {
            throw new IllegalArgumentException("Invalid captcha protection settings");
        }
    }

    public static CaptchaProtection defaults() {
        return new CaptchaProtection(true, 6, Duration.ofMinutes(10),
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2)),
            Duration.ofHours(24), 3, Set.of());
    }
}
