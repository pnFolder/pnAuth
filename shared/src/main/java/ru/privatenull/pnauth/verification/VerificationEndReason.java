package ru.privatenull.pnauth.verification;

/**
 * Terminal outcome of a {@link VerificationRequest}.
 */
public enum VerificationEndReason {
    /** Verification succeeded and the paused operation was allowed to continue. */
    APPROVED,
    /** Verification was explicitly rejected by the provider or user. */
    DENIED,
    /** Verification expired without a decision within its timeout window. */
    TIMEOUT,
    /** The player disconnected before completing verification. */
    PLAYER_QUIT,
    /** Verification was cancelled externally (for example due to session revocation or shutdown). */
    CANCELLED
}
