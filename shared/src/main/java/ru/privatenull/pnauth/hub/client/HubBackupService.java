package ru.privatenull.pnauth.hub.client;

import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.AuthRepository;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** {@code /pnauth backup} в режиме HUB: копии базы Hub, файлы лежат у Hub. */
public final class HubBackupService extends AuthBackupService {
    private final HubApiClient client;

    public HubBackupService(HubApiClient client, AuthRepository unused, Executor executor) {
        super(unused, Path.of("hub-backups"), Clock.systemUTC(), executor);
        this.client = client;
    }

    @Override
    public CompletableFuture<Backup> create() {
        return client.backup("create", "").thenApply(result -> backup((Map<?, ?>) result.get("backup")));
    }

    @Override
    public CompletableFuture<List<Backup>> list() {
        return client.backup("list", "").thenApply(result -> ((List<?>) result.get("backups")).stream()
            .map(entry -> backup((Map<?, ?>) entry)).toList());
    }

    @Override
    public CompletableFuture<Restored> restore(String name) {
        return client.backup("restore", name).thenApply(result -> {
            if (!"SUCCESS".equals(result.get("status"))) {
                throw new IllegalArgumentException("Нет такой копии: " + name);
            }
            return new Restored(number(result.get("accounts")), number(result.get("skipped")),
                number(result.get("addonRows")));
        });
    }

    private static Backup backup(Map<?, ?> value) {
        return new Backup((String) value.get("name"), Instant.ofEpochMilli(((Number) value.get("createdAt")).longValue()),
            ((Number) value.get("size")).longValue(), number(value.get("accounts")));
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }
}
