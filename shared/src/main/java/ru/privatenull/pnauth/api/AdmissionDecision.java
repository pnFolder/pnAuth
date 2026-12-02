package ru.privatenull.pnauth.api;

/**
 * Result of a pre-login admission check evaluated before routing an incoming player.
 *
 * @param allowed whether the player is permitted to connect
 * @param forceOnlineMode whether the proxy should require Mojang online-mode for this connection
 * @param reason admission outcome reason
 */
public record AdmissionDecision(boolean allowed, boolean forceOnlineMode, Reason reason) {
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
        /** Account storage or hub could not be reached to evaluate admission. */
        DATABASE_ERROR,
        /** Rejected by an extension policy hook or {@link ru.privatenull.pnauth.event.PreAuthOperationEvent}. */
        POLICY_DENIED
    }
}
