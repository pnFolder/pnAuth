package ru.privatenull.pnauth.display.handle;

import java.time.Duration;
import java.util.UUID;

/** A mutable, server-owned UI element with a stable identity for one player. */
public interface DisplayHandle extends AutoCloseable {
    UUID playerId();

    String displayId();

    boolean active();

    boolean paused();

    void pause();

    void resume();

    void lifetime(Duration lifetime);

    @Override
    void close();
}
