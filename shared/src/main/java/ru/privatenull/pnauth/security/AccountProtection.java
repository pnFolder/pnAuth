package ru.privatenull.pnauth.security;

import ru.privatenull.pnauth.storage.AuthRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import ru.privatenull.pnauth.security.authority.AddonDataAuthority;

/**
 * Защита аккаунта, которой управляет сам игрок из бота: заморозка (никто не войдёт, даже с паролем),
 * запомненные места (с них вход не нужно подтверждать) и известные IP (о новом приходит сообщение).
 * Всё лежит в общей базе, поэтому действует на всех прокси.
 */
public final class AccountProtection {
    public static final String NAMESPACE = "pnauth-guard";
    public static final String FROZEN = "frozen";
    private static final String TRUSTED = "trust:";
    private static final String SEEN = "seen:";

    /** Настройки из {@code messengers/common.yml → protection}. */
    public record Settings(boolean freeze, boolean newPlaceNotice, Duration rememberPlace,
                           Duration rememberButton, Duration knownPlace) {
        public static final Settings DEFAULTS = new Settings(true, true, Duration.ofDays(30));

        public Settings(boolean freeze, boolean newPlaceNotice, Duration rememberPlace) {
            this(freeze, newPlaceNotice, rememberPlace, Duration.ofHours(1), Duration.ofDays(180));
        }

        public Settings {
            rememberButton = rememberButton == null || rememberButton.isNegative() ? Duration.ZERO : rememberButton;
            knownPlace = knownPlace == null || knownPlace.isNegative() || knownPlace.isZero()
                ? Duration.ofDays(180) : knownPlace;
            rememberPlace = rememberPlace == null || rememberPlace.isNegative() ? Duration.ZERO : rememberPlace;
        }
    }

    private final AuthRepository repository;
    private final Clock clock;
    private volatile Settings settings = Settings.DEFAULTS;

    /** Где лежат отметки: общая база или Hub. */
    private interface Store {
        Optional<String> findAddonData(String namespace, String owner, String key, long now);

        Map<String, String> findAddonEntries(String namespace, String owner, long now);

        void putAddonData(String namespace, String owner, String key, String value, Long expiresAt, long now);

        boolean deleteAddonData(String namespace, String owner, String key);
    }

    private volatile Store store;
    private volatile Consumer<UUID> sessionEnd = player -> {
    };

    /** Что ещё забыть при заморозке: сессию, которая лежит в Hub. */
    public void onFreeze(Consumer<UUID> action) {
        this.sessionEnd = action;
    }

    public AccountProtection(AuthRepository repository, Clock clock) {
        this.repository = repository;
        this.store = new Store() {
            @Override
            public Optional<String> findAddonData(String namespace, String owner, String key, long now) {
                return repository.findAddonData(namespace, owner, key, now);
            }

            @Override
            public Map<String, String> findAddonEntries(String namespace, String owner, long now) {
                return repository.findAddonEntries(namespace, owner, now);
            }

            @Override
            public void putAddonData(String namespace, String owner, String key, String value, Long expiresAt, long now) {
                repository.putAddonData(namespace, owner, key, value, expiresAt, now);
            }

            @Override
            public boolean deleteAddonData(String namespace, String owner, String key) {
                return repository.deleteAddonData(namespace, owner, key);
            }
        };
        this.clock = clock;
    }

    /** Режим HUB: заморозка и запомненные места общие с ботом, который работает в Hub. */
    public void use(AddonDataAuthority hub) {
        this.store = new Store() {
            @Override
            public Optional<String> findAddonData(String namespace, String owner, String key, long now) {
                return await(hub.get(namespace, owner, key));
            }

            @Override
            public Map<String, String> findAddonEntries(String namespace, String owner, long now) {
                return await(hub.entries(namespace, owner));
            }

            @Override
            public void putAddonData(String namespace, String owner, String key, String value, Long expiresAt, long now) {
                await(hub.put(namespace, owner, key, value,
                    expiresAt == null ? null : Duration.ofMillis(Math.max(1, expiresAt - now))));
            }

            @Override
            public boolean deleteAddonData(String namespace, String owner, String key) {
                return await(hub.delete(namespace, owner, key));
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
            throw new IllegalStateException("pnAuth Hub is unavailable", failure);
        }
    }

    public void settings(Settings value) {
        this.settings = value != null ? value : Settings.DEFAULTS;
    }

    public Settings settings() {
        return settings;
    }

    public boolean frozen(UUID player) {
        return player != null && store.findAddonData(NAMESPACE, player.toString(), FROZEN, clock.millis()).isPresent();
    }

    /** Замораживает: забывает запомненные места и вход по тому же IP. */
    public void freeze(UUID player) {
        long now = clock.millis();
        store.putAddonData(NAMESPACE, player.toString(), FROZEN, Long.toString(now), null, now);
        forgetPlaces(player);
        repository.updateLastIp(player, null);
        sessionEnd.accept(player);
    }

    public boolean unfreeze(UUID player) {
        return store.deleteAddonData(NAMESPACE, player.toString(), FROZEN);
    }

    public boolean trusted(UUID player, String ip) {
        return player != null && known(ip) && !settings.rememberPlace().isZero() && !frozen(player)
            && store.findAddonData(NAMESPACE, player.toString(), TRUSTED + ip, clock.millis()).isPresent();
    }

    /** С этого IP вход не подтверждается весь срок из настроек. */
    public boolean trust(UUID player, String ip) {
        Duration duration = settings.rememberPlace();
        if (!known(ip) || duration.isZero() || frozen(player)) {
            return false;
        }
        long now = clock.millis();
        store.putAddonData(NAMESPACE, player.toString(), TRUSTED + ip, "1", now + duration.toMillis(), now);
        return true;
    }

    public List<String> places(UUID player) {
        return store.findAddonEntries(NAMESPACE, player.toString(), clock.millis()).keySet().stream()
            .filter(key -> key.startsWith(TRUSTED)).map(key -> key.substring(TRUSTED.length())).sorted().toList();
    }

    public int forgetPlaces(UUID player) {
        List<String> places = places(player);
        places.forEach(ip -> store.deleteAddonData(NAMESPACE, player.toString(), TRUSTED + ip));
        return places.size();
    }

    /**
     * Отмечает вход с этого IP. {@code true} — место новое, а раньше входили из других.
     * Самый первый вход новым местом не считается.
     */
    public boolean arrivedFromNewPlace(UUID player, String ip) {
        if (!known(ip)) {
            return false;
        }
        long now = clock.millis();
        var seen = store.findAddonEntries(NAMESPACE, player.toString(), now).keySet().stream()
            .filter(key -> key.startsWith(SEEN)).toList();
        store.putAddonData(NAMESPACE, player.toString(), SEEN + ip, "1", now + settings.knownPlace().toMillis(), now);
        return !seen.isEmpty() && !seen.contains(SEEN + ip);
    }

    private static boolean known(String ip) {
        return ip != null && !ip.isBlank() && ip.length() <= 64;
    }
}
