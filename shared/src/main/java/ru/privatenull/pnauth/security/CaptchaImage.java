package ru.privatenull.pnauth.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Картинка капчи для игровой карты: 128×128 байт палитры карты. Знаки рисуются толстым «пером» по линиям,
 * с обводкой, поэтому читаются легко. Боту мешают случайные тема, наклон, дрожание точек, волна и линия
 * поверх знаков: каждый раз форма одного и того же знака немного другая.
 */
public final class CaptchaImage {
    public static final int SIZE = 128;
    public static final List<String> EFFECTS = List.of("rotate", "wave", "lines", "dots", "blobs", "colors");

    /** Знаки и их линии: точки «xy» на сетке 5×7, пробел отделяет цифры, запятая — новую линию. */
    private static final String SYMBOLS = "0123456789ABCDEFHKLMNPRTXYZ+-";
    private static final String[] STROKES = {
        "10 30 41 45 36 16 05 01 10", "11 20 26,16 36", "01 10 30 41 42 06 46",
        "01 10 30 41 42 33 44 45 36 16 05,33 13", "30 04 44,30 36", "40 00 02 32 43 45 36 16 05",
        "40 20 02 05 16 36 45 44 33 03", "00 40 16", "10 30 41 42 33 13 02 01 10,13 04 05 16 36 45 44 33",
        "43 13 02 01 10 30 41 44 26 06", "06 20 46,14 34", "00 06 36 45 44 33 03,33 42 41 30 00",
        "41 30 10 01 05 16 36 45", "00 20 42 44 26 06 00", "40 00 06 46,03 33", "40 00 06,03 33",
        "00 06,40 46,03 43", "00 06,40 03 46", "00 06 46", "06 00 23 40 46", "06 00 46 40",
        "06 00 30 41 42 33 03", "06 00 30 41 42 33 03,23 46", "00 40,20 26", "00 46,40 06",
        "00 23 40,23 26", "00 40 06 46", "21 25,03 43", "03 43"
    };

    /** Номера цветов палитры карты: фон, узор, обводка, затем цвета знаков. */
    private static final int[][] THEMES = {
        {29, 21, 11, 8, 18, 19, 17, 15, 20},
        {25, 12, 29, 8, 18, 19, 15, 20},
        {2, 14, 8, 29, 25, 28, 27, 24},
        {8, 22, 14, 25, 28, 24, 27, 29}
    };

    private CaptchaImage() {
    }

    public static boolean supports(char symbol) {
        return SYMBOLS.indexOf(symbol) >= 0;
    }

    public static byte[] draw(String text, List<String> effects, boolean randomEffects, Random random) {
        List<String> active = new ArrayList<>(effects);
        if (randomEffects && active.size() > 3) {
            Collections.shuffle(active, random);
            active = active.subList(0, 3 + random.nextInt(active.size() - 2));
        }
        int[] theme = THEMES[random.nextInt(THEMES.length)];
        byte[] pixels = new byte[SIZE * SIZE];
        Arrays.fill(pixels, color(theme[0]));
        byte pattern = color(theme[1]);
        if (active.contains("blobs")) {
            for (int i = 0; i < 9; i++) {
                disc(pixels, random.nextInt(SIZE), random.nextInt(SIZE), 4 + random.nextInt(9), pattern);
            }
        }

        byte[] layer = new byte[SIZE * SIZE];
        byte ink = color(theme[3 + random.nextInt(theme.length - 3)]);
        double cell = (SIZE - 10.0) / text.length();
        double baseline = 54 + random.nextInt(21);
        int previous = -1;
        for (int i = 0; i < text.length(); i++) {
            int glyph = SYMBOLS.indexOf(text.charAt(i));
            if (glyph < 0) {
                continue;
            }
            byte own = ink;
            if (active.contains("colors")) {
                int next;
                do {
                    next = 3 + random.nextInt(theme.length - 3);
                } while (next == previous);
                previous = next;
                own = color(theme[next]);
            }
            double width = Math.min(24, cell * 0.66) * (0.92 + random.nextDouble() * 0.16);
            double height = Math.min(52, width * 2.1) * (0.9 + random.nextDouble() * 0.2);
            double angle = active.contains("rotate") ? (random.nextDouble() - 0.5) * 0.45 : 0;
            double centerX = 5 + cell * (i + 0.5);
            double centerY = baseline + (random.nextDouble() - 0.5) * 16;
            glyph(layer, STROKES[glyph], centerX, centerY, width, height, angle, Math.min(3.1, cell / 9), own, random);
        }

        // Лёгкая волна по вертикали: читать не мешает, а сравнить с шаблоном уже нельзя.
        double amplitude = active.contains("wave") ? 1.5 + random.nextDouble() * 2 : 0;
        double period = 13 + random.nextDouble() * 9;
        double phase = random.nextDouble() * 6.3;
        byte[] waved = new byte[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int from = (int) Math.round(y + amplitude * Math.sin(x / period + phase));
                if (from >= 0 && from < SIZE) {
                    waved[y * SIZE + x] = layer[from * SIZE + x];
                }
            }
        }

