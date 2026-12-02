package ru.privatenull.pnauth.hub.wire

import ru.privatenull.pnauth.api.TotpSetup
import ru.privatenull.pnauth.config.settings.AuthSettings
import ru.privatenull.pnauth.security.password.PasswordHasher
import ru.privatenull.pnauth.security.totp.TotpService
import ru.privatenull.pnauth.storage.AuthRecord
import ru.privatenull.pnauth.storage.AuthRepository
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

open class PlayerRequest {
    var uniqueId: String = ""
    var username: String = ""
}

class CredentialRequest : PlayerRequest() {
    var password: String = ""
    var ip: String = ""
}

class ChangePasswordRequest {
    var uniqueId: String = ""
    var currentPassword: String = ""
    var newPassword: String = ""
}

class BeginTotpRequest {
    var uniqueId: String = ""
    var password: String = ""
    var issuer: String = ""
}

open class TotpCodeRequest {
    var uniqueId: String = ""
    var code: String = ""
}

class DisableTotpRequest : TotpCodeRequest() {
    var password: String = ""
}

class UnregisterRequest {
    var uniqueId: String = ""
    var password: String = ""
}

open class UsernameRequest {
    var username: String = ""
}

class AdminPasswordRequest : UsernameRequest() {
    var password: String = ""
}

class AdmissionRequest : UsernameRequest() {
    var ip: String = ""
    var onlineAccounts: Int = 0
    var maxOnline: Int = 10
    var maxRegistered: Int = 10
    var excluded: Boolean = false
}
