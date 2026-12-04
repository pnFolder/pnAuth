package ru.privatenull.pnauth.transport.packetevents;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HorizontalMoveGuardTest {
    @Test
    void allowsVerticalMovementWhileClampingHorizontalDisplacement() {
        HorizontalMoveGuard guard = new HorizontalMoveGuard();
        UUID playerId = UUID.randomUUID();
        long t0 = 1_000_000_000L;

        guard.recordServerTeleport(playerId, 10.5, 64.0, -3.5, false, false, false);

        // Чистое движение вверх/вниз по Y (прыжок и падение) не блокируется и не вызывает откат.
        HorizontalMoveGuard.MoveDecision jump = guard.processClientMove(playerId, 10.5, 64.42, -3.5, t0);
        assertFalse(jump.clamped());
        assertFalse(jump.sendPullback());

        HorizontalMoveGuard.MoveDecision fall = guard.processClientMove(playerId, 10.5, 63.25, -3.5, t0 + 10_000_000L);
        assertFalse(fall.clamped());
        assertFalse(fall.sendPullback());

        // Сдвиг по X/Z зажимается обратно в якорь, при этом актуальная высота Y сохраняется.
        HorizontalMoveGuard.MoveDecision strafe = guard.processClientMove(playerId, 11.15, 63.75, -2.9, t0 + 20_000_000L);
        assertTrue(strafe.clamped());
        assertTrue(strafe.sendPullback());
        assertEquals(10.5, strafe.x());
        assertEquals(63.75, strafe.y());
        assertEquals(-3.5, strafe.z());
        assertTrue(strafe.teleportId() < 0);
        assertTrue(guard.isSyntheticTeleport(playerId, strafe.teleportId()));
    }

    @Test
    void throttlesDuplicatePullbacksUntilConfirmedOrTimedOutAndSwallowsOnlySyntheticIds() {
        HorizontalMoveGuard guard = new HorizontalMoveGuard();
        UUID playerId = UUID.randomUUID();
        long t0 = 5_000_000_000L;

        guard.recordServerTeleport(playerId, 0.0, 70.0, 0.0, false, false, false);

        HorizontalMoveGuard.MoveDecision first = guard.processClientMove(playerId, 0.3, 70.0, 0.0, t0);
        assertTrue(first.clamped());
        assertTrue(first.sendPullback());

        // В пределах окна ожидания подтверждения координаты всё ещё зажимаются, но повторный телепорт не спамится.
        HorizontalMoveGuard.MoveDecision second = guard.processClientMove(playerId, 0.5, 70.2, 0.1, t0 + 20_000_000L);
        assertTrue(second.clamped());
        assertFalse(second.sendPullback());
        assertEquals(0.0, second.x());
        assertEquals(70.2, second.y());
        assertEquals(0.0, second.z());

        // Чужой teleportId бэкенда не поглощается.
        assertFalse(guard.consumeSyntheticTeleport(playerId, 42, true));

        // Подтверждение нашего отката поглощается и разрешает следующий откат при новой попытке шага.
        assertTrue(guard.consumeSyntheticTeleport(playerId, first.teleportId(), true));
        assertFalse(guard.isSyntheticTeleport(playerId, first.teleportId()));

        HorizontalMoveGuard.MoveDecision third = guard.processClientMove(playerId, 0.25, 70.5, 0.0, t0 + 40_000_000L);
        assertTrue(third.clamped());
        assertTrue(third.sendPullback());

        // После таймаута повторной отправки также допускается новый откат даже без подтверждения.
        HorizontalMoveGuard.MoveDecision retryAfterTimeout = guard.processClientMove(
            playerId,
            0.4,
            70.5,
            0.0,
            t0 + 40_000_000L + HorizontalMoveGuard.PULLBACK_RETRY_NANOS
        );
        assertTrue(retryAfterTimeout.clamped());
        assertTrue(retryAfterTimeout.sendPullback());
    }

    @Test
    void resolvesRelativeServerTeleportsResetsOnWorldChangeAndCleansUpAfterAuth() {
        HorizontalMoveGuard guard = new HorizontalMoveGuard();
        UUID playerId = UUID.randomUUID();
        long t0 = 10_000_000_000L;

        guard.recordServerTeleport(playerId, 100.0, 64.0, 200.0, false, false, false);
        guard.recordServerTeleport(playerId, 2.0, 1.5, -4.0, true, true, true);

        HorizontalMoveGuard.MoveDecision atRelativeAnchor = guard.processClientMove(playerId, 102.0, 66.0, 196.0, t0);
        assertFalse(atRelativeAnchor.clamped());

        HorizontalMoveGuard.MoveDecision pullback = guard.processClientMove(playerId, 102.5, 66.5, 196.0, t0 + 10_000_000L);
        assertTrue(pullback.sendPullback());
        assertEquals(102.0, pullback.x());
        assertEquals(196.0, pullback.z());

        // Если авторизация завершилась, пока подтверждение отката ещё летит, состояние хранится до consume и затем удаляется.
        guard.onAuthenticated(playerId);
        assertEquals(1, guard.trackedCount());
        assertTrue(guard.consumeSyntheticTeleport(playerId, pullback.teleportId(), false));
        assertEquals(0, guard.trackedCount());

        // Сброс при смене сервера/мира и ленивый захват текущей позиции при отсутствии серверного телепорта.
        guard.recordServerTeleport(playerId, 50.0, 80.0, 50.0, false, false, false);
        guard.reset(playerId);
        HorizontalMoveGuard.MoveDecision lazyCapture = guard.processClientMove(playerId, -12.0, 72.0, 34.0, t0);
        assertFalse(lazyCapture.clamped());
        HorizontalMoveGuard.MoveDecision lazyClamp = guard.processClientMove(playerId, -11.0, 73.0, 34.0, t0 + 10_000_000L);
        assertTrue(lazyClamp.clamped());
        assertEquals(-12.0, lazyClamp.x());
        assertEquals(73.0, lazyClamp.y());
        assertEquals(34.0, lazyClamp.z());
    }
}
