package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.display.handle.DisplayHandle;
import ru.privatenull.pnauth.display.model.ActionBarOptions;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.event.AuthOperationCompletedEvent;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.PreAuthOperationEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.VerificationRequiredEvent;
import ru.privatenull.pnauth.event.VerificationResolvedEvent;
import ru.privatenull.pnauth.extension.AuthChallenge;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Пропускает операции через событие {@link PreAuthOperationEvent} и политики расширений,
 * запускает интерактивные {@link AuthChallenge} при необходимости, выполняет операции в рабочем потоке
 * и публикует итог через {@link AuthOperationCompletedEvent}.
 */
public class OperationGuard {
    private static final Set<AuthOperation> ATTEMPT_OPERATIONS = Set.of(AuthOperation.LOGIN, AuthOperation.TOTP_VERIFY);

    private final AuthState state;
    private final Authenticator authenticator;

    public OperationGuard(AuthState state, Authenticator authenticator) {
        this.state = state;
        this.authenticator = authenticator;
    }

    /** Контекст операции над подключённым игроком. */
    public AuthOperationContext context(AuthOperation operation, UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        String username = (session != null && session.record() != null) ? session.record().realName() : "";
        String ip = session != null ? session.ip() : null;
        return AuthOperationContext.user(operation, uniqueId, username, ip);
    }

    /** Контекст операции администратора над аккаунтом по имени. */
    public AuthOperationContext adminContext(AuthOperation operation, String username) {
        return new AuthOperationContext(operation, null, username, null, Map.of());
    }

    public CompletableFuture<AuthResult> guarded(AuthOperation operation, UUID uniqueId, Supplier<AuthResult> body) {
        return guarded(context(operation, uniqueId), body);
    }

    /**
     * Выполняет операцию, если её не запретили событие и расширения.
     * Если расширение возвращает {@link AuthPolicyDecision.Challenge}, запускает интерактивное подтверждение
     * и автоматически выполняет {@code body} после {@link AuthChallenge#approve()}.
     */
    public CompletableFuture<AuthResult> guarded(AuthOperationContext context, Supplier<AuthResult> body) {
        UUID uniqueId = context.uniqueId();
        Session expected = uniqueId != null ? state.sessions.get(uniqueId) : null;
        if (cancelledByListeners(context) != null) {
            return completed(context, AuthResult.OPERATION_DENIED);
        }
        return state.extensions.evaluate(context).thenCompose(decision -> {
            if (decision instanceof AuthPolicyDecision.Deny) {
                return completed(context, AuthResult.OPERATION_DENIED);
            }
            if (decision instanceof AuthPolicyDecision.Challenge challenge) {
                startChallenge(uniqueId, expected, context, challenge, () -> finish(context, body.get()));
                return completed(context, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED);
            }
            return state.async(() -> {
                if (uniqueId != null && state.sessions.get(uniqueId) != expected) {
                    return AuthResult.NOT_JOINED;
                }
                return body.get();
            }).thenApply(result -> finish(context, result));
        }).toCompletableFuture();
    }

    /** Как {@link #guarded}, но для операций со значением: отказ приходит исключением {@link AuthOperationRejectedException}. */
    public <T> CompletableFuture<T> guardedValue(AuthOperationContext context, Supplier<T> body) {
        Session expected = context.uniqueId() != null ? state.sessions.get(context.uniqueId()) : null;
        Cancellation cancellation = cancelledByListeners(context);
        if (cancellation != null) {
            return CompletableFuture.failedFuture(new AuthOperationRejectedException(AuthResult.OPERATION_DENIED, cancellation.message()));
        }
        return state.extensions.evaluate(context).thenCompose(decision -> {
            if (decision instanceof AuthPolicyDecision.Deny deny) {
                return CompletableFuture.<T>failedFuture(
                        new AuthOperationRejectedException(AuthResult.OPERATION_DENIED, deny.message())
                );
            }
            if (decision instanceof AuthPolicyDecision.Challenge challenge) {
                return CompletableFuture.<T>failedFuture(
                        new AuthOperationRejectedException(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, challenge.prompt())
                );
            }
            return state.async(() -> {
                if (context.uniqueId() != null && state.sessions.get(context.uniqueId()) != expected) {
                    throw new AuthOperationRejectedException(AuthResult.NOT_JOINED, "Authentication session has changed");
                }
                return body.get();
            });
        }).toCompletableFuture();
    }

