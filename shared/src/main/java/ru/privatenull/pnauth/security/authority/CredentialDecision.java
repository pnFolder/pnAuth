package ru.privatenull.pnauth.security.authority;

import java.util.UUID;

public record CredentialDecision(
        Status status,
        UUID uniqueId,
        String username,
        boolean premium,
        boolean totpEnabled
) {
    public enum Status {
        SUCCESS,
        REGISTERED,
        NOT_REGISTERED,
        ALREADY_REGISTERED,
        INVALID_CREDENTIALS,
        INVALID_NEW_PASSWORD,
        LOCKED_OUT,
        TOTP_REQUIRED,
        INVALID_REQUEST,
        UNAVAILABLE,
        TOTP_INVALID,
        TOTP_NOT_ENABLED,
        TOTP_ALREADY_ENABLED,
        TOTP_SETUP_REQUIRED,
        PLAYER_NOT_FOUND,
    }
}
