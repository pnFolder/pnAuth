package ru.privatenull.pnauth.extension;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class DefaultAuthExtensionRegistryTest {
    @Test
    void returnsChallengeDirectlyWithoutTicketState() {
        DefaultAuthExtensionRegistry registry = new DefaultAuthExtensionRegistry();
        AtomicInteger calls = new AtomicInteger();
        registry.register(
                "discord",
                100,
                AuthOperation.LOGIN,
                AuthPhase.CREDENTIAL_VERIFIED,
                ctx -> {
                    calls.incrementAndGet();
                    return AuthPolicyDecision.challenge(
                            "Approve the login in Discord",
                            Duration.ofMinutes(2),
                            challenge -> {
                            }
                    );
                }
        );

        UUID player = UUID.randomUUID();
        AuthOperationContext verifyContext = new AuthOperationContext(
                AuthOperation.LOGIN,
                AuthPhase.CREDENTIAL_VERIFIED,
                player,
                "Alex",
                "127.0.0.1"
        );
        AuthOperationContext otherPhaseContext = new AuthOperationContext(
                AuthOperation.LOGIN,
                AuthPhase.REQUEST,
                player,
                "Alex",
                "127.0.0.1"
        );

        AuthPolicyDecision decision = registry.evaluate(verifyContext).toCompletableFuture().join();
        AuthPolicyDecision.Challenge challenge = assertInstanceOf(AuthPolicyDecision.Challenge.class, decision);
        assertEquals("Approve the login in Discord", challenge.prompt());
        assertEquals(Duration.ofMinutes(2), challenge.timeout());
        assertInstanceOf(AuthPolicyDecision.Allow.class, registry.evaluate(otherPhaseContext).toCompletableFuture().join());
        assertEquals(1, calls.get());
    }

    @Test
    void higherPriorityHookCanDenyBeforeOtherExtensions() {
        DefaultAuthExtensionRegistry registry = new DefaultAuthExtensionRegistry();
        AtomicInteger lower = new AtomicInteger();
        registry.register("lower", 1, ignored -> {
            lower.incrementAndGet();
            return CompletableFuture.completedFuture(AuthPolicyDecision.allow());
        });
        registry.register("network-policy", 100, ignored ->
                CompletableFuture.completedFuture(AuthPolicyDecision.deny("blocked network"))
        );

        AuthPolicyDecision decision = registry.evaluate(
                AuthOperationContext.user(
                        AuthOperation.LOGIN,
                        UUID.randomUUID(),
                        "Alex",
                        "127.0.0.1"
                )
        ).toCompletableFuture().join();

        AuthPolicyDecision.Deny deny = assertInstanceOf(AuthPolicyDecision.Deny.class, decision);
        assertEquals("blocked network", deny.message());
        assertEquals(0, lower.get());
    }

    @Test
    void brokenHookDeniesTheOperation() {
        DefaultAuthExtensionRegistry registry = new DefaultAuthExtensionRegistry();
        registry.register("throws", 2, ignored -> {
            throw new IllegalStateException("boom");
        });

        AuthPolicyDecision decision = registry.evaluate(
                AuthOperationContext.user(AuthOperation.LOGIN, UUID.randomUUID(), "Alex", "127.0.0.1")
        ).toCompletableFuture().join();

        assertInstanceOf(AuthPolicyDecision.Deny.class, decision);
    }
}
