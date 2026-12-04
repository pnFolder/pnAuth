package ru.privatenull.pnauth.api;

/**
 * Result codes returned by authentication, account management, TOTP, and preference operations.
 */
public enum AuthResult {
    /** Operation completed successfully. */
    SUCCESS,
    /** Account is already registered for this UUID/username. */
    ALREADY_REGISTERED,
    /** Requested username is already taken by another account. */
    USERNAME_TAKEN,
    /** Username does not match the configured validation pattern. */
    INVALID_USERNAME,
    /** Target account is not registered. */
    NOT_REGISTERED,
    /** Player session is already authenticated. */
    ALREADY_AUTHENTICATED,
    /** Operation requires an authenticated session first. */
    NOT_AUTHENTICATED,
    /** Player session has not joined/loaded yet. */
    NOT_JOINED,
    /** Provided password does not match the stored hash. */
    INVALID_PASSWORD,
    /** Password confirmation does not match the password. */
    PASSWORDS_DO_NOT_MATCH,
    /** Password violates length or format rules. */
    INVALID_PASSWORD_FORMAT,
    /** Password contains the player's username. */
    PASSWORD_CONTAINS_USERNAME,
    /** Password is too common, too simple, or contains a forbidden word. */
    PASSWORD_TOO_COMMON,
    /** Password was found in public data breaches (Have I Been Pwned). */
    PASSWORD_LEAKED,
    /** Password consists of digits only. */
    PASSWORD_ONLY_DIGITS,
    /** Password has fewer digits than required. */
    PASSWORD_NEEDS_DIGITS,
    /** Password has fewer letters than required. */
    PASSWORD_NEEDS_LETTERS,
    /** Attempt limit exceeded; session was disconnected or throttled. */
    TOO_MANY_ATTEMPTS,
    /** Account or IP is temporarily locked out due to failed attempts. */
    LOCKED_OUT,
    /** Password succeeded; TOTP verification is required to complete login. */
    TOTP_REQUIRED,
    /** Supplied TOTP or recovery code is invalid. */
    TOTP_INVALID,
    /** TOTP two-factor authentication is already enabled on this account. */
    TOTP_ALREADY_ENABLED,
    /** TOTP two-factor authentication is not enabled on this account. */
    TOTP_NOT_ENABLED,
    /** TOTP two-factor authentication was enabled successfully. */
    TOTP_ENABLED,
    /** TOTP two-factor authentication was disabled successfully. */
    TOTP_DISABLED,
    /** TOTP confirmation attempted without an active setup flow. */
    TOTP_SETUP_REQUIRED,
    /** Supplied recovery code is invalid or already consumed. */
    RECOVERY_CODE_INVALID,
    /** No matching player or account was found. */
    PLAYER_NOT_FOUND,
    /** Client dialog preference was updated. */
    DIALOG_PREFERENCE_UPDATED,
    /** Client dialog preference was set to disabled (command fallback mode). */
    DIALOG_PREFERENCE_DISABLED,
    /** Operation was rejected by a policy hook or {@link ru.privatenull.pnauth.event.PreAuthOperationEvent}. */
    OPERATION_DENIED,
    /** Operation is paused awaiting approval through an external verification ticket. */
    ADDITIONAL_VERIFICATION_REQUIRED
}
