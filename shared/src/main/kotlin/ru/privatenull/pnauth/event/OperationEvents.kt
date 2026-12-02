package ru.privatenull.pnauth.event

import ru.privatenull.pnauth.api.AdmissionDecision
import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.extension.AuthOperation
import ru.privatenull.pnauth.extension.AuthOperationContext
import java.util.UUID

data class AdmissionEvaluatedEvent(val username: String, val ip: String, val decision: AdmissionDecision) : AuthEvent()

data class AuthOperationCompletedEvent(val context: AuthOperationContext, val result: AuthResult) : AuthEvent()

data class AuthenticationAttemptEvent(private val _uniqueId: UUID, private val _username: String, val operation: AuthOperation, val result: AuthResult) :
    UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class BroadcastRequestedEvent(val message: String) : AuthEvent()
