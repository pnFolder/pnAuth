package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.verification.VerificationBinding;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Fired when a {@link ru.privatenull.pnauth.verification.VerificationRequest} begins,
 * allowing proxy extensions to render custom chat messages, titles, sounds, or dialogs.
 */
public final class VerificationStartedEvent extends AuthEvent {
    private final UUID requestId;
    private final UUID uniqueId;
    private final String username;
    private final VerificationBinding binding;
    private final AuthOperation operation;
    private final Instant expiresAt;

    public VerificationStartedEvent(
            UUID requestId,
            UUID uniqueId,
            String username,
            VerificationBinding binding,
            AuthOperation operation,
            Instant expiresAt
    ) {
        this.requestId = Objects.requireNonNull(requestId, "requestId");
        this.uniqueId = Objects.requireNonNull(uniqueId, "uniqueId");
        this.username = username != null ? username : "";
        this.binding = Objects.requireNonNull(binding, "binding");
        this.operation = Objects.requireNonNull(operation, "operation");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public UUID requestId() {
        return requestId;
    }

    public UUID uniqueId() {
        return uniqueId;
    }

    public String username() {
        return username;
    }

    public VerificationBinding binding() {
        return binding;
    }

    public AuthOperation operation() {
        return operation;
    }

    public Instant expiresAt() {
        return expiresAt;
    }
}
