package ru.privatenull.pnauth.cluster;

import ru.privatenull.pnauth.storage.AuthRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * Из всех прокси с одной базой только один принимает сообщения бота. Он берёт «аренду» и продлевает её;
 * пропал — через срок аренды её берёт другой. Один прокси получает её сразу.
 */
public final class BotLeader implements AutoCloseable {
    private static final String NAMESPACE = "pnauth-roles";
    private static final String KEY = "leader";

    private final AuthRepository repository;
    private final String role;
    private final String instance;
    private final Duration lease;
    private final boolean allowed;
    private final Clock clock;
    private final Consumer<Boolean> changed;
    private volatile long heldUntil;
    private volatile boolean leading;
    private static volatile Duration configuredLease = Duration.ofSeconds(15);
    private static volatile String configuredNode = "";

    /** {@code config.yml → network.cluster.bot-lease / bot-node}. */
    public static void configure(Duration lease, String node) {
        configuredLease = lease == null ? Duration.ofSeconds(15) : lease;
        configuredNode = node == null ? "" : node.trim();
    }

    public static Duration configuredLease() {
        return configuredLease;
    }

    /** Может ли прокси с этим nodeId принимать сообщения бота. */
    public static boolean allows(String nodeId) {
        return configuredNode.isEmpty() || configuredNode.equals(nodeId);
    }

    public BotLeader(AuthRepository repository, String role, String instance, Duration lease, boolean allowed,
                     Clock clock, Consumer<Boolean> changed) {
        this.repository = repository;
        this.role = role;
        this.instance = instance;
        this.lease = lease.compareTo(Duration.ofSeconds(5)) < 0 ? Duration.ofSeconds(5) : lease;
        this.allowed = allowed;
        this.clock = clock;
        this.changed = changed;
    }

    public Duration refreshEvery() {
        return lease.dividedBy(3);
    }

    /** Берёт или продлевает аренду. */
    public synchronized void refresh() {
        if (!allowed) {
            return;
        }
        try {
            long now = clock.millis();
            String holder = repository.claimAddonData(NAMESPACE, role, KEY, instance, now + lease.toMillis(), now);
            heldUntil = instance.equals(holder) ? now + lease.toMillis() : 0;
        } catch (RuntimeException databaseDown) {
            // Своя аренда действует до конца срока, чужую не забираем.
        }
        boolean now = leads();
        if (now != leading) {
            leading = now;
            changed.accept(now);
        }
    }

    public boolean leads() {
        return allowed && clock.millis() < heldUntil;
    }

    @Override
    public synchronized void close() {
        heldUntil = 0;
        try {
            repository.releaseAddonData(NAMESPACE, role, KEY, instance, clock.millis());
        } catch (RuntimeException databaseDown) {
            // Аренда погаснет сама.
        }
    }
}
