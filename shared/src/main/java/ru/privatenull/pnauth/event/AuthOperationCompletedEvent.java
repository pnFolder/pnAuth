package ru.privatenull.pnauth.event;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.extension.AuthOperationContext;

import java.util.Objects;

/**
 * Fired after a guarded {@link ru.privatenull.pnauth.extension.AuthOperation} finishes,
 * providing its {@link AuthOperationContext} and resulting {@link AuthResult}.
 */
public final class AuthOperationCompletedEvent extends AuthEvent {
    private final AuthOperationContext context;
    private final AuthResult result;

    public AuthOperationCompletedEvent(AuthOperationContext context, AuthResult result) {
        this.context = context;
        this.result = result;
    }

    public AuthOperationContext context() {
        return context;
    }

    public AuthResult result() {
        return result;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AuthOperationCompletedEvent that)) {
            return false;
        }
        return Objects.equals(context, that.context) && result == that.result;
    }

    @Override
    public int hashCode() {
        return Objects.hash(context, result);
    }

    @Override
    public String toString() {
        return "AuthOperationCompletedEvent["
                + "context=" + context
                + ", result=" + result
                + ']';
    }
}
