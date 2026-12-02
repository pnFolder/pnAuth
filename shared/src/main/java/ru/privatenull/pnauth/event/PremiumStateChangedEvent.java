package ru.privatenull.pnauth.event;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired when an account's Mojang premium (online-mode) flag is enabled or disabled.
 */
public final class PremiumStateChangedEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final boolean premium;

    public PremiumStateChangedEvent(UUID uniqueId, String username, boolean premium) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.premium = premium;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public boolean premium() {
        return premium;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PremiumStateChangedEvent that)) {
            return false;
        }
        return premium == that.premium
                && Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, premium);
    }

    @Override
    public String toString() {
        return "PremiumStateChangedEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", premium=" + premium
                + ']';
    }
}
