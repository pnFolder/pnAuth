package ru.privatenull.pnauth.extension;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Outcome returned by an {@link AuthPolicyHook} when evaluating an {@link AuthOperationContext}.
 */
public sealed interface AuthPolicyDecision
        permits AuthPolicyDecision.Allow, AuthPolicyDecision.Deny, AuthPolicyDecision.Challenge {

    /** Allows the operation to proceed. */
    record Allow() implements AuthPolicyDecision {
        private static final Allow INSTANCE = new Allow();
    }

    /** Rejects the operation with the supplied {@code message}. */
    record Deny(String message) implements AuthPolicyDecision {
        public Deny {
            message = message != null ? message : "";
        }
    }

    /**
     * Suspends execution and asks an external or interactive handler to confirm the operation.
     *
     * @param prompt message displayed to the player while waiting
     * @param timeout maximum duration to wait before expiring (defaults to 5 minutes when non-positive)
     * @param onStart callback invoked once the challenge is active, receiving the {@link AuthChallenge} handle
     */
    record Challenge(String prompt, Duration timeout, Consumer<AuthChallenge> onStart) implements AuthPolicyDecision {
        public Challenge {
            prompt = prompt != null ? prompt : "";
            timeout = (timeout == null || timeout.isNegative() || timeout.isZero())
                    ? Duration.ofMinutes(5)
                    : timeout;
            Objects.requireNonNull(onStart, "onStart");
        }
    }

    /** Allows the operation to proceed. */
    static AuthPolicyDecision allow() {
        return Allow.INSTANCE;
    }

    /** Rejects the operation with the given message. */
    static AuthPolicyDecision deny(String message) {
        return new Deny(message);
    }

    /** Requires interactive confirmation handled via {@code onStart} within {@code timeout}. */
    static AuthPolicyDecision challenge(String prompt, Duration timeout, Consumer<AuthChallenge> onStart) {
        return new Challenge(prompt, timeout, onStart);
    }

    /** Requires interactive confirmation handled via {@code onStart} with a 5-minute default timeout. */
    static AuthPolicyDecision challenge(String prompt, Consumer<AuthChallenge> onStart) {
        return new Challenge(prompt, Duration.ofMinutes(5), onStart);
    }
}
