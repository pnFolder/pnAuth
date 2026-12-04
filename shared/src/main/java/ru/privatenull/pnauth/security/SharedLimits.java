package ru.privatenull.pnauth.security;

import ru.privatenull.pnauth.storage.AuthRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import ru.privatenull.pnauth.security.authority.AddonDataAuthority;

/**
 * Блокировки, общие для всех прокси с одной базой. Память прокси остаётся: она работает, даже когда база
 * недоступна, а общая запись только добавляет строгости.
 *
 * <p>Каждая ошибка — отдельная строка со своим сроком, поэтому два прокси не затирают счёт друг друга.
 */
public final class SharedLimits {
    private static final String PREFIX = "pnauth-limit-";

    /** Где лежат записи: общая база или Hub. */
    private interface Store {
        void put(String namespace, String owner, String key, String value, long expiresAt, long now);

        Map<String, String> entries(String namespace, String owner, long now);

        String get(String namespace, String owner, String key, long now);

        void delete(String namespace, String owner, String key);
    }

    private final Clock clock;
    private volatile Store store;

    public SharedLimits(AuthRepository repository, Clock clock) {
        this.clock = clock;
        this.store = new Store() {
            @Override
            public void put(String namespace, String owner, String key, String value, long expiresAt, long now) {
                repository.putAddonData(namespace, owner, key, value, expiresAt, now);
            }

            @Override
            public Map<String, String> entries(String namespace, String owner, long now) {
                return repository.findAddonEntries(namespace, owner, now);
            }

            @Override
            public String get(String namespace, String owner, String key, long now) {
                return repository.findAddonData(namespace, owner, key, now).orElse(null);
            }

            @Override
            public void delete(String namespace, String owner, String key) {
                repository.deleteAddonData(namespace, owner, key);
            }
        };
    }

    /**
     * Режим HUB: всё хранится в Hub. Запросы ждут не дольше трёх секунд; не ответил — действуют только
     * блокировки из памяти этого прокси.
     */
    public void use(AddonDataAuthority hub) {
        this.store = new Store() {
            @Override
            public void put(String namespace, String owner, String key, String value, long expiresAt, long now) {
                await(hub.put(namespace, owner, key, value, Duration.ofMillis(Math.max(1, expiresAt - now))));
            }

            @Override
            public Map<String, String> entries(String namespace, String owner, long now) {
                return await(hub.entries(namespace, owner));
            }

            @Override
            public String get(String namespace, String owner, String key, long now) {
                return await(hub.get(namespace, owner, key)).orElse(null);
            }

            @Override
            public void delete(String namespace, String owner, String key) {
                await(hub.delete(namespace, owner, key));
            }
        };
    }

    private static <T> T await(CompletionStage<T> stage) {
        try {
            return stage.toCompletableFuture().get(3, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        } catch (ExecutionException | TimeoutException failure) {
            throw new IllegalStateException(failure);
        }
    }

    /** Добавляет ошибку и возвращает, сколько их сейчас у всей сети; 0, если база недоступна. */
    public int strike(String kind, String subject, Duration keep) {
        try {
            long now = clock.millis();
            store.put(PREFIX + kind + "-count", subject, UUID.randomUUID().toString(), "1",
                now + keep.toMillis(), now);
            return store.entries(PREFIX + kind + "-count", subject, now).size();
        } catch (RuntimeException databaseDown) {
            return 0;
        }
    }

    /** Блокирует до {@code until}; {@code note} — например, IP, с которого подбирали. */
    public boolean hold(String kind, String subject, long until, String note) {
        try {
            long now = clock.millis();
            store.put(PREFIX + kind, subject, "hold", until + "|" + (note == null ? "" : note),
                until, now);
            // Читаем обратно: снятой считаем только ту блокировку, что действительно сохранилась.
            return !released(kind, subject);
        } catch (RuntimeException databaseDown) {
            // Остаётся блокировка в памяти.
            return false;
        }
    }

    /** {@code true} — общее хранилище ответило и блокировки там нет: её сняли. */
    public boolean released(String kind, String subject) {
        try {
            return store.get(PREFIX + kind, subject, "hold", clock.millis()) == null;
        } catch (RuntimeException databaseDown) {
            return false;
        }
    }

    /** Сколько секунд ещё держит блокировка; 0 — нет. */
    public long seconds(String kind, String subject) {
        return seconds(kind, subject, null);
    }

    /** То же, но только если блокировка записана с этой пометкой. */
    public long seconds(String kind, String subject, String note) {
        try {
            long now = clock.millis();
            String value = store.get(PREFIX + kind, subject, "hold", now);
            if (value == null) {
                return 0;
            }
            int split = value.indexOf('|');
            if (note != null && !note.equals(value.substring(split + 1))) {
                return 0;
            }
            long left = Long.parseLong(value.substring(0, split)) - now;
            return left > 0 ? (left + 999) / 1000 : 0;
        } catch (RuntimeException databaseDown) {
            return 0;
        }
    }

    /** Снимает блокировку и счёт ошибок. */
    public void release(String kind, String subject) {
        try {
            store.delete(PREFIX + kind, subject, "hold");
            long now = clock.millis();
            for (String key : store.entries(PREFIX + kind + "-count", subject, now).keySet()) {
                store.delete(PREFIX + kind + "-count", subject, key);
            }
        } catch (RuntimeException databaseDown) {
            // Погаснет само по сроку.
        }
    }
}
