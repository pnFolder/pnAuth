package ru.privatenull.pnauth.hub.client

import com.fasterxml.jackson.databind.ObjectMapper
import ru.privatenull.pnauth.api.TotpSetup
import ru.privatenull.pnauth.cluster.ClusterEvent
import ru.privatenull.pnauth.config.settings.ClusterSettings
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CompletableFuture
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class HubCredentialResult {
    var status: String = ""
    var uniqueId: String? = null
    var username: String? = null
    var premium: Boolean = false
    var totpEnabled: Boolean = false
}

class HubTotpResult {
    var status: String = ""
    var secret: String? = null
    var provisioningUri: String? = null
    var recoveryCodes: List<String> = emptyList()

    fun setup(): TotpSetup? {
        val value = secret ?: return null
        return TotpSetup(value, provisioningUri ?: return null, recoveryCodes)
    }
}

class HubEventAck {
    var sequence: Long = 0
}

class HubPremiumResult {
    var premium: Boolean = false
}

class HubAdmissionResult {
    var allowed: Boolean = false
    var premium: Boolean = false
    var reason: String = "POLICY_DENIED"
}
