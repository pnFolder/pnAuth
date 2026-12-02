package ru.privatenull.pnauth.display;

import java.time.Duration;

/** Controls a persistent action bar. */
public interface ActionBarHandle extends DisplayHandle {
    void text(String text);

    void refreshInterval(Duration interval);

    void sendNow();
}
