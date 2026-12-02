package ru.privatenull.pnauth.hub.client;

import ru.privatenull.pnauth.hub.client.wire.HubCredentialResult;

import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.security.authority.AddonDataAuthority;
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.security.authority.CredentialAuthority;
import ru.privatenull.pnauth.security.authority.CredentialDecision;
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

public class HubCredentialAuthority implements
        CredentialAuthority,
        SecondFactorAuthority,
        CentralAccountAuthority,
        AddonDataAuthority {
    private final HubApiClient client;

    public HubCredentialAuthority(HubApiClient client) {
        this.client = client;
    }

    @Override
    public CompletionStage<CredentialDecision> lookup(UUID uniqueId, String username) {
        return client.lookup(uniqueId, username).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> register(UUID uniqueId, String username, String password, String ip) {
        return client.register(uniqueId, username, password, ip)
                .thenApply(this::decision)
                .exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> verify(UUID uniqueId, String username, String password, String ip) {
        return client.verify(uniqueId, username, password, ip)
                .thenApply(this::decision)
                .exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> changePassword(UUID uniqueId, String currentPassword, String newPassword) {
        return client.changePassword(uniqueId, currentPassword, newPassword)
                .thenApply(this::decision)
                .exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<TotpSetup> beginSetup(UUID uniqueId, String password, String issuer) {
        return client.beginTotp(uniqueId, password, issuer).thenApply(value -> {
            TotpSetup setup = value.setup();
            if (setup == null) {
                throw new IllegalStateException("Hub refused TOTP setup: " + value.status);
            }
            return setup;
        });
    }

    @Override
    public CompletionStage<CredentialDecision> confirmSetup(UUID uniqueId, String code) {
        return client.confirmTotp(uniqueId, code).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> verify(UUID uniqueId, String code) {
        return client.verifyTotp(uniqueId, code).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> disable(UUID uniqueId, String password, String code) {
        return client.disableTotp(uniqueId, password, code)
                .thenApply(this::decision)
                .exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> unregister(UUID uniqueId, String password) {
        return client.unregister(uniqueId, password).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> adminUnregister(String username) {
        return client.adminUnregister(username).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> adminChangePassword(String username, String password) {
        return client.adminChangePassword(username, password)
                .thenApply(this::decision)
                .exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> forceRegister(String username, String password) {
        return client.forceRegister(username, password).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<CredentialDecision> togglePremium(String username) {
        return client.togglePremium(username).thenApply(this::decision).exceptionally(ignored -> unavailable());
    }

    @Override
    public CompletionStage<Boolean> isPremium(String username) {
        return client.premium(username).thenApply(value -> value.premium).exceptionally(ignored -> false);
    }

    @Override
    public CompletionStage<AdmissionDecision> checkAdmission(
            String username,
            String ip,
            int onlineAccounts,
            int maxOnline,
            int maxRegistered,
            boolean excluded
    ) {
        return client.admission(
                username,
                ip,
                onlineAccounts,
                maxOnline,
                maxRegistered,
                excluded
        ).thenApply(value -> {
            AdmissionDecision.Reason reason;
            try {
                reason = value.reason != null
                        ? AdmissionDecision.Reason.valueOf(value.reason)
                        : AdmissionDecision.Reason.POLICY_DENIED;
            } catch (IllegalArgumentException ignored) {
                reason = AdmissionDecision.Reason.POLICY_DENIED;
            }
            return new AdmissionDecision(value.allowed, value.premium, reason);
        }).exceptionally(ignored -> new AdmissionDecision(false, false, AdmissionDecision.Reason.DATABASE_ERROR));
    }

    @Override
    public CompletionStage<Optional<String>> get(String namespace, String owner, String key) {
        return client.addonGet(namespace, owner, key);
    }

    @Override
    public CompletionStage<Map<String, String>> entries(String namespace, String owner) {
        return client.addonEntries(namespace, owner);
    }

    @Override
    public CompletionStage<Void> put(String namespace, String owner, String key, String value, Duration ttl) {
        return client.addonPut(namespace, owner, key, value, ttl);
    }

    @Override
    public CompletionStage<Boolean> delete(String namespace, String owner, String key) {
        return client.addonDelete(namespace, owner, key);
    }

    private CredentialDecision decision(HubCredentialResult value) {
        CredentialDecision.Status status;
        try {
            status = value.status != null
                    ? CredentialDecision.Status.valueOf(value.status)
                    : CredentialDecision.Status.UNAVAILABLE;
        } catch (IllegalArgumentException ignored) {
            status = CredentialDecision.Status.UNAVAILABLE;
        }
        UUID uniqueId = null;
        if (value.uniqueId != null) {
            try {
                uniqueId = UUID.fromString(value.uniqueId);
            } catch (IllegalArgumentException ignored) {
                uniqueId = null;
            }
        }
        return new CredentialDecision(
                status,
                uniqueId,
                value.username != null ? value.username : "",
                value.premium,
                value.totpEnabled
        );
    }

    private CredentialDecision unavailable() {
        return new CredentialDecision(
                CredentialDecision.Status.UNAVAILABLE,
                null,
                "",
                false,
                false
        );
    }
}
