package ru.privatenull.pnauth.api;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Simple byte-array messaging bus between proxies and {@code pnAuth Hub}, similar to plugin channels.
 */
public interface ClusterMessenger {
    /** Broadcasts raw bytes to all other connected cluster nodes on {@code channel}. */
    void send(String channel, byte[] data);

    /** Sends raw bytes to a specific cluster node (for example {@link AuthClusterApi#HUB_TARGET} or {@code "proxy-2"}). */
    void send(String targetNode, String channel, byte[] data);

    /** Subscribes to incoming binary messages on {@code channel} with full context and {@link IncomingClusterMessage#reply}. */
    AutoCloseable listen(String channel, Consumer<IncomingClusterMessage> handler);

    /** Subscribes with a compact {@code (sourceNode, data)} callback for incoming binary messages on {@code channel}. */
    default AutoCloseable listen(String channel, BiConsumer<String, byte[]> handler) {
        return listen(channel, message -> handler.accept(message.sourceNode(), message.data()));
    }
}
