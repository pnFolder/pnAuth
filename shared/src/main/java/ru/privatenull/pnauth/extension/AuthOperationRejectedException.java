package ru.privatenull.pnauth.extension;

import ru.privatenull.pnauth.api.AuthResult;

/**
 * Exception thrown when an operation is rejected by an {@link AuthPolicyHook} or verification check,
 * carrying the mapped {@link AuthResult} status.
 */
public class AuthOperationRejectedException extends RuntimeException {
    private final AuthResult result;

    public AuthOperationRejectedException(AuthResult result, String message) {
        super(message);
        this.result = result;
    }

    public AuthResult result() {
        return result;
    }
}
