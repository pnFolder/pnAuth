package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired when a player disconnects and their in-memory session state is cleared.
 */
public final class UserQuitEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;

    public UserQuitEvent(UUID uniqueId, String username) {
        this.uniqueId = uniqueId;
        this.username = username;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserQuitEvent that)) {
            return false;
        }
        return Objects.equals(uniqueId, that.uniqueId) && Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username);
    }

    @Override
    public String toString() {
        return "UserQuitEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ']';
    }
}
