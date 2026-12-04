package ru.privatenull.pnauth.verification;

import ru.privatenull.pnauth.extension.AuthOperation;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.List;

/**
 * Strongly-typed, Paper-style verification service managing exclusive player bindings, providers,
 * one-time link codes, and active verification requests across standalone and Hub-backed clusters.
 */
public interface VerificationService {
    /** Registers a verification provider under its {@link VerificationProvider#id()}. */
    void registerProvider(VerificationProvider provider);

    /** Unregisters a previously registered verification provider. */
    boolean unregisterProvider(String providerId);

    /** Looks up a registered verification provider by identifier. */
    Optional<VerificationProvider> provider(String providerId);

    /** Returns an unmodifiable snapshot of currently registered providers. */
    Collection<VerificationProvider> providers();

    /** Configures which {@link AuthOperation} types trigger automatic verification when a player has a binding. */
    void setVerifiedOperations(Set<AuthOperation> operations);

    /** Returns the currently configured operations requiring verification. */
    Set<AuthOperation> verifiedOperations();

    /** Все привязки игрока, по одной на способ подтверждения (Telegram, VK, Discord...). */
    CompletableFuture<List<VerificationBinding>> bindings(UUID uniqueId);

    /** Снимает привязку игрока к одному способу; {@code true}, если она была. */
    CompletableFuture<Boolean> unbind(UUID uniqueId, String providerId);

    /** Reads the first verification binding for the given player, if any. */
    CompletableFuture<Optional<VerificationBinding>> binding(UUID uniqueId);

    /** Binds (or replaces) the player's exclusive active verification provider and metadata. */
    CompletableFuture<VerificationBinding> bind(
            UUID uniqueId,
            String providerId,
            String target,
            Map<String, String> metadata
    );

    /** Binds (or replaces) the player's exclusive active verification provider without extra metadata. */
    default CompletableFuture<VerificationBinding> bind(UUID uniqueId, String providerId, String target) {
        return bind(uniqueId, providerId, target, Map.of());
    }

    /** Removes the player's verification binding, returning {@code true} if one existed. */
    CompletableFuture<Boolean> unbind(UUID uniqueId);

    /** Issues a short-lived one-time code for linking a player to {@code providerId}. */
    CompletableFuture<VerificationLinkCode> issueLinkCode(UUID uniqueId, String providerId, Duration ttl);

    /** Consumes and invalidates a one-time link code if it exists and has not expired. */
    CompletableFuture<Optional<VerificationLinkCode>> consumeLinkCode(String code);

    /** Finds an active pending verification request by its unique request ID. */
    Optional<VerificationRequest> findRequest(UUID requestId);

    /** Finds the active pending verification request for the given player, if any. */
    Optional<VerificationRequest> findPlayerRequest(UUID uniqueId);

    /** Submits a player-entered verification code to their active request (or forwards it to Hub). */
    boolean submitCode(UUID uniqueId, String code);
}
