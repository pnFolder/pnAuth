package ru.privatenull.pnauth.api;

import java.util.concurrent.CompletableFuture;

/** Administrative account operations. */
public interface AuthAdminApi {
    CompletableFuture<AuthResult> unregister(String username);

    CompletableFuture<AuthResult> adminChangePassword(String username, String newPassword);

    CompletableFuture<AuthResult> forceRegister(String username, String password);

    CompletableFuture<AuthResult> forceLogin(String username);

    CompletableFuture<AuthResult> togglePremium(String username);

    /** Temporary blocks of a nickname or IP: rejoin delay, login lockout, IP ban. */
    CompletableFuture<AccessBlocks> blocks(String nameOrIp);

    /** Lifts all temporary blocks of a nickname or IP; returns what was lifted. */
    CompletableFuture<AccessBlocks> unlock(String nameOrIp);
}
