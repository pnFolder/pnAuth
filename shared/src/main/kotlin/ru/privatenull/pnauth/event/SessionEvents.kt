package ru.privatenull.pnauth.event

import ru.privatenull.pnauth.api.AuthStatus
import java.util.UUID

data class UserJoinedEvent(private val _uniqueId: UUID, private val _username: String, val ip: String, val status: AuthStatus) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class UserQuitEvent(private val _uniqueId: UUID, private val _username: String) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class UserAuthenticatedEvent(private val _uniqueId: UUID, private val _username: String, val cause: Cause) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username

    enum class Cause { REGISTER, PASSWORD, TOTP, PREMIUM, SESSION, ADMIN }
}

data class UserLoggedOutEvent(private val _uniqueId: UUID, private val _username: String) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}
