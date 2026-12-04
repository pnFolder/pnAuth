package ru.privatenull.pnauth.flow;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Чтобы надписи при входе успевали прочитаться: «Проверяем» держится не меньше {@code checking},
 * затем приветствие {@code welcome}, и только потом игрока переводят на сервер. Сам вход не замедляется.
 * Настройки: {@code config.yml → interface.checking-time / welcome-time}.
 */
public final class ScreenPacing {
    private static volatile Duration checking = Duration.ZERO;
    private static volatile Duration welcome = Duration.ZERO;
    private static volatile Duration error = Duration.ofSeconds(1);
    private static volatile Duration fade = Duration.ofMillis(500);
    private static volatile Duration animation = Duration.ofSeconds(5);
    private static final Map<UUID, Long> started = new ConcurrentHashMap<>();

    private ScreenPacing() {
    }

    public static void configure(Duration checkingTime, Duration welcomeTime, Duration errorTime) {
        checking = limited(checkingTime);
        welcome = limited(welcomeTime);
        error = limited(errorTime);
    }

    public static void motion(Duration fadeTime, Duration animationTime) {
        fade = limited(fadeTime);
        animation = limited(animationTime);
    }

    /** За сколько надпись гаснет. */
    public static Duration fade() {
        return fade;
    }

    /** Сколько переливается приветствие. */
    public static Duration animation() {
        return animation;
    }

    /** Сколько крупная надпись об ошибке стоит на экране; ноль — не показывать. */
    public static Duration error() {
        return error;
    }

    private static Duration limited(Duration value) {
        if (value == null || value.isNegative()) {
            return Duration.ZERO;
        }
        // Дольше держать игрока в пустом мире незачем.
        return value.compareTo(Duration.ofSeconds(15)) > 0 ? Duration.ofSeconds(15) : value;
    }

    /** На экране появилось «Проверяем». */
    public static void checkingStarted(UUID player) {
        started.put(player, System.nanoTime());
    }

    /** Проверка кончилась без входа: ждать нечего. */
    public static void forget(UUID player) {
        started.remove(player);
    }

    /** Сколько «Проверяем» ещё должно побыть на экране. */
    public static Duration checkingLeft(UUID player) {
        Long since = started.get(player);
        if (since == null) {
            return Duration.ZERO;
        }
        Duration left = checking.minusNanos(System.nanoTime() - since);
        return left.isNegative() ? Duration.ZERO : left;
    }

    public static Duration welcome() {
        return welcome;
    }
}
