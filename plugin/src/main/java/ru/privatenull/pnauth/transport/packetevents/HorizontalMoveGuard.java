package ru.privatenull.pnauth.transport.packetevents;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Потокобезопасный трекер горизонтального якоря (X/Z) на прокси.
 * <p>
 * Фиксирует горизонтальные координаты игрока до авторизации, но свободно
 * пропускает вертикальное движение по оси Y (прыжки, падение, полёт) и поворот камеры.
 */
final class HorizontalMoveGuard {
    static final double HORIZONTAL_EPSILON_SQ = 1.0e-8;
    static final long PULLBACK_RETRY_NANOS = 150_000_000L;
    private static final int MAX_PENDING_TELEPORTS = 16;
    private static final int SYNTHETIC_TELEPORT_BASE = -900_000_000;

    private final Map<UUID, PlayerState> states = new ConcurrentHashMap<>();
    private final AtomicInteger syntheticTeleports = new AtomicInteger(SYNTHETIC_TELEPORT_BASE);

    /**
     * Записывает авторитетную точку спавна/телепортации от бэкенд-сервера.
     */
    void recordServerTeleport(
        UUID playerId,
        double x,
        double y,
        double z,
        boolean relativeX,
        boolean relativeY,
        boolean relativeZ
    ) {
        if (playerId == null) {
            return;
        }
        PlayerState state = states.computeIfAbsent(playerId, ignored -> new PlayerState());
        synchronized (state) {
            double resolvedX = resolveCoordinate(state.anchored, state.anchorX, x, relativeX);
            double resolvedY = resolveCoordinate(state.anchored, state.lastY, y, relativeY);
            double resolvedZ = resolveCoordinate(state.anchored, state.anchorZ, z, relativeZ);
            if (!isFinite(resolvedX) || !isFinite(resolvedY) || !isFinite(resolvedZ)) {
                return;
            }
            state.anchorX = resolvedX;
            state.lastY = resolvedY;
            state.anchorZ = resolvedZ;
            state.anchored = true;
            state.lastPullbackNanos = 0L;
        }
    }

    /**
     * Обрабатывает клиентский пакет перемещения.
     * Всегда сохраняет актуальный Y и блокирует только смещение по X/Z за пределы допуска.
     */
    MoveDecision processClientMove(UUID playerId, double x, double y, double z, long nowNanos) {
        if (playerId == null || !isFinite(x) || !isFinite(y) || !isFinite(z)) {
            return MoveDecision.allow();
        }
        PlayerState state = states.computeIfAbsent(playerId, ignored -> new PlayerState());
        synchronized (state) {
            if (!state.anchored) {
                // Lazy-capture на случай /auth reload в момент, когда игрок уже заспавнен на сервере.
                state.anchorX = x;
                state.lastY = y;
                state.anchorZ = z;
                state.anchored = true;
                return MoveDecision.allow();
            }
            state.lastY = y;
            double dx = x - state.anchorX;
            double dz = z - state.anchorZ;
            if ((dx * dx + dz * dz) <= HORIZONTAL_EPSILON_SQ) {
                return MoveDecision.allow();
            }
            boolean sendPullback = state.pendingTeleports.isEmpty()
                || (nowNanos - state.lastPullbackNanos) >= PULLBACK_RETRY_NANOS;
            int teleportId = 0;
            if (sendPullback) {
                teleportId = nextSyntheticTeleportId();
                if (state.pendingTeleports.size() >= MAX_PENDING_TELEPORTS) {
                    state.pendingTeleports.pollFirst();
                }
                state.pendingTeleports.addLast(teleportId);
                state.lastPullbackNanos = nowNanos;
            }
            return new MoveDecision(true, sendPullback, state.anchorX, y, state.anchorZ, teleportId);
        }
    }

    /**
     * Проверяет, принадлежит ли teleportId синтетическому откату прокси.
     */
    boolean isSyntheticTeleport(UUID playerId, int teleportId) {
        if (playerId == null) {
            return false;
        }
        PlayerState state = states.get(playerId);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            return state.pendingTeleports.contains(teleportId);
        }
    }

    /**
     * Подтверждает синтетический телепорт от клиента и поглощает его,
     * чтобы бэкенд-сервер не получал посторонний TELEPORT_CONFIRM.
     */
    boolean consumeSyntheticTeleport(UUID playerId, int teleportId, boolean stillBlocking) {
        if (playerId == null) {
            return false;
        }
        PlayerState state = states.get(playerId);
        if (state == null) {
            return false;
        }
        boolean matched;
        boolean emptyAfter;
        synchronized (state) {
            matched = state.pendingTeleports.remove(teleportId);
            if (matched) {
                state.lastPullbackNanos = 0L;
            }
            emptyAfter = !stillBlocking && !state.anchored && state.pendingTeleports.isEmpty();
        }
        if (emptyAfter) {
            states.remove(playerId, state);
        }
        return matched;
    }

    /**
     * Отмечает завершение авторизации игрока: сразу снимает якорь и освобождает память,
     * когда все подтверждения отката в полёте дошли.
     */
    void onAuthenticated(UUID playerId) {
        if (playerId == null) {
            return;
        }
        PlayerState state = states.get(playerId);
        if (state == null) {
            return;
        }
        boolean empty;
        synchronized (state) {
            state.anchored = false;
            empty = state.pendingTeleports.isEmpty();
        }
        if (empty) {
            states.remove(playerId, state);
        }
    }

    /**
     * Сбрасывает якорь при переключении сервера или смене мира.
     */
    void reset(UUID playerId) {
        if (playerId == null) {
            return;
        }
        states.remove(playerId);
    }

    void clearAll() {
        states.clear();
    }

    int trackedCount() {
        return states.size();
    }

    private int nextSyntheticTeleportId() {
        return syntheticTeleports.updateAndGet(current ->
            current <= Integer.MIN_VALUE + 1024 ? SYNTHETIC_TELEPORT_BASE : current - 1
        );
    }

    private static double resolveCoordinate(boolean hasPrevious, double previous, double incoming, boolean relative) {
        if (!relative) {
            return incoming;
        }
        return hasPrevious ? previous + incoming : incoming;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    record MoveDecision(
        boolean clamped,
        boolean sendPullback,
        double x,
        double y,
        double z,
        int teleportId
    ) {
        static MoveDecision allow() {
            return new MoveDecision(false, false, 0.0, 0.0, 0.0, 0);
        }
    }

    private static final class PlayerState {
        double anchorX;
        double lastY;
        double anchorZ;
        boolean anchored;
        long lastPullbackNanos;
        final Deque<Integer> pendingTeleports = new ArrayDeque<>();
    }
}