        // Сначала обводка вокруг всех знаков, потом сами знаки: контраст на любом фоне.
        byte outline = color(theme[2]);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (waved[y * SIZE + x] != 0) {
                    disc(pixels, x, y, 1, outline);
                }
            }
        }
        for (int i = 0; i < waved.length; i++) {
            if (waved[i] != 0) {
                pixels[i] = waved[i];
            }
        }

        if (active.contains("dots")) {
            for (int i = 0; i < 90; i++) {
                set(pixels, random.nextInt(SIZE), random.nextInt(SIZE), color(theme[3 + random.nextInt(theme.length - 3)]));
            }
        }
        if (active.contains("lines")) {
            // Тонкая дуга цветом знака: человек видит, что она тоньше, а по цвету её не отфильтровать.
            byte line = active.contains("colors") ? color(theme[3 + random.nextInt(theme.length - 3)]) : ink;
            double y = baseline + (random.nextDouble() - 0.5) * 22;
            double swing = 5 + random.nextDouble() * 8;
            double length = 17 + random.nextDouble() * 14;
            double shift = random.nextDouble() * 6.3;
            for (int x = 3; x < SIZE - 3; x++) {
                int at = (int) Math.round(y + swing * Math.sin(x / length + shift));
                set(pixels, x, at, line);
                set(pixels, x, at + 1, line);
            }
        }
        for (int i = 2; i < SIZE - 2; i++) {
            set(pixels, i, 2, pattern);
            set(pixels, i, SIZE - 3, pattern);
            set(pixels, 2, i, pattern);
            set(pixels, SIZE - 3, i, pattern);
        }
        return pixels;
    }

    private static void glyph(byte[] layer, String strokes, double centerX, double centerY, double width,
                              double height, double angle, double radius, byte color, Random random) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        for (String stroke : strokes.split(",")) {
            double lastX = 0;
            double lastY = 0;
            boolean started = false;
            for (String point : stroke.split(" ")) {
                double dx = ((point.charAt(0) - '0') / 4.0 - 0.5) * width + (random.nextDouble() - 0.5) * 1.6;
                double dy = ((point.charAt(1) - '0') / 6.0 - 0.5) * height + (random.nextDouble() - 0.5) * 1.6;
                double x = centerX + dx * cos - dy * sin;
                double y = centerY + dx * sin + dy * cos;
                if (started) {
                    int steps = (int) Math.ceil(Math.hypot(x - lastX, y - lastY) * 2) + 1;
                    for (int step = 0; step <= steps; step++) {
                        dot(layer, lastX + (x - lastX) * step / steps, lastY + (y - lastY) * step / steps, radius, color);
                    }
                }
                lastX = x;
                lastY = y;
                started = true;
            }
        }
    }

    private static void dot(byte[] layer, double centerX, double centerY, double radius, byte color) {
        for (int y = (int) (centerY - radius); y <= centerY + radius + 1; y++) {
            for (int x = (int) (centerX - radius); x <= centerX + radius + 1; x++) {
                if ((x - centerX) * (x - centerX) + (y - centerY) * (y - centerY) <= radius * radius) {
                    set(layer, x, y, color);
                }
            }
        }
    }

    private static void disc(byte[] pixels, int centerX, int centerY, int radius, byte color) {
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + y * y <= radius * radius) {
                    set(pixels, centerX + x, centerY + y, color);
                }
            }
        }
    }

    private static void set(byte[] pixels, int x, int y, byte color) {
        if (x >= 0 && x < SIZE && y >= 0 && y < SIZE) {
            pixels[y * SIZE + x] = color;
        }
    }

    private static byte color(int base) {
        return (byte) (base * 4 + 2);
    }
}
