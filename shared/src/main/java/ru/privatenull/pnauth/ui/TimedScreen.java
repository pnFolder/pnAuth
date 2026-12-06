package ru.privatenull.pnauth.ui;

import java.time.Duration;
import java.util.UUID;
import ru.privatenull.pnauth.display.Screen;
import ru.privatenull.pnauth.display.ScreenAnimation;
import ru.privatenull.pnauth.display.handle.TitleHandle;
import ru.privatenull.pnauth.display.model.TitleOptions;
import ru.privatenull.pnauth.platform.AuthEnvironment;

/** Крупная надпись на экране на заданное время; кадры экрана крутятся, пока она висит. */
final class TimedScreen {
    private TimedScreen() {
    }

    static void show(AuthEnvironment platform, UUID playerId, String id, Screen screen,
                     Duration fadeIn, Duration stay, Duration fadeOut) {
        ScreenAnimation.stop(playerId);
        if (screen.empty()) {
            return;
        }
        Duration length = fadeIn.plus(stay).plus(fadeOut);
        TitleHandle title = platform.getDisplay().title(playerId, id, new TitleOptions(
            screen.titleAt(Duration.ZERO), screen.subtitleAt(Duration.ZERO),
            fadeIn, stay, fadeOut, Duration.ZERO, length));
        ScreenAnimation.play(playerId, screen, length, (top, bottom, left) -> {
            Duration rest = left.minus(fadeOut);
            title.timings(Duration.ZERO, rest.isNegative() ? Duration.ZERO : rest, fadeOut);
            title.title(top);
            title.subtitle(bottom);
        });
    }
}
