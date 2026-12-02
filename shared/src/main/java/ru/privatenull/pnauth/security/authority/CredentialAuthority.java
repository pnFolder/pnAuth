package ru.privatenull.pnauth.security.authority;

import java.util.UUID;
import java.util.concurrent.CompletionStage;

public interface CredentialAuthority {
    CompletionStage<CredentialDecision> lookup(UUID uniqueId, String username);

    CompletionStage<CredentialDecision> register(UUID uniqueId, String username, String password, String ip);

    CompletionStage<CredentialDecision> verify(UUID uniqueId, String username, String password, String ip);

    CompletionStage<CredentialDecision> changePassword(UUID uniqueId, String currentPassword, String newPassword);
}
