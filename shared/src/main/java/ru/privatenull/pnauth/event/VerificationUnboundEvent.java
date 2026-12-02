package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.verification.VerificationBinding;

import java.util.Objects;

/**
 * Fired after a player's active verification binding is removed.
 */
public final class VerificationUnboundEvent extends AuthEvent {
    private final VerificationBinding previousBinding;

    public VerificationUnboundEvent(VerificationBinding previousBinding) {
        this.previousBinding = Objects.requireNonNull(previousBinding, "previousBinding");
    }

    public VerificationBinding previousBinding() {
        return previousBinding;
    }
}
