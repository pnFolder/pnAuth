package ru.privatenull.pnauth.security.authority;

import java.util.UUID;
import java.util.concurrent.CompletionStage;

public interface CredentialAuthority {
    CompletionStage<CredentialDecision> lookup(UUID uniqueId, String username);

    CompletionStage<CredentialDecision> register(UUID uniqueId, String username, String password, String ip);

    CompletionStage<CredentialDecision> verify(UUID uniqueId, String username, String password, String ip);

    CompletionStage<CredentialDecision> changePassword(UUID uniqueId, String currentPassword, String newPassword);

    /** Запоминает успешный вход: только после пароля, 2FA и подтверждения, иначе перезаход их обойдёт. */
    default CompletionStage<Void> recordLogin(UUID uniqueId, String ip) {
        return java.util.concurrent.CompletableFuture.completedFuture(null);
    }

    /** Переносит аккаунт с этим ником на UUID игрока; {@code false} — не получилось. */
    default CompletionStage<Boolean> reassign(UUID uniqueId, String username) {
        return java.util.concurrent.CompletableFuture.completedFuture(false);
    }

    /** Забывает прошлый вход: после выхода и заморозки пароль спросят снова. */
    default CompletionStage<Void> forgetSession(UUID uniqueId) {
        return java.util.concurrent.CompletableFuture.completedFuture(null);
    }
}
