package ru.privatenull.pnauth.event

import ru.privatenull.pnauth.extension.VerificationTicket
import java.util.UUID

/** Deliberately excludes the TOTP secret and recovery codes. */
data class TotpSetupStartedEvent(private val _uniqueId: UUID, private val _username: String) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class TotpStateChangedEvent(private val _uniqueId: UUID, private val _username: String, val enabled: Boolean) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class VerificationRequiredEvent(val ticket: VerificationTicket) : AuthEvent()

data class VerificationResolvedEvent(val ticket: VerificationTicket) : AuthEvent()
