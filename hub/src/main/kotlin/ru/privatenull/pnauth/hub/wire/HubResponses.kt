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

data class CredentialResult(
    val status: String,
    val uniqueId: String? = null,
    val username: String? = null,
    val premium: Boolean = false,
    val totpEnabled: Boolean = false,
)

data class TotpResult(val status: String, val secret: String? = null, val provisioningUri: String? = null, val recoveryCodes: List<String> = emptyList())

data class PremiumResult(val premium: Boolean)

data class AdmissionResult(val allowed: Boolean, val premium: Boolean, val reason: String)
