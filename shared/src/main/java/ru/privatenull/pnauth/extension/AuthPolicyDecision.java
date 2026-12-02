package ru.privatenull.pnauth.extension;

import java.time.Duration;

/**
 * Outcome returned by an {@link AuthPolicyHook} when evaluating an {@link AuthOperationContext}.
 *
 * @param type policy decision: allow, deny, or require external verification
 * @param provider verification provider identifier (used when {@code type} is {@link Type#REQUIRE_VERIFICATION})
 * @param message denial reason or verification prompt shown to the player
 * @param lifetime lifetime of the created verification ticket (defaults to 5 minutes when non-positive)
 */
public record AuthPolicyDecision(Type type, String provider, String message, Duration lifetime) {
    /** Possible policy evaluation outcomes. */
    public enum Type {
        /** Allow the operation to proceed. */
        ALLOW,
        /** Reject the operation with the supplied message. */
        DENY,
        /** Pause execution and require approval via an external verification ticket. */
        REQUIRE_VERIFICATION
    }

    /** Allows the operation to proceed. */
    public static AuthPolicyDecision allow() {
        return new AuthPolicyDecision(Type.ALLOW, "", "", Duration.ZERO);
    }

    /** Rejects the operation with the given message. */
    public static AuthPolicyDecision deny(String message) {
        return new AuthPolicyDecision(Type.DENY, "", message, Duration.ZERO);
    }

    /** Requires external verification via {@code provider} within {@code lifetime}. */
    public static AuthPolicyDecision requireVerification(String provider, String message, Duration lifetime) {
        if (provider == null || provider.isBlank()) {
            throw new IllegalArgumentException("provider is required");
        }
        Duration effectiveLifetime = (lifetime == null || lifetime.isNegative() || lifetime.isZero())
                ? Duration.ofMinutes(5)
                : lifetime;
        return new AuthPolicyDecision(Type.REQUIRE_VERIFICATION, provider, message, effectiveLifetime);
    }
}
