package ru.privatenull.pnauth.cluster.transport;

import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.wire.HubEventBatch;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public class HubClusterTransport implements ClusterTransport {
    private final HubApiClient client;
    private final String nodeId;
    private final PnLogger logger;
    private final List<Consumer<ClusterEvent>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean healthy = new AtomicBoolean(false);
    private final ExecutorService executor;

    private volatile long sequence = -1L;
    private volatile CompletableFuture<HubEventBatch> activePoll;

    public HubClusterTransport(HubApiClient client, String nodeId) {
        this(client, nodeId, null, null);
    }

    public HubClusterTransport(HubApiClient client, String nodeId, ExecutorService providedExecutor) {
        this(client, nodeId, providedExecutor, null);
    }

    public HubClusterTransport(
            HubApiClient client,
            String nodeId,
            ExecutorService providedExecutor,
            PnLogger logger
    ) {
        this.client = client;
        this.nodeId = nodeId;
        this.logger = logger;
        this.executor = providedExecutor != null
                ? providedExecutor
                : Executors.newSingleThreadExecutor(task -> {
                    Thread thread = new Thread(task, "pnauth-cluster-hub-" + nodeId);
                    thread.setDaemon(true);
                    return thread;
                });
        this.executor.execute(this::pollLoop);
    }

    @Override
    public void publish(ClusterEvent event) {
        if (!Objects.equals(event.sourceNode(), nodeId)) {
            throw new IllegalArgumentException("Cluster event source does not match this node");
        }
        client.publishEvent(event).join();
        healthy.set(true);
    }

    @Override
    public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    private void pollLoop() {
        while (running.get()) {
            try {
                CompletableFuture<HubEventBatch> poll = client.pollEvents(sequence, nodeId);
                activePoll = poll;
                HubEventBatch batch = poll.join();
                activePoll = null;
                sequence = batch.lastSequence;
                List<HubEventWire> wires = batch.events;
                if (wires != null) {
                    for (HubEventWire wire : wires) {
                        ClusterEvent event = wire.event();
                        boolean targetedElsewhere = event.targetNode() != null && !Objects.equals(event.targetNode(), nodeId);
                        if (!Objects.equals(event.sourceNode(), nodeId) && !targetedElsewhere) {
                            for (Consumer<ClusterEvent> listener : listeners) {
                                try {
                                    listener.accept(event);
                                } catch (Throwable failure) {
                                    if (logger != null) {
                                        logger.error("Cluster event listener failed", failure);
                                    }
                                }
                            }
                        }
                    }
                }
                healthy.set(true);
            } catch (CancellationException ignored) {
                if (!running.get()) {
                    break;
                }
            } catch (Exception failure) {
                healthy.set(false);
                if (running.get() && logger != null) {
                    logger.warning("Cluster polling failed", failure);
                }
                if (running.get()) {
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
    }

    @Override
    public boolean healthy() {
        return healthy.get();
    }

    @Override
    public void close() {
        running.set(false);
        CompletableFuture<HubEventBatch> poll = activePoll;
        if (poll != null) {
            poll.cancel(true);
        }
        executor.shutdownNow();
        listeners.clear();
    }
}
