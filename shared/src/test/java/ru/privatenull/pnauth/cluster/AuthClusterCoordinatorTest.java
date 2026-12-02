package ru.privatenull.pnauth.cluster;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.cluster.transport.DatabaseClusterTransport;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.event.AuthEvents;
import ru.privatenull.pnauth.event.ClusterMessageEvent;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthRepository;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthClusterCoordinatorTest {
    @Test
    void deliversCustomAddonMessagesAcrossNodesIncludingBroadcastWithoutPlayer(@TempDir Path dir) throws Exception {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("cluster.db");
        ScheduledExecutorService execA = Executors.newScheduledThreadPool(2);
        ScheduledExecutorService execB = Executors.newScheduledThreadPool(2);
        AuthRepository noopRepo = emptyRepo();
        AuthService nodeA = new AuthService(
                noopRepo,
                AuthSettings.defaults(),
                new TotpService(noopRepo, TotpKeyStore.loadOrCreate(dir.resolve("a.key"))),
                FeatureSettings.defaults(),
                AuthEvents.authEvents(),
                new DefaultAuthExtensionRegistry(),
                execA
        );
        AuthService nodeB = new AuthService(
                noopRepo,
                AuthSettings.defaults(),
                new TotpService(noopRepo, TotpKeyStore.loadOrCreate(dir.resolve("b.key"))),
                FeatureSettings.defaults(),
                AuthEvents.authEvents(),
                new DefaultAuthExtensionRegistry(),
                execB
        );
        try (DatabaseClusterTransport transportA = new DatabaseClusterTransport(dbUrl, "", "", "node-a", Duration.ofMillis(20));
             DatabaseClusterTransport transportB = new DatabaseClusterTransport(dbUrl, "", "", "node-b", Duration.ofMillis(20));
             AuthClusterCoordinator coordA = new AuthClusterCoordinator("node-a", nodeA, transportA, dir.resolve("outbox-a"));
             AuthClusterCoordinator coordB = new AuthClusterCoordinator("node-b", nodeB, transportB, dir.resolve("outbox-b"))) {
            CountDownLatch latch = new CountDownLatch(2);
            AtomicReference<ClusterMessageEvent> playerScoped = new AtomicReference<>();
            AtomicReference<ClusterMessageEvent> globalBroadcast = new AtomicReference<>();

            var subscription = nodeB.events().subscribe(ClusterMessageEvent.class, event -> {
                if ("2fa:approved".equals(event.channel())) {
                    playerScoped.set(event);
                    latch.countDown();
                } else if ("2fa:config-reload".equals(event.channel())) {
                    globalBroadcast.set(event);
                    latch.countDown();
                }
            });
            try {
                UUID playerId = UUID.randomUUID();
                nodeA.publishClusterEvent("2fa:approved", playerId, Map.of("provider", "TELEGRAM", "chat", "42"));
                nodeA.publishClusterEvent("2fa:config-reload", Map.of("version", "2"));

                assertTrue(latch.await(4, TimeUnit.SECONDS));
                ClusterMessageEvent first = playerScoped.get();
                assertEquals("node-a", first.sourceNode());
                assertEquals(playerId, first.playerId());
                assertEquals("TELEGRAM", first.payload().get("provider"));
                assertEquals("42", first.payload().get("chat"));

                ClusterMessageEvent second = globalBroadcast.get();
                assertEquals("node-a", second.sourceNode());
                assertNull(second.targetNode());
                assertNull(second.playerId());
                assertEquals("2", second.payload().get("version"));

                // Targeted delivery: node-b receives node-b target, ignores node-c target
                CountDownLatch targetedLatch = new CountDownLatch(1);
                AtomicReference<ClusterMessageEvent> targetedRef = new AtomicReference<>();
                var targetedSub = nodeB.events().subscribe(ClusterMessageEvent.class, event -> {
                    if ("2fa:targeted".equals(event.channel())) {
                        targetedRef.set(event);
                        targetedLatch.countDown();
                    }
                });
                try {
                    nodeA.publishClusterEvent("2fa:targeted", "node-c", playerId, Map.of("for", "c"));
                    nodeA.publishClusterEvent("2fa:targeted", "node-b", playerId, Map.of("for", "b"));
                    assertTrue(targetedLatch.await(4, TimeUnit.SECONDS));
                    assertEquals("node-b", targetedRef.get().targetNode());
                    assertEquals("b", targetedRef.get().payload().get("for"));
                } finally {
                    targetedSub.close();
                }

                // Binary ClusterMessenger: node-a -> node-b -> reply back to node-a
                CountDownLatch binLatch = new CountDownLatch(1);
                AtomicReference<byte[]> replyBytes = new AtomicReference<>();
                var nodeBListen = nodeB.messaging().listen("my:bin", msg -> {
                    byte[] payload = msg.data();
                    msg.reply(new byte[]{(byte) (payload[0] + 1), (byte) (payload[1] + 1)});
                });
                var nodeAListen = nodeA.messaging().listen("my:bin", (from, data) -> {
                    if ("node-b".equals(from)) {
                        replyBytes.set(data);
                        binLatch.countDown();
                    }
                });
                try {
                    nodeA.messaging().send("node-b", "my:bin", new byte[]{10, 20});
                    assertTrue(binLatch.await(4, TimeUnit.SECONDS));
                    org.junit.jupiter.api.Assertions.assertArrayEquals(new byte[]{11, 21}, replyBytes.get());
                } finally {
                    nodeBListen.close();
                    nodeAListen.close();
                }
            } finally {
                subscription.close();
            }
        } finally {
            nodeA.close();
            nodeB.close();
            execA.shutdownNow();
            execB.shutdownNow();
        }
    }

    private static AuthRepository emptyRepo() {
        return new AuthRepository() {
            @Override
            public Optional<ru.privatenull.pnauth.storage.AuthRecord> findByUniqueId(UUID uniqueId) {
                return Optional.empty();
            }

            @Override
            public Optional<ru.privatenull.pnauth.storage.AuthRecord> findByUsername(String username) {
                return Optional.empty();
            }

            @Override
            public boolean create(ru.privatenull.pnauth.storage.AuthRecord record) {
                return false;
            }

            @Override
            public boolean updateUsername(UUID uniqueId, String username) {
                return false;
            }

            @Override
            public void updateLastLogin(UUID uniqueId, long timestamp) {
            }

            @Override
            public void updatePassword(UUID uniqueId, ru.privatenull.pnauth.storage.PasswordHash passwordHash) {
            }
        };
    }
}
