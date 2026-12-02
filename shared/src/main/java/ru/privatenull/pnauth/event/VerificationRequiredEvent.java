package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.extension.AuthOperationContext;

import java.time.Instant;
import java.util.Objects;

/**
 * Fired when an {@link ru.privatenull.pnauth.extension.AuthPolicyHook} suspends an operation
 * and starts an interactive {@link ru.privatenull.pnauth.extension.AuthChallenge}.
 */
public final class VerificationRequiredEvent extends AuthEvent {
    private final AuthOperationContext context;
    private final String prompt;
    private final Instant expiresAt;

    public VerificationRequiredEvent(AuthOperationContext context, String prompt, Instant expiresAt) {
        this.context = context;
        this.prompt = prompt;
        this.expiresAt = expiresAt;
    }

    public AuthOperationContext context() {
        return context;
    }

    public String prompt() {
        return prompt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof VerificationRequiredEvent that)) {
            return false;
        }
        return Objects.equals(context, that.context)
                && Objects.equals(prompt, that.prompt)
                && Objects.equals(expiresAt, that.expiresAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(context, prompt, expiresAt);
    }

    @Override
    public String toString() {
        return "VerificationRequiredEvent["
                + "context=" + context
                + ", prompt=" + prompt
                + ", expiresAt=" + expiresAt
                + ']';
    }
}