    /**
     * Вход в две фазы: {@code prepare} проверяет пароль или код, затем расширения решают,
     * пускать ли игрока сразу, отказать или запустить {@link AuthChallenge}.
     */
    public CompletableFuture<AuthResult> authenticateInTwoPhases(
            AuthOperationContext request,
            UserAuthenticatedEvent.Cause cause,
            Supplier<Prepared> prepare
    ) {
        UUID uniqueId = request.uniqueId();
        if (uniqueId == null) {
            throw new IllegalArgumentException("Authentication needs a player");
        }
        if (cancelledByListeners(request) != null) {
            return completed(request, AuthResult.OPERATION_DENIED);
        }
        // Запрос уже ждёт ответа: повторный пароль не должен гасить его и слать новый.
        if (state.activeChallenges.get(uniqueId) instanceof ManagedChallenge waiting && waiting.isPending()
                && waiting.context.operation() == request.operation()
                && waiting.expectedSession == state.sessions.get(uniqueId)) {
            return completed(request, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED);
        }
        return state.async(prepare).thenCompose(prepared -> {
            if (prepared.result() != null) {
                return completed(request, prepared.result());
            }
            Session session = prepared.session();
            if (session == null) {
                throw new IllegalArgumentException("Required value was null.");
            }
            AuthOperationContext verified = request.at(AuthPhase.CREDENTIAL_VERIFIED);
            return state.extensions.evaluate(verified).thenCompose(decision -> {
                if (decision instanceof AuthPolicyDecision.Deny) {
                    return completed(verified, AuthResult.OPERATION_DENIED);
                }
                if (decision instanceof AuthPolicyDecision.Challenge challenge) {
                    startChallenge(uniqueId, session, verified, challenge, () ->
                            finish(verified, authenticator.authenticate(uniqueId, session, cause))
                    );
                    return completed(verified, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED);
                }
                return state.async(() -> authenticator.authenticate(uniqueId, session, cause))
                        .thenApply(result -> finish(verified, result));
            });
        }).toCompletableFuture();
    }

    public CompletableFuture<AuthResult> completed(AuthOperationContext context, AuthResult result) {
        finish(context, result);
        return CompletableFuture.completedFuture(result);
    }

    public AuthResult finish(AuthOperationContext context, AuthResult result) {
        state.events.callEvent(new AuthOperationCompletedEvent(context, result));
        if (context.uniqueId() != null && ATTEMPT_OPERATIONS.contains(context.operation())) {
            state.events.callEvent(new AuthenticationAttemptEvent(
                    context.uniqueId(),
                    context.username() != null ? context.username() : "",
                    context.operation(),
                    result,
                    context.ip()
            ));
        }
        return result;
    }

    /** Вызывает {@link PreAuthOperationEvent}; возвращает причину отказа или {@code null}, если операцию разрешили. */
    private Cancellation cancelledByListeners(AuthOperationContext context) {
        PreAuthOperationEvent event = new PreAuthOperationEvent(context);
        state.events.callEvent(event);
        return event.cancelled() ? new Cancellation(event.cancellationReason()) : null;
    }

