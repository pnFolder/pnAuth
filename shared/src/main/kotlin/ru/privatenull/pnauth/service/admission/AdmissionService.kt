package ru.privatenull.pnauth.service.admission

import ru.privatenull.pnauth.api.AdmissionDecision
import ru.privatenull.pnauth.event.AdmissionEvaluatedEvent
import ru.privatenull.pnauth.event.PreAuthOperationEvent
import ru.privatenull.pnauth.extension.AuthOperation
import ru.privatenull.pnauth.extension.AuthOperationContext
import ru.privatenull.pnauth.extension.AuthPolicyDecision
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority
import ru.privatenull.pnauth.service.core.AuthState
import ru.privatenull.pnauth.service.core.normalizeUsername
import java.util.concurrent.CompletableFuture

/** Решает, пускать ли игрока на сервер: баны IP, лимиты аккаунтов с одного IP, правила расширений. */
internal class AdmissionService(private val state: AuthState) {
    fun checkAdmission(username: String, ip: String, onlineAccountsFromIp: Int): CompletableFuture<AdmissionDecision> {
        val context = AuthOperationContext(
            AuthOperation.ADMISSION,
            null,
            username,
            ip,
            mapOf("onlineAccountsFromIp" to onlineAccountsFromIp.toString()),
        )
        val event = PreAuthOperationEvent(context)
        state.events.callEvent(event)
        if (event.cancelled()) return completed(username, ip, denied(AdmissionDecision.Reason.POLICY_DENIED))
        return state.extensions.evaluate(context).thenCompose { policy ->
            if (policy.type != AuthPolicyDecision.Type.ALLOW) {
                return@thenCompose completed(username, ip, denied(AdmissionDecision.Reason.POLICY_DENIED))
            }
            val central = state.centralAccountAuthority
            if (central != null && state.bans.isBanned(ip)) {
                return@thenCompose completed(username, ip, denied(AdmissionDecision.Reason.BANNED))
            }
            decide(central, username, ip, onlineAccountsFromIp).thenApply { decision -> publish(username, ip, decision) }
        }.toCompletableFuture()
    }

    private fun decide(central: CentralAccountAuthority?, username: String, ip: String, onlineAccountsFromIp: Int): CompletableFuture<AdmissionDecision> {
        val features = state.features
        val excluded = features.excludedIps.contains(ip)
        if (central != null) {
            return central.checkAdmission(
                username,
                ip,
                onlineAccountsFromIp,
                features.maxOnlineAccountsPerIp,
                features.maxRegisteredAccountsPerIp,
                excluded,
            ).toCompletableFuture()
        }
        return state.async {
            if (state.bans.isBanned(ip)) return@async denied(AdmissionDecision.Reason.BANNED)
            if (!excluded && onlineAccountsFromIp >= features.maxOnlineAccountsPerIp) {
                return@async denied(AdmissionDecision.Reason.ONLINE_IP_LIMIT)
            }
            val record = state.repository.findByUsername(normalizeUsername(username)).orElse(null)
            if (record == null && !excluded && state.repository.countRegisteredIp(ip) >= features.maxRegisteredAccountsPerIp) {
                return@async denied(AdmissionDecision.Reason.REGISTERED_IP_LIMIT)
            }
            val premium = record != null && record.premium && features.premiumEnabled
            AdmissionDecision(true, premium, AdmissionDecision.Reason.ALLOWED)
        }
    }

    private fun completed(username: String, ip: String, decision: AdmissionDecision): CompletableFuture<AdmissionDecision> =
        CompletableFuture.completedFuture(publish(username, ip, decision))

    private fun publish(username: String, ip: String, decision: AdmissionDecision): AdmissionDecision {
        state.events.callEvent(AdmissionEvaluatedEvent(username, ip, decision))
        return decision
    }

    private fun denied(reason: AdmissionDecision.Reason) = AdmissionDecision(false, false, reason)
}
