package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOverlay;

/** Настройки BossBar обратного отсчёта времени авторизации. */
public record AuthBossBarSettings(
    boolean enabled,
    BossBarColor color,
    BossBarOverlay overlay,
    boolean dynamicColor
) {
    public AuthBossBarSettings(boolean enabled, BossBarColor color, BossBarOverlay overlay) {
        this(enabled, color, overlay, true);
    }

    public AuthBossBarSettings {
        color = color != null ? color : BossBarColor.GREEN;
        overlay = overlay != null ? overlay : BossBarOverlay.PROGRESS;
    }

    public static AuthBossBarSettings defaults() {
        return new AuthBossBarSettings(false, BossBarColor.GREEN, BossBarOverlay.PROGRESS, true);
    }
}