    private void startChallenge(
            UUID uniqueId,
            Session expectedSession,
            AuthOperationContext context,
            AuthPolicyDecision.Challenge spec,
            Runnable onApproved
    ) {
        Object challengeKey = uniqueId != null ? uniqueId : new Object();
        AutoCloseable previous = state.activeChallenges.remove(challengeKey);
        if (previous != null) {
            closeQuietly(previous);
        }

        Duration timeout = spec.timeout();
        Instant expiresAt = Instant.ofEpochMilli(state.clock.millis()).plus(timeout);
        List<DisplayHandle> displays = showDisplays(uniqueId, spec.prompt(), timeout);
        ManagedChallenge challenge = new ManagedChallenge(
                challengeKey,
                uniqueId,
                expectedSession,
                context,
                spec.prompt(),
                expiresAt,
                displays,
                onApproved
        );
        state.activeChallenges.put(challengeKey, challenge);
        state.events.callEvent(new VerificationRequiredEvent(context, spec.prompt(), expiresAt));

        CompletableFuture.delayedExecutor(timeout.toMillis(), TimeUnit.MILLISECONDS)
                .execute(() -> challenge.expire());

        try {
            spec.onStart().accept(challenge);
        } catch (Throwable failure) {
            challenge.deny("Verification setup failed");
        }
    }

    private List<DisplayHandle> showDisplays(UUID uniqueId, String prompt, Duration lifetime) {
        if (uniqueId == null || prompt.isEmpty()) {
            return List.of();
        }
        PlayerDisplay display = state.display;
        String suffix = UUID.randomUUID().toString();
        return List.of(
                display.actionBar(
                        uniqueId,
                        "pnauth:verification:action:" + suffix,
                        new ActionBarOptions(prompt, Duration.ofSeconds(1), lifetime)
                ),
                display.bossBar(
                        uniqueId,
                        "pnauth:verification:boss:" + suffix,
                        new BossBarOptions(prompt, 1f, BossBarColor.PURPLE, BossBarOverlay.PROGRESS, false, false, false, lifetime)
                )
        );
    }

    private static void closeQuietly(AutoCloseable closeable) {
        try {
            closeable.close();
        } catch (Exception ignored) {
        }
    }

    private final class ManagedChallenge implements AuthChallenge, AutoCloseable {
        private final Object key;
        private final UUID uniqueId;
        private final Session expectedSession;
        private final AuthOperationContext context;
        private final String prompt;
        private final Instant expiresAt;
        private final List<DisplayHandle> displays;
        private final Runnable onApproved;
        private final AtomicBoolean done = new AtomicBoolean(false);

        private ManagedChallenge(
                Object key,
                UUID uniqueId,
                Session expectedSession,
                AuthOperationContext context,
                String prompt,
                Instant expiresAt,
                List<DisplayHandle> displays,
                Runnable onApproved
        ) {
            this.key = key;
            this.uniqueId = uniqueId;
            this.expectedSession = expectedSession;
            this.context = context;
            this.prompt = prompt;
            this.expiresAt = expiresAt;
            this.displays = displays;
            this.onApproved = onApproved;
        }

        @Override
        public AuthOperationContext context() {
            return context;
        }

        @Override
        public String prompt() {
            return prompt;
        }

        @Override
        public Instant expiresAt() {
            return expiresAt;
        }

        @Override
        public boolean isPending() {
            return !done.get() && state.clock.millis() < expiresAt.toEpochMilli() && !state.closed.get();
        }

        @Override
        public boolean approve() {
            if (state.clock.millis() >= expiresAt.toEpochMilli()) {
                expire();
                return false;
            }
            if (!finishResolution(true, null)) {
                return false;
            }
            if (state.closed.get()) {
                return false;
            }
            state.workers.submit(() -> {
                if (state.closed.get()) {
                    return null;
                }
                if (uniqueId != null && state.sessions.get(uniqueId) != expectedSession) {
                    return null;
                }
                onApproved.run();
                return null;
            });
            return true;
        }

        @Override
        public boolean deny(String reason) {
            return finishResolution(false, reason);
        }

        private void expire() {
            finishResolution(false, "Verification timed out");
        }

        @Override
        public void close() {
            finishResolution(false, "Cancelled");
        }

        private boolean finishResolution(boolean approved, String reason) {
            if (!done.compareAndSet(false, true)) {
                return false;
            }
            state.activeChallenges.remove(key, this);
            for (DisplayHandle handle : displays) {
                closeQuietly(handle);
            }
            if (!state.closed.get()) {
                state.events.callEvent(new VerificationResolvedEvent(context, approved, reason));
            }
            return true;
        }
    }

    private record Cancellation(String message) {
    }
}
