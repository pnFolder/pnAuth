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
import java.util.List;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.storage.AuthRecord;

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
                var refusal = switch (value.status) {
                    case "INVALID_CREDENTIALS" -> AuthResult.INVALID_PASSWORD;
                    case "LOCKED_OUT" -> AuthResult.LOCKED_OUT;
                    case "TOTP_ALREADY_ENABLED" -> AuthResult.TOTP_ALREADY_ENABLED;
                    default -> AuthResult.OPERATION_DENIED;
                };
                throw new AuthOperationRejectedException(refusal,
                    "Hub refused TOTP setup: " + value.status);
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
    public CompletionStage<Boolean> premiumTrial(String username, long seconds) {
        // Старый Hub не знает этого адреса: тогда self-service не включается.
        return client.premiumTrial(username, seconds).thenApply(value -> value.premium).exceptionally(ignored -> false);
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
            return new AdmissionDecision(value.allowed, value.premium, reason, value.accounts, value.waitSeconds);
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
                value.totpEnabled,
                value.lastIp,
                value.sessionAge != null ? value.sessionAge : -1
        );
    }

    @Override
    public CompletionStage<List<AuthRecord>> accounts(String by, String value) {
        return client.accounts(by, value).thenApply(found -> found.accounts == null ? List.of()
            : found.accounts.stream().map(account -> new AuthRecord(
                UUID.fromString(account.uniqueId), account.username, account.realName,
                Credentials.REMOTE_PASSWORD, account.registeredAt,
                account.lastLoginAt, account.premium, account.registeredIp, account.lastIp,
                account.totpEnabled ? Credentials.REMOTE_MARKER : null,
                DialogPreference.valueOf(account.dialogPreference))).toList());
    }

    @Override
    public CompletionStage<Void> recordLogin(UUID uniqueId, String ip) {
        return client.recordLogin(uniqueId, ip);
    }

    @Override
    public CompletionStage<Boolean> reassign(UUID uniqueId, String username) {
        return client.reassign(uniqueId, username)
                .thenApply(result -> "SUCCESS".equals(result.status))
                .exceptionally(ignored -> false);
    }

    @Override
    public CompletionStage<Void> forgetSession(UUID uniqueId) {
        return client.forgetSession(uniqueId);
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
