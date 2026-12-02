package ru.privatenull.pnauth.cluster;

import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;
import ru.privatenull.pnauth.event.ClusterMessageEvent;
import ru.privatenull.pnauth.event.PasswordChangedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserLoggedOutEvent;
import ru.privatenull.pnauth.event.UserUnregisteredEvent;
import ru.privatenull.pnauth.service.AuthService;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;

public class AuthClusterCoordinator implements AutoCloseable {
    private final String nodeId;
    private final AuthService auth;
    private final ClusterTransport transport;
    private final List<EventSubscription> subscriptions = new ArrayList<>();
    private final AutoCloseable clusterSubscription;
    private final PersistentClusterOutbox outbox;

    public AuthClusterCoordinator(
            String nodeId,
            AuthService auth,
            ClusterTransport transport,
            Path outboxDirectory
    ) {
        this(nodeId, auth, transport, outboxDirectory, null, null);
    }

    public AuthClusterCoordinator(
            String nodeId,
            AuthService auth,
            ClusterTransport transport,
            Path outboxDirectory,
            ScheduledExecutorService outboxExecutor
    ) {
        this(nodeId, auth, transport, outboxDirectory, outboxExecutor, null);
    }

    public AuthClusterCoordinator(
            String nodeId,
            AuthService auth,
            ClusterTransport transport,
            Path outboxDirectory,
            ScheduledExecutorService outboxExecutor,
            PnLogger logger
    ) {
        this.nodeId = nodeId;
        this.auth = auth;
        this.transport = transport;
        this.outbox = new PersistentClusterOutbox(outboxDirectory, transport, outboxExecutor, logger);

        subscriptions.add(auth.events().subscribe(UserAuthenticatedEvent.class, event ->
                publish(ClusterEvent.Type.SESSION_AUTHENTICATED, event.uniqueId())
        ));
        subscriptions.add(auth.events().subscribe(UserLoggedOutEvent.class, event ->
                publish(ClusterEvent.Type.SESSION_INVALIDATED, event.uniqueId())
        ));
        subscriptions.add(auth.events().subscribe(UserUnregisteredEvent.class, event -> {
            auth.invalidateClusterSession(event.uniqueId());
            publish(ClusterEvent.Type.ACCOUNT_DELETED, event.uniqueId());
        }));
        subscriptions.add(auth.events().subscribe(PasswordChangedEvent.class, event -> {
            // Смена пароля всегда завершает текущую и все удалённые сессии.
            auth.revokeClusterSession(event.uniqueId());
            publish(ClusterEvent.Type.ACCOUNT_CHANGED, event.uniqueId());
        }));
        auth.installClusterPublisher(this::publishCustom);
        clusterSubscription = transport.subscribe(event -> {
            if (event.type() == ClusterEvent.Type.CUSTOM) {
                if (DefaultClusterMessenger.isBinary(event)) {
                    auth.dispatchBinaryClusterEvent(event);
                } else if (event.ticketId() != null && !event.ticketId().isBlank()) {
                    auth.events().callEvent(new ClusterMessageEvent(
                            event.sourceNode(),
                            event.targetNode(),
                            event.ticketId(),
                            event.playerId(),
                            event.attributes(),
                            event.occurredAt()
                    ));
                }
                return;
            }
            UUID playerId = event.playerId();
            if (playerId == null) {
                return;
            }
            switch (event.type()) {
                case SESSION_INVALIDATED, ACCOUNT_DELETED -> auth.invalidateClusterSession(playerId);
                case ACCOUNT_CHANGED -> auth.revokeClusterSession(playerId);
                default -> {
                }
            }
        });
    }

    public void publishCustom(String channel, String targetNode, UUID playerId, Map<String, String> payload) {
        outbox.enqueue(new ClusterEvent(
                UUID.randomUUID(),
                ClusterEvent.Type.CUSTOM,
                nodeId,
                targetNode,
                playerId,
                channel,
                Instant.now(),
                payload
        ));
    }

    private void publish(ClusterEvent.Type type, UUID playerId) {
        outbox.enqueue(new ClusterEvent(UUID.randomUUID(), type, nodeId, playerId, null, Instant.now()));
    }

    @Override
    public void close() {
        auth.installClusterPublisher(null);
        try {
            clusterSubscription.close();
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
        for (int index = subscriptions.size() - 1; index >= 0; index--) {
            subscriptions.get(index).close();
        }
        subscriptions.clear();
        outbox.close();
        transport.close();
    }
}
