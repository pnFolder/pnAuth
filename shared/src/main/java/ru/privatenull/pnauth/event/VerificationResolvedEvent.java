package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.extension.AuthOperationContext;

import java.util.Objects;

/**
 * Fired when an active {@link ru.privatenull.pnauth.extension.AuthChallenge} is approved,
 * denied, expired, or cancelled.
 */
public final class VerificationResolvedEvent extends AuthEvent {
    private final AuthOperationContext context;
    private final boolean approved;
    private final String reason;

    public VerificationResolvedEvent(AuthOperationContext context, boolean approved, String reason) {
        this.context = context;
        this.approved = approved;
        this.reason = reason;
    }

    public AuthOperationContext context() {
        return context;
    }

    public boolean approved() {
        return approved;
    }

    public String reason() {
        return reason;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof VerificationResolvedEvent that)) {
            return false;
        }
        return approved == that.approved
                && Objects.equals(context, that.context)
                && Objects.equals(reason, that.reason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(context, approved, reason);
    }

    @Override
    public String toString() {
        return "VerificationResolvedEvent["
                + "context=" + context
                + ", approved=" + approved
                + ", reason=" + reason
                + ']';
    }
}
