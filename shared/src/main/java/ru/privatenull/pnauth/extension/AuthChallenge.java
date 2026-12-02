package ru.privatenull.pnauth.extension;

import java.time.Instant;
import java.util.UUID;

/**
 * Active confirmation handle issued when an {@link AuthPolicyHook} returns
 * {@link AuthPolicyDecision#challenge(String, java.time.Duration, java.util.function.Consumer)}.
 *
 * <p>External integrations (such as Telegram, Discord, or custom dialog handlers) retain this handle
 * and call {@link #approve()} or {@link #deny(String)} from any thread once the user responds.
 */
public interface AuthChallenge {
    /** Returns the operation context that triggered this challenge. */
    AuthOperationContext context();

    /** Convenience accessor returning {@code context().uniqueId()}. */
    default UUID uniqueId() {
        return context().uniqueId();
    }

    /** Convenience accessor returning {@code context().username()}. */
    default String username() {
        return context().username();
    }

    /** Convenience accessor returning {@code context().operation()}. */
    default AuthOperation operation() {
        return context().operation();
    }

    /** Returns the prompt message shown to the player while awaiting confirmation. */
    String prompt();

    /** Returns the timestamp after which this challenge expires automatically. */
    Instant expiresAt();

    /** Returns {@code true} if the challenge is still waiting for a decision and has not expired. */
    boolean isPending();

    /**
     * Approves the challenge and resumes the paused operation.
     *
     * @return {@code true} if the challenge transitioned from pending to approved
     */
    boolean approve();

    /**
     * Denies the challenge without a custom reason.
     *
     * @return {@code true} if the challenge transitioned from pending to denied
     */
    default boolean deny() {
        return deny(null);
    }

    /**
     * Denies the challenge with an optional reason message.
     *
     * @param reason optional denial reason
     * @return {@code true} if the challenge transitioned from pending to denied
     */
    boolean deny(String reason);
}
