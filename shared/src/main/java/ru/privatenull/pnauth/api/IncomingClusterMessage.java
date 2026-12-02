package ru.privatenull.pnauth.api;

import java.time.Instant;

/**
 * Raw binary cluster message delivered to a {@link ClusterMessenger} listener.
 */
public interface IncomingClusterMessage {
    /** Returns the cluster node identifier that sent this message (for example {@code "proxy-1"} or {@code "hub"}). */
    String sourceNode();

    /** Returns the optional target node identifier, or {@code null} when broadcast. */
    String targetNode();

    /** Returns the channel name this message was sent on. */
    String channel();

    /** Returns a defensive copy of the received raw payload bytes. */
    byte[] data();

    /** Returns the timestamp when the sender created this message. */
    Instant occurredAt();

    /** Sends a direct binary reply back to {@link #sourceNode()} on the same channel. */
    default void reply(byte[] data) {
        reply(channel(), data);
    }

    /** Sends a direct binary reply back to {@link #sourceNode()} on the specified channel. */
    void reply(String channel, byte[] data);
}
