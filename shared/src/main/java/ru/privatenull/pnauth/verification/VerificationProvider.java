package ru.privatenull.pnauth.verification;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Pluggable verification method (for example Telegram, Discord, or VK) managed by {@link VerificationService}.
 */
public interface VerificationProvider {
    /** Unique lowercase-friendly identifier of this verification method (for example {@code "telegram"}). */
    String id();

    /** Human-readable display name shown in UIs or commands. */
    default String displayName() {
        return id();
    }

    /**
     * Sends a plain message through this messenger to its user or chat ID. Completes with {@code false}
     * when the provider cannot send here, for example on a proxy whose bot runs in the Hub.
     */
    default CompletableFuture<Boolean> sendMessage(String chat, String text) {
        return CompletableFuture.completedFuture(false);
    }

    /** Sends a verification challenge to the user for the supplied active request. */
    void verify(VerificationRequest request);

    /** Handles a one-time code entered by the player via {@link VerificationService#submitCode}. */
    default void onCodeInput(VerificationRequest request, String code) {
    }

    /** Called when the verification request ends (approved, denied, timed out, quit, or cancelled). */
    default void onClose(VerificationRequest request, VerificationEndReason reason) {
    }

    /** Maximum wait duration before an unconfirmed request expires automatically. */
    default Duration defaultTimeout() {
        return Duration.ofMinutes(2);
    }

    /**
     * Optional built-in ActionBar/BossBar text shown while waiting.
     *
     * <p>Defaults to empty string so addons have full control over chat messages, titles, or custom BossBars
     * via {@link ru.privatenull.pnauth.event.VerificationStartedEvent}.
     */
    default String waitingMessage(VerificationBinding binding) {
        return "";
    }
}
