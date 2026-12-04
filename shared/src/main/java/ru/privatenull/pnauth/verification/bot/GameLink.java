package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.verification.VerificationBinding;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Что команде {@code /link} нужно от мессенджера: бот на этом прокси или бот в Hub. */
public interface GameLink {
    String id();

    String displayName();

    boolean ready();

    String openHint();

    String openUrl(String code);

    CompletableFuture<String> issueCode(UUID playerId);

    int codeMinutesLeft(UUID playerId);

    boolean hasPending(UUID playerId);

    String pendingAccount(UUID playerId);

    CompletableFuture<Boolean> accept(UUID playerId);

    boolean deny(UUID playerId);

    CompletableFuture<Boolean> unlink(UUID playerId);

    CompletableFuture<Optional<VerificationBinding>> binding(UUID playerId);
}
