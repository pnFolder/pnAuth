package ru.privatenull.pnauth.config.settings;

import java.util.Locale;
import java.util.Set;

/**
 * Мир встроенного Limbo из {@code limbo.yml}.
 *
 * @param time {@code day}, {@code noon}, {@code night}, {@code midnight} или тики 0–24000
 */
public record LimboWorld(
    String dimension,
    String schematic,
    double x,
    double y,
    double z,
    float yaw,
    float pitch,
    String gameMode,
    boolean allowFlight,
    boolean reducedDebugInfo,
    int viewDistance,
    String time,
    boolean lockTime
) {
    private static final Set<String> DIMENSIONS = Set.of("overworld", "nether", "end");
    private static final Set<String> GAME_MODES = Set.of("survival", "creative", "adventure", "spectator");
    private static final Set<String> TIMES = Set.of("day", "noon", "night", "midnight");

    public LimboWorld {
        dimension = oneOf("world.dimension", dimension, DIMENSIONS);
        gameMode = oneOf("world.game-mode", gameMode, GAME_MODES);
        schematic = schematic == null ? "" : schematic.trim();
        time = time == null ? "" : time.trim().toLowerCase(Locale.ROOT);
        if (!TIMES.contains(time) && !isTicks(time)) {
            throw new IllegalArgumentException(
                "world.time: нужно day, noon, night, midnight или число от 0 до 24000, а не '" + time + "'");
        }
        if (viewDistance < 1 || viewDistance > 32) {
            throw new IllegalArgumentException("world.view-distance: нужно от 1 до 32, а не " + viewDistance);
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
            || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("world.spawn: координаты должны быть обычными числами");
        }
    }

    public static LimboWorld defaults() {
        return new LimboWorld("overworld", "", 0.5, 64, 0.5, 0, 0, "adventure", false, true, 2, "day", true);
    }

    private static boolean isTicks(String value) {
        return value.matches("\\d{1,5}") && Integer.parseInt(value) <= 24_000;
    }

    private static String oneOf(String key, String value, Set<String> allowed) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw new IllegalArgumentException(
                key + ": нужно одно из " + allowed.stream().sorted().toList() + ", а не '" + value + "'");
        }
        return normalized;
    }
}
