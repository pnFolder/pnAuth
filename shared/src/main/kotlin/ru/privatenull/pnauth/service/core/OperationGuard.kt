package ru.privatenull.pnauth.service.core

import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.event.AuthOperationCompletedEvent
import ru.privatenull.pnauth.event.AuthenticationAttemptEvent
import ru.privatenull.pnauth.event.PreAuthOperationEvent
import ru.privatenull.pnauth.event.UserAuthenticatedEvent
import ru.privatenull.pnauth.extension.AuthOperation
import ru.privatenull.pnauth.extension.AuthOperationContext
import ru.privatenull.pnauth.extension.AuthOperationRejectedException
import ru.privatenull.pnauth.extension.AuthPhase
import ru.privatenull.pnauth.extension.AuthPolicyDecision
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.function.Supplier

/**
 * Пропускает операции через событие [PreAuthOperationEvent] и правила расширений,
 * выполняет их в рабочем потоке и сообщает итог событием [AuthOperationCompletedEvent].
 */
internal class OperationGuard(private val state: AuthState, private val authenticator: Authenticator) {
    /** Контекст операции над подключённым игроком. */
    fun context(operation: AuthOperation, uniqueId: UUID): AuthOperationContext {
        val session = state.sessions[uniqueId]
        return AuthOperationContext.user(operation, uniqueId, session?.record?.realName ?: "", session?.ip)
    }

    /** Контекст операции администратора над аккаунтом по имени. */
    fun adminContext(operation: AuthOperation, username: String): AuthOperationContext = AuthOperationContext(operation, null, username, null, emptyMap())

    fun guarded(operation: AuthOperation, uniqueId: UUID, body: Supplier<AuthResult>): CompletableFuture<AuthResult> =
        guarded(context(operation, uniqueId), body)

    /**
     * Выполняет операцию, если её не запретили событие и расширения.
     * Если за время проверки игрок переподключился, возвращает [AuthResult.NOT_JOINED].
     */
    fun guarded(context: AuthOperationContext, body: Supplier<AuthResult>): CompletableFuture<AuthResult> {
        val expected = context.uniqueId?.let { state.sessions[it] }
        if (cancelledByListeners(context) != null) return completed(context, AuthResult.OPERATION_DENIED)
        return state.extensions.evaluate(context).thenCompose { decision ->
            when (decision.type) {
                AuthPolicyDecision.Type.DENY -> completed(context, AuthResult.OPERATION_DENIED)

                AuthPolicyDecision.Type.REQUIRE_VERIFICATION -> completed(context, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED)

                else -> state.async {
                    if (context.uniqueId != null && state.sessions[context.uniqueId] !== expected) {
                        AuthResult.NOT_JOINED
                    } else {
                        body.get()
                    }
                }.thenApply { result -> finish(context, result) }
            }
        }.toCompletableFuture()
    }

    /** Как [guarded], но для операций со значением: отказ приходит исключением [AuthOperationRejectedException]. */
    fun <T> guardedValue(context: AuthOperationContext, body: Supplier<T>): CompletableFuture<T> {
        val expected = context.uniqueId?.let { state.sessions[it] }
        cancelledByListeners(context)?.let { reason ->
            return CompletableFuture.failedFuture(AuthOperationRejectedException(AuthResult.OPERATION_DENIED, reason.message))
        }
        return state.extensions.evaluate(context).thenCompose { decision ->
            when (decision.type) {
                AuthPolicyDecision.Type.DENY -> CompletableFuture.failedFuture<T>(
                    AuthOperationRejectedException(AuthResult.OPERATION_DENIED, decision.message),
                )

                AuthPolicyDecision.Type.REQUIRE_VERIFICATION -> CompletableFuture.failedFuture<T>(
                    AuthOperationRejectedException(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, decision.message),
                )

                else -> state.async {
                    if (context.uniqueId != null && state.sessions[context.uniqueId] !== expected) {
                        throw AuthOperationRejectedException(AuthResult.NOT_JOINED, "Authentication session has changed")
                    }
                    body.get()
                }
            }
        }.toCompletableFuture()
    }

    /**
     * Вход в две фазы: [prepare] проверяет пароль или код, затем расширения решают,
     * пускать ли игрока сразу, отказать или потребовать дополнительную проверку.
     */
    fun authenticateInTwoPhases(
        request: AuthOperationContext,
        cause: UserAuthenticatedEvent.Cause,
        prepare: Supplier<Prepared>,
    ): CompletableFuture<AuthResult> {
        val uniqueId = requireNotNull(request.uniqueId) { "Authentication needs a player" }
        if (cancelledByListeners(request) != null) return completed(request, AuthResult.OPERATION_DENIED)
        return state.async(prepare).thenCompose { prepared ->
            prepared.result?.let { return@thenCompose completed(request, it) }
            val session = requireNotNull(prepared.session)
            val verified = request.at(AuthPhase.CREDENTIAL_VERIFIED)
            state.extensions.evaluate(verified).thenCompose { decision ->
                when (decision.type) {
                    AuthPolicyDecision.Type.DENY -> completed(verified, AuthResult.OPERATION_DENIED)

                    AuthPolicyDecision.Type.REQUIRE_VERIFICATION -> {
                        attachContinuation(uniqueId) { completeVerified(uniqueId, session, verified, cause) }
                        completed(verified, AuthResult.ADDITIONAL_VERIFICATION_REQUIRED)
                    }

                    else -> state.async { authenticator.authenticate(uniqueId, session, cause) }
                        .thenApply { result -> finish(verified, result) }
                }
            }
        }.toCompletableFuture()
    }

    fun completed(context: AuthOperationContext, result: AuthResult): CompletableFuture<AuthResult> {
        finish(context, result)
        return CompletableFuture.completedFuture(result)
    }

    fun finish(context: AuthOperationContext, result: AuthResult): AuthResult {
        state.events.callEvent(AuthOperationCompletedEvent(context, result))
        if (context.uniqueId != null && context.operation in ATTEMPT_OPERATIONS) {
            state.events.callEvent(
                AuthenticationAttemptEvent(context.uniqueId, context.username ?: "", context.operation, result),
            )
        }
        return result
    }

    /** Вызывает [PreAuthOperationEvent]; возвращает причину отказа или `null`, если операцию разрешили. */
    private fun cancelledByListeners(context: AuthOperationContext): Cancellation? {
        val event = PreAuthOperationEvent(context)
        state.events.callEvent(event)
        return if (event.cancelled()) Cancellation(event.cancellationReason()) else null
    }

    private fun attachContinuation(uniqueId: UUID, continuation: Runnable) {
        state.extensions.pending(uniqueId).ifPresent { ticket -> state.verificationContinuations[ticket.id] = continuation }
    }

    /** Заканчивает вход после того, как расширение подтвердило дополнительную проверку. */
    private fun completeVerified(uniqueId: UUID, expected: Session, context: AuthOperationContext, cause: UserAuthenticatedEvent.Cause) {
        if (state.extensions.evaluate(context).toCompletableFuture().join().type != AuthPolicyDecision.Type.ALLOW) return
        val current = state.sessions[uniqueId]
        if (current !== expected || state.closed.get()) return
        finish(context, authenticator.authenticate(uniqueId, current, cause))
    }

    private class Cancellation(val message: String?)

    private companion object {
        val ATTEMPT_OPERATIONS = setOf(AuthOperation.LOGIN, AuthOperation.TOTP_VERIFY)
    }
}
