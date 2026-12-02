package ru.privatenull.pnauth.verification;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistent binding between a player account and a single active {@link VerificationProvider}.
 */
public record VerificationBinding(
        UUID uniqueId,
        String providerId,
        String target,
        Map<String, String> metadata,
        Instant boundAt
) {
    public VerificationBinding {
        Objects.requireNonNull(uniqueId, "uniqueId");
        Objects.requireNonNull(providerId, "providerId");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(boundAt, "boundAt");
        metadata = metadata != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(metadata))
                : Map.of();
    }

    /** Returns an optional custom metadata entry saved with this binding. */
    public Optional<String> meta(String key) {
        return Optional.ofNullable(metadata.get(key));
    }
}
