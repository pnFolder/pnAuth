package ru.privatenull.pnauth.hub.addon;

/**
 * Entry point implemented by external addons running directly inside {@code pnAuth Hub}.
 *
 * <p>External JARs placed in the Hub {@code addons/} directory are discovered via
 * {@link java.util.ServiceLoader} ({@code META-INF/services/ru.privatenull.pnauth.hub.addon.HubAddon}).
 */
public interface HubAddon {
    /** Returns the unique identifier of this addon (used for data folder and HTTP route namespacing). */
    String id();

    /** Called by {@code pnAuth Hub} once core Hub services are initialized. */
    default void onEnable(HubAddonContext context) throws Exception {
    }

    /** Called by {@code pnAuth Hub} during shutdown so the addon can release bots, clients, or threads. */
    default void onDisable() throws Exception {
    }
}
