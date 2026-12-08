package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired when a player session transitions to {@link ru.privatenull.pnauth.api.AuthStatus#AUTHENTICATED},
 * indicating the authentication {@link Cause}.
 */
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

    /** Reason why the player session became authenticated. */
    public enum Cause {
        /** Authenticated immediately upon account registration. */
        REGISTER,
        /** Authenticated via password verification. */
        PASSWORD,
        /** Authenticated after completing the second-factor TOTP challenge. */
        TOTP,
        /** Authenticated automatically via Mojang premium (online-mode) verification. */
        PREMIUM,
        /** Authenticated via an active persisted session from the same IP. */
        SESSION,
        /** Authenticated forcibly by an administrator ({@code /auth forcelogin}). */
        ADMIN,
        /** Let in without a password by an addon through {@link SessionDecisionEvent#bypass()}. */
        BYPASS
    }
}
