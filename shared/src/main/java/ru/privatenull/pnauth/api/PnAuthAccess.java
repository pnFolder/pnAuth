package ru.privatenull.pnauth.api;

/**
 * Single public entry point into pnAuth for external plugins and modules.
 * Platform plugin classes do not expose the API directly; instead, they attach their active
 * {@link PnAuthHandle} on startup and detach it on shutdown.
 *
 * <p>Example: {@code PnAuthAccess.handle().api().status(uuid)}.
 */
public final class PnAuthAccess {
    private static volatile PnAuthHandle current;

    private PnAuthAccess() {
    }

    /** Returns the currently active pnAuth handle, or {@code null} if pnAuth is not running. */
    public static PnAuthHandle handle() {
        return current;
    }

    /** Registers the active platform handle; called by platform plugins during startup. */
    public static void attach(PnAuthHandle handle) {
        current = handle;
    }

    /** Unregisters the active platform handle; called by platform plugins during shutdown. */
    public static void detach(PnAuthHandle handle) {
        if (current == handle) {
            current = null;
        }
    }
}
