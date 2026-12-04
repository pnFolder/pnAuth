package ru.privatenull.pnauth.display;

import java.time.Duration;
import java.util.List;

/**
 * Экран из текстов {@code screen.<название>}: кадры заголовка и подзаголовка крутятся независимо.
 * Одна строка — неподвижный текст.
 */
public record Screen(List<String> title, List<String> subtitle, Duration speed, Duration subtitleSpeed) {
    public boolean empty() {
        return title.stream().allMatch(String::isBlank) && subtitle.stream().allMatch(String::isBlank);
    }

    public boolean animated() {
        return title.size() > 1 || subtitle.size() > 1;
    }

    public String titleAt(Duration elapsed) {
        return at(title, speed, elapsed);
    }

    public String subtitleAt(Duration elapsed) {
        return at(subtitle, subtitleSpeed, elapsed);
    }

    /** Как часто проверять, не пора ли сменить кадр. */
    Duration step() {
        if (title.size() < 2) {
            return subtitleSpeed;
        }
        return subtitle.size() < 2 || speed.compareTo(subtitleSpeed) < 0 ? speed : subtitleSpeed;
    }

    private static String at(List<String> frames, Duration speed, Duration elapsed) {
        return frames.isEmpty() ? "" : frames.get((int) (elapsed.toMillis() / speed.toMillis() % frames.size()));
    }

    /** Скорость в тиках; пусто или не число — {@code fallback}. */
    public static Duration ticks(Object value, Duration fallback) {
        try {
            return Duration.ofMillis(Math.max(1, Integer.parseInt(String.valueOf(value).trim())) * 50L);
        } catch (NumberFormatException error) {
            return fallback;
        }
    }
}
