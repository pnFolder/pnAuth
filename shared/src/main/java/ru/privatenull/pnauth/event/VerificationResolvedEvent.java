package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.extension.VerificationTicket;

import java.util.Objects;

/**
 * Fired when a pending {@link VerificationTicket} is approved or denied.
 */
public final class VerificationResolvedEvent extends AuthEvent {
    private final VerificationTicket ticket;

    public VerificationResolvedEvent(VerificationTicket ticket) {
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
        if (!(other instanceof VerificationResolvedEvent that)) {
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
        return "VerificationResolvedEvent["
                + "ticket=" + ticket
                + ']';
    }
}
