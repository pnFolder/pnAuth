package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.api.AdmissionDecision;

import java.util.Objects;

/**
 * Fired after a pre-login admission check completes for an incoming connection.
 */
public final class AdmissionEvaluatedEvent extends AuthEvent {
    private final String username;
    private final String ip;
    private final AdmissionDecision decision;

    public AdmissionEvaluatedEvent(String username, String ip, AdmissionDecision decision) {
        this.username = username;
        this.ip = ip;
        this.decision = decision;
    }

    public String username() {
        return username;
    }

    public String ip() {
        return ip;
    }

    public AdmissionDecision decision() {
        return decision;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AdmissionEvaluatedEvent that)) {
            return false;
        }
        return Objects.equals(username, that.username)
                && Objects.equals(ip, that.ip)
                && Objects.equals(decision, that.decision);
    }

    @Override
    public int hashCode() {
        return Objects.hash(username, ip, decision);
    }

    @Override
    public String toString() {
        return "AdmissionEvaluatedEvent["
                + "username=" + username
                + ", ip=" + ip
                + ", decision=" + decision
                + ']';
    }
}
