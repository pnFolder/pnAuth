package ru.privatenull.pnauth.service.core;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;
import ru.privatenull.pnauth.security.SharedLimits;

public class AuthAttempts {
    private record State(int failures, long expiresAt, boolean locked, String ip) {
    }

    private final int limit;
    private final Duration lockout;
    private final Clock clock;
    private final ConcurrentHashMap<UUID, State> states = new ConcurrentHashMap<>();
    /** Блокировки, записанные в общее хранилище: пропали оттуда — значит, их сняли. */
    private final Set<UUID> published = ConcurrentHashMap.newKeySet();
    private SharedLimits shared;
    private String kind;

    public AuthAttempts(int limit, Duration lockout, Clock clock) {
        this.limit = limit;
        this.lockout = lockout;
        this.clock = clock;
    }

    /** Делает счёт общим для всех прокси. */
    public AuthAttempts share(SharedLimits limits, String name) {
        this.shared = limits;
        this.kind = name;
        return this;
    }

    private void forgetIfReleased(UUID id) {
        if (shared != null && published.contains(id) && shared.released(kind, id.toString())) {
            published.remove(id);
            states.remove(id);
        }
    }

    public boolean isLocked(UUID id) {
        forgetIfReleased(id);
        return lockedHere(id) || (shared != null && shared.seconds(kind, id.toString()) > 0);
    }

    private boolean lockedHere(UUID id) {
        State state = states.get(id);
        if (state == null) {
            return false;
        }
        if (state.expiresAt() > clock.millis()) {
            return state.locked();
        }
        states.remove(id, state);
        return false;
    }

    /** Сколько секунд ещё заблокирован вход; 0, если не заблокирован. */
    public long lockedSeconds(UUID id) {
        forgetIfReleased(id);
        State state = states.get(id);
        long left = state != null && state.locked() ? state.expiresAt() - clock.millis() : 0;
        long here = left > 0 ? (left + 999) / 1000 : 0;
        return shared == null ? here : Math.max(here, shared.seconds(kind, id.toString()));
    }

    public boolean fail(UUID id) {
        return fail(id, null);
    }

    /** Засчитывает ошибку; {@code ip} — откуда, чтобы не пускать на сервер только того, кто подбирал. */
    public boolean fail(UUID id, String ip) {
        long now = clock.millis();
        State updated = states.compute(id, (ignored, previous) -> {
            int failures = (previous == null || previous.expiresAt() <= now) ? 1 : previous.failures() + 1;
            return new State(failures, now + lockout.toMillis(), failures >= limit, ip);
        });
        boolean locked = updated.locked();
        if (shared != null && (shared.strike(kind, id.toString(), lockout) >= limit || locked)) {
            if (shared.hold(kind, id.toString(), now + lockout.toMillis(), ip)) {
                published.add(id);
            }
            return true;
        }
        return locked;
    }

    /** Сколько секунд ещё заблокирован вход с этого IP; 0 — можно. Блокировка с другого IP не мешает. */
    public long lockedSecondsFrom(UUID id, String ip) {
        forgetIfReleased(id);
        State state = states.get(id);
        if (ip == null) {
            return 0;
        }
        long here = state != null && ip.equals(state.ip()) ? lockedSeconds(id) : 0;
        return shared == null ? here : Math.max(here, shared.seconds(kind, id.toString(), ip));
    }

    /** Забывает только память этого прокси: выход игрока не должен снимать общую блокировку. */
    public void remove(UUID id) {
        states.remove(id);
    }

    /** Верный пароль или снятие администратором: счёт обнуляется во всей сети. */
    public void reset(UUID id) {
        states.remove(id);
        if (shared != null) {
            shared.release(kind, id.toString());
        }
    }

    public void clear() {
        states.clear();
    }

    public void prune() {
        long now = clock.millis();
        states.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
    }
}
