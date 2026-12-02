package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired when TOTP two-factor authentication is enabled (setup confirmed) or disabled for a player.
 */
public final class TotpStateChangedEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final boolean enabled;

    public TotpStateChangedEvent(UUID uniqueId, String username, boolean enabled) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.enabled = enabled;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof TotpStateChangedEvent that)) {
            return false;
        }
        return enabled == that.enabled
                && Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, enabled);
    }

    @Override
    public String toString() {
        return "TotpStateChangedEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", enabled=" + enabled
                + ']';
    }
}
