package ru.privatenull.pnauth.extension;

/**
 * Execution stage of an {@link AuthOperation} at which {@link AuthPolicyHook} is invoked.
 */
public enum AuthPhase {
    /** Initial operation request before credentials or session state are verified. */
    REQUEST,

    /** Credentials (password or session) have passed verification, before applying state changes. */
    CREDENTIAL_VERIFIED,

    /** Immediately before executing the operation and persisting its outcome. */
    BEFORE_EXECUTION
}
