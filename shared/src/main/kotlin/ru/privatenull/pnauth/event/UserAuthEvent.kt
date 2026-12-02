package ru.privatenull.pnauth.event

import java.util.UUID

abstract class UserAuthEvent : AuthEvent() {
    abstract fun uniqueId(): UUID
    abstract fun username(): String
}
