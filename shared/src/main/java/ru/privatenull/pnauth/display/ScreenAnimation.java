package ru.privatenull.pnauth.display;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Крутит кадры экрана. У игрока одна анимация: новый экран останавливает прежнюю. */
public final class ScreenAnimation {
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "pnauth-screens");
        thread.setDaemon(true);
        return thread;
    });
    private static final Map<UUID, ScheduledFuture<?>> PLAYING = new ConcurrentHashMap<>();

    private ScreenAnimation() {
    }

    @FunctionalInterface
    public interface Frames {
        /** @param left сколько экрану осталось; {@code null} — пока не остановят */
        void show(String title, String subtitle, Duration left);
    }

    /**
     * Первый кадр показывает вызывающий, здесь только смена кадров.
     *
     * @param length сколько крутить; {@code null} — пока не вызовут остановку
     * @return остановка этой анимации
     */
    public static Runnable play(UUID player, Screen screen, Duration length, Frames sink) {
        stop(player);
        if (!screen.animated()) {
            return () -> {
            };
        }
        long step = screen.step().toMillis();
        long[] elapsed = {0};
        String[] shown = {screen.titleAt(Duration.ZERO), screen.subtitleAt(Duration.ZERO)};
        ScheduledFuture<?>[] self = new ScheduledFuture<?>[1];
        synchronized (self) {
            self[0] = TIMER.scheduleAtFixedRate(() -> {
                synchronized (self) {
                    elapsed[0] += step;
                    Duration now = Duration.ofMillis(elapsed[0]);
                    if (length != null && now.compareTo(length) >= 0) {
                        self[0].cancel(false);
                        PLAYING.remove(player, self[0]);
                        return;
                    }
                    String title = screen.titleAt(now);
                    String subtitle = screen.subtitleAt(now);
                    if (title.equals(shown[0]) && subtitle.equals(shown[1])) {
                        return;
                    }
                    shown[0] = title;
                    shown[1] = subtitle;
                    try {
                        sink.show(title, subtitle, length == null ? null : length.minus(now));
                    } catch (RuntimeException gone) {
                        // Игрок вышел или кадр с ошибкой разметки: анимацию больше не крутим.
                        self[0].cancel(false);
                        PLAYING.remove(player, self[0]);
                    }
                }
            }, step, step, TimeUnit.MILLISECONDS);
            PLAYING.put(player, self[0]);
        }
        ScheduledFuture<?> started = self[0];
        return () -> {
            started.cancel(false);
            PLAYING.remove(player, started);
        };
    }

    public static void stop(UUID player) {
        ScheduledFuture<?> previous = PLAYING.remove(player);
        if (previous != null) {
            previous.cancel(false);
        }
    }
}
