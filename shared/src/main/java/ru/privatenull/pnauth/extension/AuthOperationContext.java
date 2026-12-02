package ru.privatenull.pnauth.extension;

import java.util.Map;
import java.util.UUID;

/**
 * Context describing an {@link AuthOperation} passed to {@link AuthPolicyHook} and operation events.
 *
 * @param operation type of operation being evaluated
 * @param phase execution stage at which the policy is evaluated
 * @param uniqueId player UUID (may be {@code null} for pre-login admission or username-based admin operations)
 * @param username player or target account username
 * @param ip player IP address (may be {@code null} if unavailable)
 * @param attributes additional metadata such as {@code command}, {@code server}, or {@code onlineAccountsFromIp}
 */
public record AuthOperationContext(
        AuthOperation operation,
        AuthPhase phase,
        UUID uniqueId,
        String username,
        String ip,
        Map<String, String> attributes
) {
    public AuthOperationContext {
        if (attributes == null) {
            attributes = Map.of();
        }
    }

    /** Creates a context with an empty attribute map for the given phase. */
    public AuthOperationContext(
            AuthOperation operation,
            AuthPhase phase,
            UUID uniqueId,
            String username,
            String ip
    ) {
        this(operation, phase, uniqueId, username, ip, Map.of());
    }

    /** Creates a context defaulting to {@link AuthPhase#BEFORE_EXECUTION}. */
    public AuthOperationContext(
            AuthOperation operation,
            UUID uniqueId,
            String username,
            String ip,
            Map<String, String> attributes
    ) {
        this(operation, AuthPhase.BEFORE_EXECUTION, uniqueId, username, ip, attributes != null ? attributes : Map.of());
    }

    /** Returns a copy of this context with an updated {@link AuthPhase}. */
    public AuthOperationContext at(AuthPhase value) {
        return new AuthOperationContext(operation, value, uniqueId, username, ip, attributes);
    }

    /** Creates a user operation context at {@link AuthPhase#BEFORE_EXECUTION} without extra attributes. */
    public static AuthOperationContext user(AuthOperation operation, UUID id, String username, String ip) {
        return new AuthOperationContext(operation, AuthPhase.BEFORE_EXECUTION, id, username, ip, Map.of());
    }
}
