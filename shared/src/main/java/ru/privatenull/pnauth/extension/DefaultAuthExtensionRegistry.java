package ru.privatenull.pnauth.extension;

import org.pnfolder.pnlibrary.api.logging.PnLogger;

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

    private final PnLogger logger;

    public DefaultAuthExtensionRegistry() {
        this(null);
    }

    /** {@code logger} — куда писать, почему расширение сорвало вход; без него отказ остаётся молчаливым. */
    public DefaultAuthExtensionRegistry(PnLogger logger) {
        this.logger = logger;
    }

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
        HookEntry entry = hooks.get(index);
        CompletionStage<AuthPolicyDecision> result;
        try {
            result = Objects.requireNonNull(entry.hook().before(context), "hook returned null");
        } catch (Throwable error) {
            result = CompletableFuture.failedFuture(error);
        }
        return result.handle((decision, error) -> {
            if (error == null && decision != null) {
                return decision;
            }
            report(entry.id(), error);
            return AuthPolicyDecision.deny("Extension failed");
        }).thenCompose(decision -> {
            if (decision instanceof AuthPolicyDecision.Allow) {
                return evaluateHook(context, index + 1);
            }
            return CompletableFuture.completedFuture(decision);
        });
    }

    private void report(String id, Throwable error) {
        if (logger != null) {
            String message = "Расширение «" + id + "» не дало решения, операция отклонена";
            logger.error(message, error != null ? error : new IllegalStateException("hook returned null"));
        }
    }

    private record HookEntry(String id, int priority, AuthPolicyHook hook) {
    }
}
