package ru.privatenull.pnauth.security;

import ru.privatenull.pnauth.config.settings.RejoinSettings;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Задержка перезахода: ник, который только что вышел, не может сразу зайти снова.
 * Помнит, вошёл ли игрок в аккаунт за это подключение: от этого зависит, какая задержка ставится.
 */
public final class RejoinDelays {
    private record Visit(String name, String ip, boolean authenticated) {
    }

    private final Clock clock;
    private final Map<UUID, Visit> visits = new ConcurrentHashMap<>();
    private final Map<String, Long> holds = new ConcurrentHashMap<>();

    private SharedLimits shared;

    /** Делает задержки общими: вышел с одного прокси — подождёт и на другом. */
    public RejoinDelays share(SharedLimits limits) {
        this.shared = limits;
        return this;
    }

    public RejoinDelays(Clock clock) {
        this.clock = clock;
    }

    public void joined(UUID uniqueId, String username, String ip) {
        if (uniqueId != null && username != null && !username.isBlank()) {
            visits.put(uniqueId, new Visit(key(username), ip, false));
        }
    }

    public void authenticated(UUID uniqueId) {
        if (uniqueId != null) {
            visits.computeIfPresent(uniqueId, (id, visit) -> new Visit(visit.name(), visit.ip(), true));
        }
    }

    /** Игрок вышел: ставит задержку его нику, если она включена и IP не в исключениях. */
    public void left(UUID uniqueId, RejoinSettings settings, Predicate<String> excludedIp) {
        Visit visit = uniqueId != null ? visits.remove(uniqueId) : null;
        if (visit == null || settings == null) {
            return;
        }
        Duration delay = visit.authenticated() ? settings.afterPlay() : settings.afterUnfinishedLogin();
        if (delay.isZero() || (visit.ip() != null && excludedIp.test(visit.ip()))) {
            return;
        }
        long until = holds.merge(visit.name(), clock.millis() + delay.toMillis(), Math::max);
        if (shared != null) {
            shared.hold("rejoin", visit.name(), until, null);
        }
    }

    /** Сколько секунд нику ждать до входа; 0, если можно сейчас. */
    public long remainingSeconds(String username) {
        if (username == null) {
            return 0;
        }
        String name = key(username);
        long network = shared == null ? 0 : shared.seconds("rejoin", name);
        Long until = holds.get(name);
        if (until == null) {
            return network;
        }
        long left = until - clock.millis();
        if (left <= 0) {
            holds.remove(name, until);
            return network;
        }
        return Math.max(network, (left + 999) / 1000);
    }

    /** Снимает задержку; true, если она была. */
    public boolean release(String username) {
        long left = remainingSeconds(username);
        if (username == null) {
            return false;
        }
        holds.remove(key(username));
        if (shared != null) {
            shared.release("rejoin", key(username));
        }
        return left > 0;
    }

    public void prune() {
        long now = clock.millis();
        holds.entrySet().removeIf(entry -> entry.getValue() <= now);
    }

    public void clear() {
        visits.clear();
        holds.clear();
    }

    private static String key(String username) {
        return username.toLowerCase(Locale.ROOT);
    }
}
