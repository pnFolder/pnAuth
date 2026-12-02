package ru.privatenull.pnauth.verification;

import java.time.Duration;

/**
 * Pluggable verification method (for example Telegram, Discord, or VK) managed by {@link VerificationService}.
 */
public interface VerificationProvider {
    /** Unique lowercase-friendly identifier of this verification method (for example {@code "telegram"}). */
    String id();

    /** Human-readable display name shown in prompts and UIs. */
    default String displayName() {
        return id();
    }

    /** Starts verification for the supplied active request (for example sending a bot button or code). */
    void start(VerificationRequest request);

    /** Handles a one-time code entered by the player via {@link VerificationService#submitCode}. */
    default void onCodeInput(VerificationRequest request, String code) {
    }

    /** Called once the verification request finishes (approved, denied, timed out, quit, or cancelled). */
    default void onFinished(VerificationRequest request, VerificationEndReason reason) {
    }

    /** Maximum wait duration before an unconfirmed request expires automatically. */
    default Duration defaultTimeout() {
        return Duration.ofMinutes(2);
    }

    /** Prompt displayed to the player while waiting for verification. */
    default String prompt(VerificationBinding binding) {
        return "Verification required: " + displayName();
    }
}
