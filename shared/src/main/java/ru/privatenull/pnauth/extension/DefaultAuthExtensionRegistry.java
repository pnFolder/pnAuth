package ru.privatenull.pnauth.extension;

import java.util.Comparator;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Default thread-safe {@link AuthExtensionRegistry} implementation evaluating prioritized policy hooks.
 */
public class DefaultAuthExtensionRegistry implements AuthExtensionRegistry {
    private final CopyOnWriteArrayList<HookEntry> hooks = new CopyOnWriteArrayList<>();

    @Override
    public AuthExtensionRegistration register(String id, int priority, AuthPolicyHook hook) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("extension id is required");
        }
        Objects.requireNonNull(hook, "hook");
        HookEntry entry = new HookEntry(id, priority, hook);
        hooks.add(entry);
        hooks.sort(Comparator.comparingInt(HookEntry::priority).reversed());
        return () -> hooks.remove(entry);
    }

    @Override
    public CompletionStage<AuthPolicyDecision> evaluate(AuthOperationContext context) {
        return evaluateHook(context, 0);
    }

    private CompletionStage<AuthPolicyDecision> evaluateHook(AuthOperationContext context, int index) {
        if (index >= hooks.size()) {
            return CompletableFuture.completedFuture(AuthPolicyDecision.allow());
        }
        CompletionStage<AuthPolicyDecision> result;
        try {
            result = hooks.get(index).hook().before(context);
        } catch (Throwable error) {
            result = CompletableFuture.completedFuture(AuthPolicyDecision.deny("Extension failed"));
        }
        return result.handle((decision, error) ->
                (error == null && decision != null) ? decision : AuthPolicyDecision.deny("Extension failed")
        ).thenCompose(decision -> {
            if (decision instanceof AuthPolicyDecision.Allow) {
                return evaluateHook(context, index + 1);
            }
            return CompletableFuture.completedFuture(decision);
        });
    }

    private record HookEntry(String id, int priority, AuthPolicyHook hook) {
    }
}
