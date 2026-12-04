package ru.privatenull.pnauth.api;

/**
 * Result of a pre-login admission check evaluated before routing an incoming player.
 *
 * @param allowed whether the player is permitted to connect
 * @param forceOnlineMode whether the proxy should require Mojang online-mode for this connection
 * @param reason admission outcome reason
 * @param accounts accounts already registered from this IP, filled for {@link Reason#REGISTERED_IP_LIMIT}
 *                 when names are allowed to be shown; otherwise empty
 * @param waitSeconds how long to wait before joining again, filled for {@link Reason#REJOIN_DELAY}
 *                    and {@link Reason#LOCKED_OUT}; otherwise 0
 */
public record AdmissionDecision(boolean allowed, boolean forceOnlineMode, Reason reason, java.util.List<String> accounts, long waitSeconds) {
    public AdmissionDecision {
        accounts = accounts != null ? java.util.List.copyOf(accounts) : java.util.List.of();
        waitSeconds = Math.max(0, waitSeconds);
    }

    public AdmissionDecision(boolean allowed, boolean forceOnlineMode, Reason reason, java.util.List<String> accounts) {
        this(allowed, forceOnlineMode, reason, accounts, 0);
    }

    public AdmissionDecision(boolean allowed, boolean forceOnlineMode, Reason reason) {
        this(allowed, forceOnlineMode, reason, java.util.List.of(), 0);
    }

    /** Categorized outcome reasons for an admission check. */
    public enum Reason {
        /** Connection is permitted. */
        ALLOWED,
        /** Too many online accounts are currently connected from the same IP. */
        ONLINE_IP_LIMIT,
        /** Too many accounts are already registered from the same IP. */
        REGISTERED_IP_LIMIT,
        /** The IP address is temporarily banned due to repeated failed attempts. */
        BANNED,
        /** The nickname left moments ago and must wait before joining again. */
        REJOIN_DELAY,
        /** The nickname does not match the allowed pattern. */
        INVALID_NAME,
        /** The account was registered with a different letter case; {@code accounts} holds the registered name. */
        WRONG_NAME_CASE,
        /** Too many wrong passwords from this IP: the account is locked for {@code waitSeconds}. */
        LOCKED_OUT,
        /** The owner froze the account from a messenger bot. */
        FROZEN,
        /** Account storage or hub could not be reached to evaluate admission. */
        DATABASE_ERROR,
        /** Rejected by an extension policy hook or {@link ru.privatenull.pnauth.event.PreAuthOperationEvent}. */
        POLICY_DENIED
    }
}
