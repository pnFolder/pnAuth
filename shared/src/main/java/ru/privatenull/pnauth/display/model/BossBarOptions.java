package ru.privatenull.pnauth.display.model;

import java.time.Duration;

public record BossBarOptions(
    String text,
    float progress,
    BossBarColor color,
    BossBarOverlay overlay,
    boolean darkenScreen,
    boolean playBossMusic,
    boolean createWorldFog,
    Duration lifetime
) {
    public BossBarOptions {
        text = text != null ? text : "";
        progress = clampProgress(progress);
        color = color != null ? color : BossBarColor.PURPLE;
        overlay = overlay != null ? overlay : BossBarOverlay.PROGRESS;
        lifetime = ActionBarOptions.valid(lifetime);
    }

    private static float clampProgress(float value) {
        if (value < 0F) {
            return 0F;
        }
        if (value > 1F) {
            return 1F;
        }
        return value;
    }
}
