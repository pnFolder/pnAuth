package ru.privatenull.pnauth.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Public read-only view of a registered player's account state.
 *
 * @param uniqueId player UUID
 * @param username registered player username
 * @param registeredAt timestamp when the account was created, or {@code null} if unknown
 * @param lastLoginAt timestamp of the most recent successful login, or {@code null} if never logged in
 * @param premium whether Mojang online-mode auto-login is enabled for this account
 * @param totpEnabled whether TOTP two-factor authentication is enabled
 * @param lastIp last recorded IP address, or {@code null}
 * @param dialogPreference player's preferred client UI mode
 */
public record AuthUser(
        UUID uniqueId,
        String username,
        Instant registeredAt,
        Instant lastLoginAt,
        boolean premium,
        boolean totpEnabled,
        String lastIp,
        DialogPreference dialogPreference
) {
    public AuthUser(UUID uniqueId, String username, Instant registeredAt, Instant lastLoginAt) {
        this(uniqueId, username, registeredAt, lastLoginAt, false, false, null, DialogPreference.AUTO);
    }

    public AuthUser(UUID uniqueId, String username, Instant registeredAt, Instant lastLoginAt, boolean premium) {
        this(uniqueId, username, registeredAt, lastLoginAt, premium, false, null, DialogPreference.AUTO);
    }

    public AuthUser(
            UUID uniqueId,
            String username,
            Instant registeredAt,
            Instant lastLoginAt,
            boolean premium,
            boolean totpEnabled
    ) {
        this(uniqueId, username, registeredAt, lastLoginAt, premium, totpEnabled, null, DialogPreference.AUTO);
    }

    public AuthUser(
            UUID uniqueId,
            String username,
            Instant registeredAt,
            Instant lastLoginAt,
            boolean premium,
            boolean totpEnabled,
            String lastIp
    ) {
        this(uniqueId, username, registeredAt, lastLoginAt, premium, totpEnabled, lastIp, DialogPreference.AUTO);
    }
}
