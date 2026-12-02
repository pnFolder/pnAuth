package ru.privatenull.pnauth.event;

import java.util.Objects;

/**
 * Fired when an administrator triggers {@code /auth broadcast <message>} to announce text across the network.
 */
public final class BroadcastRequestedEvent extends AuthEvent {
    private final String message;

    public BroadcastRequestedEvent(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BroadcastRequestedEvent that)) {
            return false;
        }
        return Objects.equals(message, that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(message);
    }

    @Override
    public String toString() {
        return "BroadcastRequestedEvent["
                + "message=" + message
                + ']';
    }
}
