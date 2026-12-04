package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.extension.AuthOperation;

import java.util.Objects;
import java.util.UUID;

/**
 * Fired on each password login or TOTP verification attempt, regardless of whether it succeeded or failed.
 */
public final class AuthenticationAttemptEvent extends UserAuthEvent {
    private final UUID uniqueId;
    private final String username;
    private final AuthOperation operation;
    private final AuthResult result;
    private final String ip;

    public AuthenticationAttemptEvent(UUID uniqueId, String username, AuthOperation operation, AuthResult result) {
        this(uniqueId, username, operation, result, null);
    }

    public AuthenticationAttemptEvent(UUID uniqueId, String username, AuthOperation operation, AuthResult result,
                                      String ip) {
        this.ip = ip;
        this.uniqueId = uniqueId;
        this.username = username;
        this.operation = operation;
        this.result = result;
    }

    @Override
    public UUID uniqueId() {
        return uniqueId;
    }

    @Override
    public String username() {
        return username;
    }

    public AuthOperation operation() {
        return operation;
    }

    /** Откуда пытались; {@code null}, если неизвестно. */
    public String ip() {
        return ip;
    }

    public AuthResult result() {
        return result;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AuthenticationAttemptEvent that)) {
            return false;
        }
        return Objects.equals(uniqueId, that.uniqueId)
                && Objects.equals(username, that.username)
                && operation == that.operation
                && result == that.result;
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId, username, operation, result);
    }

    @Override
    public String toString() {
        return "AuthenticationAttemptEvent["
                + "uniqueId=" + uniqueId
                + ", username=" + username
                + ", operation=" + operation
                + ", result=" + result
                + ']';
    }
}
