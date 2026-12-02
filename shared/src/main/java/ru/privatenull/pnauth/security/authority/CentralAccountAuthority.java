package ru.privatenull.pnauth.security.authority;

import ru.privatenull.pnauth.api.AdmissionDecision;

import java.util.UUID;
import java.util.concurrent.CompletionStage;

public interface CentralAccountAuthority {
    CompletionStage<CredentialDecision> unregister(UUID uniqueId, String password);

    CompletionStage<CredentialDecision> adminUnregister(String username);

    CompletionStage<CredentialDecision> adminChangePassword(String username, String password);

    CompletionStage<CredentialDecision> forceRegister(String username, String password);

    CompletionStage<CredentialDecision> togglePremium(String username);

    CompletionStage<Boolean> isPremium(String username);

    CompletionStage<AdmissionDecision> checkAdmission(
            String username,
            String ip,
            int onlineAccounts,
            int maxOnline,
            int maxRegistered,
            boolean excluded
    );
}
