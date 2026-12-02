package ru.privatenull.pnauth.event;

import java.util.UUID;

/** Base event for all pnAuth domain events tied to a specific player account. */
public abstract class UserAuthEvent extends AuthEvent {
    /** Returns the player's UUID. */
    public abstract UUID uniqueId();

    /** Returns the player's username. */
    public abstract String username();
}
