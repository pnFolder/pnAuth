package ru.privatenull.pnauth.extension;

import java.time.Instant;
import java.util.UUID;

/**
 * Pending external verification request issued when an {@link AuthPolicyHook} returns
 * {@link AuthPolicyDecision.Type#REQUIRE_VERIFICATION}.
 *
 * @param id unique ticket identifier
 * @param provider verification provider handling the request (for example Telegram, Discord, or custom webhook)
 * @param uniqueId player UUID associated with the operation
 * @param username player username
 * @param operation operation awaiting verification
 * @param message prompt message displayed to the player
 * @param expiresAt expiration timestamp after which the ticket becomes invalid
 * @param status current resolution status of the ticket
 */
public record VerificationTicket(
        String id,
        String provider,
        UUID uniqueId,
        String username,
        AuthOperation operation,
        String message,
        Instant expiresAt,
        Status status
) {
    /** Lifecycle states of a {@link VerificationTicket}. */
    public enum Status {
        /** Awaiting confirmation or denial from the verification provider. */
        PENDING,
        /** Approved by the verification provider; the operation may proceed on retry. */
        APPROVED,
        /** Explicitly denied by the verification provider. */
        DENIED,
        /** Expired before a decision was received. */
        EXPIRED
    }
}
