package ru.privatenull.pnauth.extension;

import java.util.concurrent.CompletionStage;

/**
 * Policy extension hook invoked before executing operations defined in {@link AuthOperation}.
 * Allows external plugins or modules to allow, deny, or require secondary verification for an operation.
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
}
