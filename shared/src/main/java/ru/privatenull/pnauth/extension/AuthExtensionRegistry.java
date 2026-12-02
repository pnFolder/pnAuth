package ru.privatenull.pnauth.extension;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

/**
 * Registry for {@link AuthPolicyHook} extensions and their pending external {@link VerificationTicket}s.
 */
public interface AuthExtensionRegistry {
    /** Registers a policy hook with the given extension id and priority (higher priority runs first). */
    AuthExtensionRegistration register(String id, int priority, AuthPolicyHook hook);

    /** Evaluates all registered policy hooks for the supplied operation context. */
    CompletionStage<AuthPolicyDecision> evaluate(AuthOperationContext context);

    /** Returns the active pending verification ticket for the player, if any. */
    Optional<VerificationTicket> pending(UUID uniqueId);

    /** Marks the ticket with {@code ticketId} as approved so the retried operation can proceed. */
    boolean approve(String ticketId);

    /** Marks the ticket with {@code ticketId} as denied. */
    boolean deny(String ticketId);

    /** Subscribes a listener notified whenever a new verification ticket is created. */
    AuthExtensionRegistration onTicket(Consumer<VerificationTicket> listener);
}
