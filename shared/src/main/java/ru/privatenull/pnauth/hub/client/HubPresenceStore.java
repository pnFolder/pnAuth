package ru.privatenull.pnauth.hub.client;

import ru.privatenull.pnauth.flow.PresenceStore;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Отметки «ник занят» в Hub. Hub не ответил за 3 секунды — это ошибка: игрока на входе не пускают. */
public final class HubPresenceStore implements PresenceStore {
    private final HubApiClient client;

    public HubPresenceStore(HubApiClient client) {
        this.client = client;
    }

    @Override
    public Optional<String> find(String namespace, String owner, String key, long now) {
        return await(client.addonEntries(namespace, owner).thenApply(entries -> Optional.ofNullable(entries.get(key))));
    }

    @Override
    public Map<String, String> entries(String namespace, String owner, long now) {
        return await(client.addonEntries(namespace, owner));
    }

    @Override
    public String claim(String namespace, String owner, String key, String value, long expiresAt, long now) {
        // Срок передаётся длительностью: часы прокси и Hub могут расходиться.
        return await(client.claim(Map.of("namespace", namespace, "owner", owner, "key", key, "value", value,
            "ttl", Long.toString(expiresAt - now))));
    }

    @Override
    public void release(String namespace, String owner, String key, String value, long now) {
        await(client.release(Map.of("namespace", namespace, "owner", owner, "key", key, "value", value)));
    }

    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.get(3, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        } catch (ExecutionException | TimeoutException failure) {
            throw new IllegalStateException("pnAuth Hub is unavailable", failure);
        }
    }
}
