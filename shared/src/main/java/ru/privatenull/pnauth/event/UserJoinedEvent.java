package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.api.AuthStatus;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired after a player joins and their initial {@link AuthStatus} has been resolved.
 */
public final class UserJoinedEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final String ip;
    private final AuthStatus status;

    public UserJoinedEvent(UUID uniqueId, String username, String ip, AuthStatus status) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.ip = ip;
        this.status = status;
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

    public AuthStatus status() {
        return status;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserJoinedEvent that)) {
            return false;
        }
        return Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username)
                && Objects.equals(ip, that.ip)
                && status == that.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, ip, status);
    }

    @Override
    public String toString() {
        return "UserJoinedEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", ip=" + ip
                + ", status=" + status
                + ']';
    }
}
