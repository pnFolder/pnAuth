package ru.privatenull.pnauth.hub.addon;

import com.sun.net.httpserver.HttpHandler;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthClusterApi;
import ru.privatenull.pnauth.api.ClusterMessenger;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.config.AddonConfigs;
import ru.privatenull.pnauth.verification.VerificationService;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runtime context provided to each {@link HubAddon} enabled inside {@code pnAuth Hub}.
 */
public interface HubAddonContext {
    /** Returns the source node identifier used by the Hub itself ({@code "hub"}). */
    default String hubNodeId() {
        return AuthClusterApi.HUB_TARGET;
    }

    /** Returns this addon's dedicated configuration and data directory under {@code addons/<id>/}. */
    Path dataFolder();

    /** Returns the pnLibrary {@link ConfigScope} bound to {@link #dataFolder()}. */
    ConfigScope configs();

    /** Registers a reloadable YAML configuration file inside {@link #dataFolder()} using pnAuth conventions. */
    default <T> ManagedConfig<T> config(String fileName, Class<T> type, Supplier<T> defaults) {
        return AddonConfigs.registerYaml(configs(), fileName, type, defaults);
    }

    /** Returns an asynchronous {@link AddonStorage} view backed directly by Hub's SQL repository. */
    AddonStorage addonStorage(String namespace);

    /** Returns the structured Paper-style {@link VerificationService} running on Hub. */
    VerificationService verification();

    /** Returns the simple byte-array {@link ClusterMessenger} for exchanging raw bytes with proxies. */
    ClusterMessenger messaging();

    /** Subscribes to incoming cluster events published by connected proxy nodes. */
    AutoCloseable subscribe(Consumer<ClusterEvent> listener);

    /** Subscribes to custom {@link ClusterEvent.Type#CUSTOM} events matching the given channel. */
    AutoCloseable subscribe(String channel, Consumer<ClusterEvent> listener);

    /**
     * Publishes a custom cluster event from the Hub to proxies.
     *
     * @param channel non-blank channel name up to 64 characters
     * @param targetNode specific proxy node ID, or {@code null} to broadcast to all proxies
     * @param playerId optional related player UUID
     * @param payload immutable attributes (must not contain sensitive key names)
     * @return the monotonically assigned Hub event sequence number
     */
    long publishEvent(String channel, String targetNode, UUID playerId, Map<String, String> payload);

    /** Broadcasts a custom cluster event from the Hub to all proxies. */
    default long publishEvent(String channel, UUID playerId, Map<String, String> payload) {
        return publishEvent(channel, null, playerId, payload);
    }

    /** Broadcasts a custom cluster event without a bound player UUID. */
    default long publishEvent(String channel, Map<String, String> payload) {
        return publishEvent(channel, null, null, payload);
    }

    /** Looks up basic non-sensitive account details by UUID. */
    Optional<HubAccountInfo> findAccount(UUID uniqueId);

    /** Looks up basic non-sensitive account details by username. */
    Optional<HubAccountInfo> findAccount(String username);

    /** Returns a shared daemon {@link ScheduledExecutorService} for Hub addon background tasks. */
    ScheduledExecutorService scheduler();

    /**
     * Registers a custom HTTP route (such as a bot webhook) under {@code /addons/<addonId>/<relativePath>}.
     */
    void registerHttpRoute(String relativePath, HttpHandler handler);
}
