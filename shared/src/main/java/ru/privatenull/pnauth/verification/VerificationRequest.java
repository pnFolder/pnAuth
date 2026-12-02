package ru.privatenull.pnauth.verification;

import ru.privatenull.pnauth.extension.AuthOperation;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Active verification attempt passed to a {@link VerificationProvider} when an operation requires confirmation.
 *
 * <p>Provides full player/operation context, per-request custom attributes (for storing values such as
 * external message IDs), and thread-safe {@link #approve()} / {@link #deny(String)} controls.
 */
public interface VerificationRequest {
    /** Returns the unique identifier of this verification attempt. */
    UUID requestId();

    /** Returns the player UUID associated with this request. */
    UUID uniqueId();

    /** Returns the player username associated with this request. */
    String username();

    /** Returns the player IP address if available. */
    String ip();

    /** Returns the paused authentication operation (for example {@link AuthOperation#LOGIN}). */
    AuthOperation operation();

    /** Returns the player's active provider binding. */
    VerificationBinding binding();

    /** Returns when this request automatically expires. */
    Instant expiresAt();

    /** Returns {@code true} if this request is still awaiting a decision. */
    boolean isPending();

    /** Stores a custom attribute scoped to the lifetime of this verification request. */
    void set(String key, String value);

    /** Reads a custom attribute previously attached via {@link #set(String, String)}. */
    Optional<String> get(String key);

    /** Returns an unmodifiable snapshot of custom attributes currently attached to this request. */
    Map<String, String> attributes();

    /** Approves this verification request and resumes the paused operation. */
    boolean approve();

    /** Rejects this verification request without a custom reason. */
    default boolean deny() {
        return deny(null);
    }

    /** Rejects this verification request with an optional user-facing reason. */
    boolean deny(String reason);
}
