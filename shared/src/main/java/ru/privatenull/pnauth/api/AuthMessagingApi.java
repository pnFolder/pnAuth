package ru.privatenull.pnauth.api;

/** Exposes the {@link ClusterMessenger} for exchanging raw byte payloads across the cluster. */
public interface AuthMessagingApi {
    /** Returns the binary cluster messaging service. */
    ClusterMessenger messaging();
}
