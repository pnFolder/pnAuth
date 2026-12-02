package ru.privatenull.pnauth.api;

/**
 * Authentication lifecycle state of an online player's session.
 */
public enum AuthStatus {
    /** Player session has not been initialized yet ({@code onJoin} has not completed). */
    NOT_LOADED,
    /** Player does not have a registered account yet. */
    UNREGISTERED,
    /** Player has an account and must authenticate with their password. */
    UNAUTHENTICATED,
    /** Password succeeded and the player must now submit a valid TOTP second-factor code. */
    TOTP_PENDING,
    /** Player is fully authenticated and allowed onto backend servers. */
    AUTHENTICATED
}
