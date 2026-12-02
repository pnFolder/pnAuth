package ru.privatenull.pnauth.cluster.transport;

import ru.privatenull.pnauth.cluster.ClusterEvent;

import java.util.function.Consumer;

/**
 * Транспорт доставляет только события координации. Пароли, хеши, TOTP-секреты
 * и recovery-коды запрещено помещать в {@link ClusterEvent#attributes()}.
 */
public interface ClusterTransport extends AutoCloseable {
    void publish(ClusterEvent event);

    AutoCloseable subscribe(Consumer<ClusterEvent> listener);

    boolean healthy();

    @Override
    void close();
}
