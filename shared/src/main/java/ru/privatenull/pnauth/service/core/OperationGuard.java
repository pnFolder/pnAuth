package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.event.AuthOperationCompletedEvent;
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent;
import ru.privatenull.pnauth.event.PreAuthOperationEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Пропускает операции через событие {@link PreAuthOperationEvent} и правила расширений,
 * выполняет их в рабочем потоке и сообщает итог событием {@link AuthOperationCompletedEvent}.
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
     * Если за время проверки игрок переподключился, возвращает {@link AuthResult#NOT_JOINED}.
     */
    public CompletableFuture<AuthResult> guarded(AuthOperationContext context, Supplier<AuthResult> body) {
        Session expected = context.uniqueId() != null ? state.sessions.get(context.uniqueId()) : null;
        if (cancelledByListeners(context) != null) {
            return completed(context, AuthResult.OPERATION_DENIED);
        }
        return state.extensions.evaluate(context).thenCompose(decision -> switch (decision.type()) {
            case DENY -> completed(context, AuthResult.OPERATION_DENIED);
            case REQUIRE_VERIFICATION -> completed(context, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED);
            case ALLOW -> state.async(() -> {
                if (context.uniqueId() != null && state.sessions.get(context.uniqueId()) != expected) {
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
        return state.extensions.evaluate(context).thenCompose(decision -> switch (decision.type()) {
            case DENY -> CompletableFuture.<T>failedFuture(
                    new AuthOperationRejectedException(AuthResult.OPERATION_DENIED, decision.message())
            );
            case REQUIRE_VERIFICATION -> CompletableFuture.<T>failedFuture(
                    new AuthOperationRejectedException(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, decision.message())
            );
            case ALLOW -> state.async(() -> {
                if (context.uniqueId() != null && state.sessions.get(context.uniqueId()) != expected) {
                    throw new AuthOperationRejectedException(AuthResult.NOT_JOINED, "Authentication session has changed");
                }
                return body.get();
            });
        }).toCompletableFuture();
    }

    /**
     * Вход в две фазы: {@code prepare} проверяет пароль или код, затем расширения решают,
     * пускать ли игрока сразу, отказать или потребовать дополнительную проверку.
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
        return state.async(prepare).thenCompose(prepared -> {
            if (prepared.result() != null) {
                return completed(request, prepared.result());
            }
            Session session = prepared.session();
            if (session == null) {
                throw new IllegalArgumentException("Required value was null.");
            }
            AuthOperationContext verified = request.at(AuthPhase.CREDENTIAL_VERIFIED);
            return state.extensions.evaluate(verified).thenCompose(decision -> switch (decision.type()) {
                case DENY -> completed(verified, AuthResult.OPERATION_DENIED);
                case REQUIRE_VERIFICATION -> {
                    attachContinuation(uniqueId, () -> completeVerified(uniqueId, session, verified, cause));
                    yield completed(verified, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED);
                }
                case ALLOW -> state.async(() -> authenticator.authenticate(uniqueId, session, cause))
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
                    result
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

    private void attachContinuation(UUID uniqueId, Runnable continuation) {
        state.extensions.pending(uniqueId).ifPresent(ticket -> state.verificationContinuations.put(ticket.id(), continuation));
    }

    /** Заканчивает вход после того, как расширение подтвердило дополнительную проверку. */
    private void completeVerified(UUID uniqueId, Session expected, AuthOperationContext context, UserAuthenticatedEvent.Cause cause) {
        if (state.extensions.evaluate(context).toCompletableFuture().join().type() != AuthPolicyDecision.Type.ALLOW) {
            return;
        }
        Session current = state.sessions.get(uniqueId);
        if (current != expected || state.closed.get()) {
            return;
        }
        finish(context, authenticator.authenticate(uniqueId, current, cause));
    }

    private record Cancellation(String message) {
    }
}
