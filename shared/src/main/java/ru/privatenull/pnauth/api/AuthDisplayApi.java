package ru.privatenull.pnauth.api;

import ru.privatenull.pnauth.display.PlayerDisplay;

/** Exposes the {@link PlayerDisplay} facade for showing titles, action bars, and boss bars to players. */
public interface AuthDisplayApi {
    /** Returns the active player display facade. */
    PlayerDisplay display();
}
