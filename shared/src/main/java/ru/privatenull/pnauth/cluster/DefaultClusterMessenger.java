package ru.privatenull.pnauth.cluster;

import ru.privatenull.pnauth.api.ClusterMessenger;
import ru.privatenull.pnauth.api.IncomingClusterMessage;
import ru.privatenull.pnauth.storage.AddonDataKeys;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Shared binary {@link ClusterMessenger} implementation backed by {@link ClusterEvent} attributes.
 */
public final class DefaultClusterMessenger implements ClusterMessenger {
    public static final String BINARY_ATTRIBUTE = "__bin";

    private final Sender sender;
    private final ConcurrentHashMap<String, List<Consumer<IncomingClusterMessage>>> listeners = new ConcurrentHashMap<>();

    public DefaultClusterMessenger(Sender sender) {
        this.sender = Objects.requireNonNull(sender, "sender");
    }

    public static boolean isBinary(ClusterEvent event) {
        return event != null
                && event.type() == ClusterEvent.Type.CUSTOM
                && event.attributes().containsKey(BINARY_ATTRIBUTE);
    }

    @Override
    public void send(String channel, byte[] data) {
        send(null, channel, data);
    }

    @Override
    public void send(String targetNode, String channel, byte[] data) {
        String normalizedChannel = AddonDataKeys.requireBounded(
                channel, "channel", AddonDataKeys.MAX_NAMESPACE_LENGTH, false
        );
        String normalizedTarget = (targetNode != null && !targetNode.isBlank())
                ? AddonDataKeys.requireBounded(targetNode, "targetNode", AddonDataKeys.MAX_NAMESPACE_LENGTH, false)
                : null;
        Objects.requireNonNull(data, "data");
        String encoded = Base64.getEncoder().encodeToString(data);
        sender.send(normalizedChannel, normalizedTarget, Map.of(BINARY_ATTRIBUTE, encoded));
    }

    @Override
    public AutoCloseable listen(String channel, Consumer<IncomingClusterMessage> handler) {
        String normalizedChannel = AddonDataKeys.requireBounded(
                channel, "channel", AddonDataKeys.MAX_NAMESPACE_LENGTH, false
        );
        Objects.requireNonNull(handler, "handler");
        List<Consumer<IncomingClusterMessage>> list = listeners.computeIfAbsent(
                normalizedChannel, ignored -> new CopyOnWriteArrayList<>()
        );
        list.add(handler);
        return () -> {
            list.remove(handler);
            listeners.computeIfPresent(normalizedChannel, (ignored, current) -> current.isEmpty() ? null : current);
        };
    }

    /** Decodes and dispatches an incoming binary cluster event to matching channel listeners. */
    public boolean dispatch(ClusterEvent event) {
        if (!isBinary(event) || event.ticketId() == null || event.ticketId().isBlank()) {
            return false;
        }
        String channel = event.ticketId();
        List<Consumer<IncomingClusterMessage>> handlers = listeners.get(channel);
        if (handlers == null || handlers.isEmpty()) {
            return true;
        }
        byte[] decoded = Base64.getDecoder().decode(event.attributes().get(BINARY_ATTRIBUTE));
        IncomingClusterMessage message = new IncomingMessage(
                event.sourceNode(),
                event.targetNode(),
                channel,
                decoded,
                event.occurredAt()
        );
        for (Consumer<IncomingClusterMessage> handler : handlers) {
            handler.accept(message);
        }
        return true;
    }

    public void clear() {
        listeners.clear();
    }

    @FunctionalInterface
    public interface Sender {
        void send(String channel, String targetNode, Map<String, String> attributes);
    }

    private final class IncomingMessage implements IncomingClusterMessage {
        private final String sourceNode;
        private final String targetNode;
        private final String channel;
        private final byte[] data;
        private final Instant occurredAt;

        private IncomingMessage(
                String sourceNode,
                String targetNode,
                String channel,
                byte[] data,
                Instant occurredAt
        ) {
            this.sourceNode = sourceNode;
            this.targetNode = targetNode;
            this.channel = channel;
            this.data = data;
            this.occurredAt = occurredAt;
        }

        @Override
        public String sourceNode() {
            return sourceNode;
        }

        @Override
        public String targetNode() {
            return targetNode;
        }

        @Override
        public String channel() {
            return channel;
        }

        @Override
        public byte[] data() {
            return data.clone();
        }

        @Override
        public Instant occurredAt() {
            return occurredAt;
        }

        @Override
        public void reply(String replyChannel, byte[] replyData) {
            DefaultClusterMessenger.this.send(sourceNode, replyChannel, replyData);
        }
    }
}
