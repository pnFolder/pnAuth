package ru.privatenull.pnauth.event;

import java.util.UUID;

/**
 * Fired synchronously while a player with an existing account joins, before pnAuth decides whether to let
 * them in without a password. A permissions or trust addon can answer here using whatever backend it has
 * (permission groups, an allow-list, its own database):
 * <ul>
 *     <li>{@link #denySession()} — never restore this player by IP session; the password is required;</li>
 *     <li>{@link #bypass()} — treat the player as authenticated without a password and without 2FA
 *     (for trusted automation accounts). A frozen account is never bypassed.</li>
 * </ul>
 * Handlers must be fast: the join waits for them. Not fired for names without an account.
 */
public final class SessionDecisionEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final String ip;
    private final boolean sessionCandidate;
    private volatile boolean sessionDenied;
    private volatile boolean bypass;

    public SessionDecisionEvent(UUID uniqueId, String username, String ip, boolean sessionCandidate) {
        this.uniqueId = uniqueId;
        this.username = username;
        this.ip = ip == null ? "" : ip;
        this.sessionCandidate = sessionCandidate;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public String ip() {
        return ip;
    }

    /** {@code true}, if by the settings this join could be restored by IP session. */
    public boolean sessionCandidate() {
        return sessionCandidate;
    }

    /** Requires the password even though the IP session would apply. */
    public void denySession() {
        this.sessionDenied = true;
    }

    public boolean sessionAllowed() {
        return !sessionDenied;
    }

    /** Lets the player in without a password and without 2FA. */
    public void bypass() {
        this.bypass = true;
    }

    public boolean bypassRequested() {
        return bypass;
    }
}
