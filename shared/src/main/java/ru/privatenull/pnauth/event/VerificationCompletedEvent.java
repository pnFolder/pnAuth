package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.verification.VerificationEndReason;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired when a {@link ru.privatenull.pnauth.verification.VerificationRequest} reaches a terminal outcome.
 */
public final class VerificationCompletedEvent extends AuthEvent {
    private final UUID requestId;
    private final UUID uniqueId;
    private final String providerId;
    private final AuthOperation operation;
    private final VerificationEndReason reason;

    public VerificationCompletedEvent(
            UUID requestId,
            UUID uniqueId,
            String providerId,
            AuthOperation operation,
            VerificationEndReason reason
    ) {
        this.requestId = Objects.requireNonNull(requestId, "requestId");
        this.uniqueId = Objects.requireNonNull(uniqueId, "uniqueId");
        this.providerId = Objects.requireNonNull(providerId, "providerId");
        this.operation = Objects.requireNonNull(operation, "operation");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public UUID requestId() {
        return requestId;
    }

    public UUID uniqueId() {
        return uniqueId;
    }

    public String providerId() {
        return providerId;
    }

    public AuthOperation operation() {
        return operation;
    }

    public VerificationEndReason reason() {
        return reason;
    }

    public boolean approved() {
        return reason == VerificationEndReason.APPROVED;
    }
}
