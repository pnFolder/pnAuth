package ru.privatenull.pnauth.event

import ru.privatenull.pnauth.api.DialogPreference
import java.util.UUID

data class UserRegisteredEvent(private val _uniqueId: UUID, private val _username: String, val ip: String, val administrative: Boolean) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class UserUnregisteredEvent(private val _uniqueId: UUID, private val _username: String, val administrative: Boolean) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class PasswordChangedEvent(private val _uniqueId: UUID, private val _username: String, val administrative: Boolean) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class PremiumStateChangedEvent(private val _uniqueId: UUID, private val _username: String, val premium: Boolean) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}

data class DialogPreferenceChangedEvent(private val _uniqueId: UUID, private val _username: String, val preference: DialogPreference) : UserAuthEvent() {
    override fun uniqueId(): UUID = _uniqueId
    override fun username(): String = _username
}
