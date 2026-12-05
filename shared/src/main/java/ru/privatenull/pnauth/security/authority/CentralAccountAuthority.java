package ru.privatenull.pnauth.security.authority;

import ru.privatenull.pnauth.api.AdmissionDecision;

import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import ru.privatenull.pnauth.storage.AuthRecord;

public interface CentralAccountAuthority {
    /** Аккаунты без паролей и секретов; {@code by} — uuid, name или ip. */
    default CompletionStage<List<AuthRecord>> accounts(String by, String value) {
        return CompletableFuture.completedFuture(List.of());
    }

    CompletionStage<CredentialDecision> unregister(UUID uniqueId, String password);

    CompletionStage<CredentialDecision> adminUnregister(String username);

    CompletionStage<CredentialDecision> adminChangePassword(String username, String password);

    CompletionStage<CredentialDecision> forceRegister(String username, String password);

    CompletionStage<CredentialDecision> togglePremium(String username);

    CompletionStage<Boolean> isPremium(String username);

    /** Проба лицензии: {@code seconds} больше нуля — начать, ноль — снять. {@code false}, если это не удалось. */
    default CompletionStage<Boolean> premiumTrial(String username, long seconds) {
        return CompletableFuture.completedFuture(false);
    }

    CompletionStage<AdmissionDecision> checkAdmission(
            String username,
            String ip,
            int onlineAccounts,
            int maxOnline,
            int maxRegistered,
            boolean excluded
    );
}
