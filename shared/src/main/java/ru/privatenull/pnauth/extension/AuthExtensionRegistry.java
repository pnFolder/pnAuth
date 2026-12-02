package ru.privatenull.pnauth.extension;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;

/**
 * Registry for prioritized {@link AuthPolicyHook} interceptors evaluated before guarded operations.
 */
public interface AuthExtensionRegistry {
    /** Registers an asynchronous policy hook with the given id and priority (higher priority runs first). */
    AuthExtensionRegistration register(String id, int priority, AuthPolicyHook hook);

    /** Registers a synchronous rule evaluated for all operations and phases. */
    default AuthExtensionRegistration registerSync(
            String id,
            int priority,
            Function<AuthOperationContext, AuthPolicyDecision> rule
    ) {
        return register(id, priority, AuthPolicyHook.sync(rule));
    }

    /** Registers a rule evaluated only when both {@code operation} and {@code phase} match. */
    default AuthExtensionRegistration register(
            String id,
            int priority,
            AuthOperation operation,
            AuthPhase phase,
            Function<AuthOperationContext, AuthPolicyDecision> rule
    ) {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(rule, "rule");
        AuthPolicyHook hook = context -> CompletableFuture.completedFuture(
                (context.operation() == operation && context.phase() == phase)
                        ? rule.apply(context)
                        : AuthPolicyDecision.allow()
        );
        return register(id, priority, hook);
    }

    /** Evaluates all registered policy hooks in priority order for the supplied operation context. */
    CompletionStage<AuthPolicyDecision> evaluate(AuthOperationContext context);
}
