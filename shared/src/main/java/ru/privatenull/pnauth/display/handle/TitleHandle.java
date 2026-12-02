package ru.privatenull.pnauth.display.handle;

import java.time.Duration;

/** Controls a title/subtitle presentation. */
public interface TitleHandle extends DisplayHandle {
    void title(String title);

    void subtitle(String subtitle);

    void timings(Duration fadeIn, Duration stay, Duration fadeOut);

    void repeatInterval(Duration interval);

    void showNow();

    void clear();

    /** Releases the server-side handle without sending a clear packet. */
    void release();
}
