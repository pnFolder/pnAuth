package ru.privatenull.pnauth.extension;

/**
 * Authentication and access-control operations evaluated by extension policies and pre-auth events.
 *
 * <p>Used across:
 * <ul>
 *     <li>{@link AuthPolicyHook} to allow, deny, or require external verification before execution;</li>
 *     <li>{@link ru.privatenull.pnauth.event.PreAuthOperationEvent} to cancel proxy access or admission checks;</li>
 *     <li>{@code external-verification.operations} configuration to specify which actions require external approval.</li>
 * </ul>
 */
public enum AuthOperation {
    /** Pre-login admission check (IP bans, online/registered per-IP limits, and policy hooks). */
    ADMISSION,

    /** Player join and initial session resolution ({@code onJoin}). */
    JOIN,

    /** New account registration initiated by a player. */
    REGISTER,

    /** Password authentication into an existing account. */
    LOGIN,

    /** Voluntary session logout ({@code /logout}). */
    LOGOUT,

    /** Player-initiated password change using their current password. */
    CHANGE_PASSWORD,

    /** Player-initiated account deletion with password confirmation. */
    UNREGISTER,

    /** Starting two-factor authentication (TOTP) setup to generate a secret and recovery codes. */
    TOTP_SETUP,

    /** Verifying a TOTP code (confirming initial setup or completing a {@code TOTP_PENDING} login). */
    TOTP_VERIFY,

    /** Disabling two-factor authentication (TOTP) on an account. */
    TOTP_DISABLE,

    /** Toggling premium (Mojang online-mode) status for an account by the player or an administrator. */
    PREMIUM_CHANGE,

    /** Checking whether a player may connect to a backend server (provides the {@code server} attribute). */
    SERVER_ACCESS,

    /** Checking whether an unauthenticated player may execute a command (provides the {@code command} attribute). */
    COMMAND,

    /** Checking whether an unauthenticated player may send a chat message. */
    CHAT,

    /** Administrator forcing a player session to authenticate without a password. */
    ADMIN_FORCE_LOGIN,

    /** Administrator forcibly registering a new account for a username. */
    ADMIN_FORCE_REGISTER,

    /** Administrator forcibly deleting a player's account. */
    ADMIN_UNREGISTER,

    /** Administrator forcibly changing a player's password. */
    ADMIN_CHANGE_PASSWORD
}
