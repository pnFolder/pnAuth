package ru.privatenull.pnauth.extension;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;

/**
 * Policy interceptor hook invoked before executing operations defined in {@link AuthOperation}.
 * Allows extensions to allow, deny, or require an interactive {@link AuthChallenge}.
 */
@FunctionalInterface
public interface AuthPolicyHook {
    /**
     * Asynchronously evaluates whether the operation described by {@code context} may proceed.
     *
     * @param context details about the operation, phase, and player
     * @return completion stage yielding an {@link AuthPolicyDecision}
     */
    CompletionStage<AuthPolicyDecision> before(AuthOperationContext context);

    /** Adapts a synchronous policy rule into an {@link AuthPolicyHook}. */
    static AuthPolicyHook sync(Function<AuthOperationContext, AuthPolicyDecision> rule) {
        Objects.requireNonNull(rule, "rule");
        return context -> CompletableFuture.completedFuture(rule.apply(context));
    }
}
