package ru.privatenull.pnauth.display.handle;

import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.display.model.Easing;

import java.time.Duration;

/** Controls a persistent boss bar. */
public interface BossBarHandle extends DisplayHandle {
    void text(String text);

    void progress(float progress);

    void color(BossBarColor color);

    void overlay(BossBarOverlay overlay);

    void properties(boolean darkenScreen, boolean playBossMusic, boolean createWorldFog);

    void animateProgress(float target, Duration duration, Easing easing);
}
