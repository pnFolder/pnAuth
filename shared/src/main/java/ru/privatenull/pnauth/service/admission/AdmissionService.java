package ru.privatenull.pnauth.service.admission;

import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.event.AdmissionEvaluatedEvent;
import ru.privatenull.pnauth.event.PreAuthOperationEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Решает, пускать ли игрока на сервер: баны IP, лимиты аккаунтов с одного IP, правила расширений. */
public class AdmissionService {
    private final AuthState state;

    public AdmissionService(AuthState state) {
        this.state = state;
    }

    public CompletableFuture<AdmissionDecision> checkAdmission(String username, String ip, int onlineAccountsFromIp) {
        AuthOperationContext context = new AuthOperationContext(
                AuthOperation.ADMISSION,
                null,
                username,
                ip,
                Map.of("onlineAccountsFromIp", Integer.toString(onlineAccountsFromIp))
        );
        PreAuthOperationEvent event = new PreAuthOperationEvent(context);
        state.events.callEvent(event);
        if (event.cancelled()) {
            return completed(username, ip, denied(AdmissionDecision.Reason.POLICY_DENIED));
        }
        return state.extensions.evaluate(context).thenCompose(policy -> {
            if (policy.type() != AuthPolicyDecision.Type.ALLOW) {
                return completed(username, ip, denied(AdmissionDecision.Reason.POLICY_DENIED));
            }
            CentralAccountAuthority central = state.centralAccountAuthority;
            if (central != null && state.bans.isBanned(ip)) {
                return completed(username, ip, denied(AdmissionDecision.Reason.BANNED));
            }
            return decide(central, username, ip, onlineAccountsFromIp).thenApply(decision -> publish(username, ip, decision));
        }).toCompletableFuture();
    }

    private CompletableFuture<AdmissionDecision> decide(
            CentralAccountAuthority central,
            String username,
            String ip,
            int onlineAccountsFromIp
    ) {
        FeatureSettings features = state.features;
        boolean excluded = features.excludedIps().contains(ip);
        if (central != null) {
            return central.checkAdmission(
                    username,
                    ip,
                    onlineAccountsFromIp,
                    features.maxOnlineAccountsPerIp(),
                    features.maxRegisteredAccountsPerIp(),
                    excluded
            ).toCompletableFuture();
        }
        return state.async(() -> {
            if (state.bans.isBanned(ip)) {
                return denied(AdmissionDecision.Reason.BANNED);
            }
            if (!excluded && onlineAccountsFromIp >= features.maxOnlineAccountsPerIp()) {
                return denied(AdmissionDecision.Reason.ONLINE_IP_LIMIT);
            }
            AuthRecord record = state.repository.findByUsername(Credentials.normalizeUsername(username)).orElse(null);
            if (record == null && !excluded && state.repository.countRegisteredIp(ip) >= features.maxRegisteredAccountsPerIp()) {
                return denied(AdmissionDecision.Reason.REGISTERED_IP_LIMIT);
            }
            boolean premium = record != null && record.premium() && features.premiumEnabled();
            return new AdmissionDecision(true, premium, AdmissionDecision.Reason.ALLOWED);
        });
    }

    private CompletableFuture<AdmissionDecision> completed(String username, String ip, AdmissionDecision decision) {
        return CompletableFuture.completedFuture(publish(username, ip, decision));
    }

    private AdmissionDecision publish(String username, String ip, AdmissionDecision decision) {
        state.events.callEvent(new AdmissionEvaluatedEvent(username, ip, decision));
        return decision;
    }

    private AdmissionDecision denied(AdmissionDecision.Reason reason) {
        return new AdmissionDecision(false, false, reason);
    }
}
