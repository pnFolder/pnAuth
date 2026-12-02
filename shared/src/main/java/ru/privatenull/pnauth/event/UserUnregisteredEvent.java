package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired after a player account is permanently unregistered/deleted (by the player or an administrator).
 */
public final class UserUnregisteredEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final boolean administrative;

    public UserUnregisteredEvent(UUID uniqueId, String username, boolean administrative) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.administrative = administrative;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public boolean administrative() {
        return administrative;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserUnregisteredEvent that)) {
            return false;
        }
        return administrative == that.administrative
                && Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, administrative);
    }

    @Override
    public String toString() {
        return "UserUnregisteredEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", administrative=" + administrative
                + ']';
    }
}
