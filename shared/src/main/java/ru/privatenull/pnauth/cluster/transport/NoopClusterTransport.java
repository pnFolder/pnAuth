package ru.privatenull.pnauth.cluster.transport;

import ru.privatenull.pnauth.cluster.ClusterEvent;

import java.util.function.Consumer;

public final class NoopClusterTransport implements ClusterTransport {
    public static final NoopClusterTransport INSTANCE = new NoopClusterTransport();

    private NoopClusterTransport() {
    }

    @Override
    public void publish(ClusterEvent event) {
    }

    @Override
    public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
        return () -> {
        };
    }

    @Override
    public boolean healthy() {
        return true;
    }

    @Override
    public void close() {
    }
}
