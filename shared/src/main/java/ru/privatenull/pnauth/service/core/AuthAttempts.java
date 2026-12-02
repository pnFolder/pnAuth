package ru.privatenull.pnauth.service.core;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AuthAttempts {
    private record State(int failures, long expiresAt, boolean locked) {
    }

    private final int limit;
    private final Duration lockout;
    private final Clock clock;
    private final ConcurrentHashMap<UUID, State> states = new ConcurrentHashMap<>();

    public AuthAttempts(int limit, Duration lockout, Clock clock) {
        this.limit = limit;
        this.lockout = lockout;
        this.clock = clock;
    }

    public boolean isLocked(UUID id) {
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

    public boolean fail(UUID id) {
        long now = clock.millis();
        State updated = states.compute(id, (ignored, previous) -> {
            int failures = (previous == null || previous.expiresAt() <= now) ? 1 : previous.failures() + 1;
            return new State(failures, now + lockout.toMillis(), failures >= limit);
        });
        return updated.locked();
    }

    public void remove(UUID id) {
        states.remove(id);
    }

    public void clear() {
        states.clear();
    }

    public void prune() {
        long now = clock.millis();
        states.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
    }
}
