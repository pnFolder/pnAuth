package ru.privatenull.pnauth.api;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Public service exposed by both proxy adapters. */
public interface AuthApi extends
        AuthSessionApi,
        AuthTotpApi,
        AuthAdminApi,
        AuthAdmissionApi,
        AuthDialogApi,
        AuthEventApi,
        AuthExtensionApi,
        AuthVerificationApi,
        AuthClusterApi,
        AuthMessagingApi,
        AuthMessagesApi,
        AuthDisplayApi,
        ExtensionKernel,
        AutoCloseable {
    Optional<AuthUser> user(UUID uniqueId);

    CompletableFuture<AuthResult> togglePremium(UUID uniqueId);

    /** Может ли игрок сам включить вход по лицензии: нужна платформа, умеющая проверять лицензию. */
    default boolean premiumSelfService() {
        return false;
    }

    /** Если за это время не будет лицензионного входа, режим выключится. */
    default java.util.concurrent.CompletableFuture<Boolean> startPremiumTrial(UUID uniqueId, java.time.Duration within) {
        return java.util.concurrent.CompletableFuture.completedFuture(false);
    }

    CompletableFuture<AuthResult> unregister(UUID uniqueId, String password);

    @Override
    void close();
}
