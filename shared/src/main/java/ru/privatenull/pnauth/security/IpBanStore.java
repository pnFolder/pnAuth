package ru.privatenull.pnauth.security;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;

public class IpBanStore {
    private final Clock clock;
    private final Map<String, Long> bans = new ConcurrentHashMap<>();

    private SharedLimits shared;
    private final Set<String> published = ConcurrentHashMap.newKeySet();

    /** Делает баны общими для всех прокси. */
    public IpBanStore share(SharedLimits limits) {
        this.shared = limits;
        return this;
    }

    public IpBanStore() {
        this(Clock.systemUTC());
    }

    public IpBanStore(Clock clock) {
        this.clock = clock;
    }

    public void ban(String ip, Duration duration) {
        if (ip != null && !ip.isBlank()) {
            bans.put(ip, clock.millis() + duration.toMillis());
            if (shared != null) {
                if (shared.hold("ban", ip, clock.millis() + duration.toMillis(), null)) {
                    published.add(ip);
                }
            }
        }
    }

    public boolean isBanned(String ip) {
        if (ip == null) {
            return false;
        }
        forgetIfReleased(ip);
        if (shared != null && shared.seconds("ban", ip) > 0) {
            return true;
        }
        Long until = bans.get(ip);
        if (until == null) {
            return false;
        }
        if (until <= clock.millis()) {
            bans.remove(ip, until);
            return false;
        }
        return true;
    }

    /** Сколько секунд ещё действует бан; 0, если бана нет. */
    public long remainingSeconds(String ip) {
        forgetIfReleased(ip);
        Long until = ip != null ? bans.get(ip) : null;
        long left = until != null ? until - clock.millis() : 0;
        long here = left > 0 ? (left + 999) / 1000 : 0;
        return shared == null || ip == null ? here : Math.max(here, shared.seconds("ban", ip));
    }

    private void forgetIfReleased(String ip) {
        if (shared != null && ip != null && published.contains(ip) && shared.released("ban", ip)) {
            published.remove(ip);
            bans.remove(ip);
        }
    }

    public void unban(String ip) {
        if (ip != null) {
            bans.remove(ip);
            if (shared != null) {
                shared.release("ban", ip);
            }
        }
    }

    public void prune() {
        long now = clock.millis();
        bans.entrySet().removeIf(entry -> entry.getValue() <= now);
    }

    public void clear() {
        bans.clear();
    }
}
