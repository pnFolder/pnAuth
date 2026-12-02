package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired after an account password is changed by the player or an administrator.
 */
public final class PasswordChangedEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final boolean administrative;

    public PasswordChangedEvent(UUID uniqueId, String username, boolean administrative) {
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
        if (!(other instanceof PasswordChangedEvent that)) {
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
        return "PasswordChangedEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", administrative=" + administrative
                + ']';
    }
}
