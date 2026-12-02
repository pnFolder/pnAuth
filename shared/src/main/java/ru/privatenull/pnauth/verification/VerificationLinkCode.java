package ru.privatenull.pnauth.verification;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Short-lived one-time code issued for linking an external account (such as Telegram or Discord).
 */
public record VerificationLinkCode(
        String code,
        UUID uniqueId,
        String providerId,
        Instant expiresAt
) {
    public VerificationLinkCode {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(uniqueId, "uniqueId");
        Objects.requireNonNull(providerId, "providerId");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
