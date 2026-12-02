package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.extension.VerificationTicket;

import java.util.Objects;

/**
 * Fired when an {@link ru.privatenull.pnauth.extension.AuthPolicyHook} suspends an operation
 * and issues a pending {@link VerificationTicket}.
 */
public final class VerificationRequiredEvent extends AuthEvent {
    private final VerificationTicket ticket;

    public VerificationRequiredEvent(VerificationTicket ticket) {
        this.ticket = ticket;
    }

    public VerificationTicket ticket() {
        return ticket;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof VerificationRequiredEvent that)) {
            return false;
        }
        return Objects.equals(ticket, that.ticket);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ticket);
    }

    @Override
    public String toString() {
        return "VerificationRequiredEvent["
                + "ticket=" + ticket
                + ']';
    }
}
