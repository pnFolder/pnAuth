package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

public final class UserAuthenticatedEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final Cause cause;

    public UserAuthenticatedEvent(UUID uniqueId, String username, Cause cause) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.cause = cause;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public Cause cause() {
        return cause;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof UserAuthenticatedEvent that)) {
            return false;
        }
        return Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username)
                && cause == that.cause;
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, cause);
    }

    @Override
    public String toString() {
        return "UserAuthenticatedEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", cause=" + cause
                + ']';
    }

    public enum Cause {
        REGISTER,
        PASSWORD,
        TOTP,
        PREMIUM,
        SESSION,
        ADMIN
    }
}
