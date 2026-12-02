package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.verification.VerificationBinding;

import java.util.Objects;
import java.util.Optional;

/**
 * Fired after a player successfully binds or replaces their active verification provider.
 */
public final class VerificationBoundEvent extends AuthEvent {
    private final VerificationBinding binding;
    private final VerificationBinding previousBinding;

    public VerificationBoundEvent(VerificationBinding binding, VerificationBinding previousBinding) {
        this.binding = Objects.requireNonNull(binding, "binding");
        this.previousBinding = previousBinding;
    }

    public VerificationBinding binding() {
        return binding;
    }

    public Optional<VerificationBinding> previousBinding() {
        return Optional.ofNullable(previousBinding);
    }
}
