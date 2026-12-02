package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.api.DialogPreference;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired when a player updates their client UI dialog preference ({@link DialogPreference}).
 */
public final class DialogPreferenceChangedEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final DialogPreference preference;

    public DialogPreferenceChangedEvent(UUID uniqueId, String username, DialogPreference preference) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.preference = preference;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public DialogPreference preference() {
        return preference;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DialogPreferenceChangedEvent that)) {
            return false;
        }
        return Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username)
                && preference == that.preference;
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, preference);
    }

    @Override
    public String toString() {
        return "DialogPreferenceChangedEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", preference=" + preference
                + ']';
    }
}
