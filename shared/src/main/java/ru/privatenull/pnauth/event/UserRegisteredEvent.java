package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired after a new player account is registered (by the player or by an administrator).
 */
public final class UserRegisteredEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final String ip;
    private final boolean administrative;

    public UserRegisteredEvent(UUID uniqueId, String username, String ip, boolean administrative) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.ip = ip;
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

    public String ip() {
        return ip;
    }

    public boolean administrative() {
        return administrative;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserRegisteredEvent that)) {
            return false;
        }
        return administrative == that.administrative
                && Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username)
                && Objects.equals(ip, that.ip);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, ip, administrative);
    }

    @Override
    public String toString() {
        return "UserRegisteredEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", ip=" + ip
                + ", administrative=" + administrative
                + ']';
    }
}
