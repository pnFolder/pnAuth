package ru.privatenull.pnauth.flow;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Кто вошёл без пароля и ещё должен побыть на сервере входа (config.yml → servers → instant-login-delay). */
final class InstantHold {
    private static final Map<UUID, Long> UNTIL = new ConcurrentHashMap<>();

    private InstantHold() {
    }

    /** Начинает удержание; возвращает, на сколько, или ноль, если удерживать не нужно. */
    static Duration start(UUID player, Duration configured, long now) {
        if (configured == null || configured.isZero() || configured.isNegative()) {
            return Duration.ZERO;
        }
        Duration delay = configured.compareTo(Duration.ofSeconds(1)) < 0 ? Duration.ofSeconds(1) : configured;
        UNTIL.put(player, now + delay.toMillis());
        return delay;
    }

    static boolean holding(UUID player, long now) {
        Long until = UNTIL.get(player);
        if (until != null && until <= now) {
            UNTIL.remove(player, until);
        }
        return until != null && until > now;
    }

    static void end(UUID player) {
        UNTIL.remove(player);
    }
}
