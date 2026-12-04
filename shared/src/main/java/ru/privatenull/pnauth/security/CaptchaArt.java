package ru.privatenull.pnauth.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Рисует цифры и знаки капчи построчно. Пробел — пусто, {@code .} и {@code ,} — шум, остальное — штрихи.
 * Каждый знак случайно смещается по высоте, в пустых местах появляется шум.
 */
final class CaptchaArt {
    /** Семь сегментов в три строки: основа шрифта lines. */
    private static final String[][] SEGMENTS = {
        {" _ ", "| |", "|_|"},
        {"   ", "  |", "  |"},
        {" _ ", " _|", "|_ "},
        {" _ ", " _|", " _|"},
        {"   ", "|_|", "  |"},
        {" _ ", "|_ ", " _|"},
        {" _ ", "|_ ", "|_|"},
        {" _ ", "  |", "  |"},
        {" _ ", "|_|", "|_|"},
        {" _ ", "|_|", " _|"},
    };
    private static final String[][] GRID = {
        {"###", "# #", "# #", "# #", "###"},
        {" # ", "## ", " # ", " # ", "###"},
        {"###", "  #", "###", "#  ", "###"},
        {"###", "  #", "###", "  #", "###"},
        {"# #", "# #", "###", "  #", "  #"},
        {"###", "#  ", "###", "  #", "###"},
        {"###", "#  ", "###", "# #", "###"},
        {"###", "  #", "  #", "  #", "  #"},
        {"###", "# #", "###", "# #", "###"},
        {"###", "# #", "###", "  #", "###"},
    };
    private CaptchaArt() {
    }

    /** @param text цифры, {@code +}, {@code -} и пробелы */
    static List<String> draw(String text, String style, Random random) {
        boolean grid = "dots".equals(style) || "blocks".equals(style);
        int height = grid ? 5 : 3;
        List<StringBuilder> rows = new ArrayList<>();
        for (int row = 0; row <= height; row++) {
            rows.add(new StringBuilder());
        }
        for (char symbol : text.toCharArray()) {
            String[] glyph = glyph(symbol, style, grid);
            int shift = random.nextInt(2);
            for (int row = 0; row <= height; row++) {
                int source = row - shift;
                String part = source >= 0 && source < height ? glyph[source] : " ".repeat(glyph[0].length());
                rows.get(row).append(part).append(' ');
            }
        }
        List<String> result = new ArrayList<>(rows.size());
        for (StringBuilder line : rows) {
            if (!"blocks".equals(style)) {
                for (int i = 0; i < line.length(); i++) {
                    if (line.charAt(i) == ' ' && random.nextInt(14) == 0) {
                        line.setCharAt(i, random.nextBoolean() ? '.' : ',');
                    }
                }
            }
            result.add(line.toString());
        }
        return result;
    }

    private static String[] glyph(char symbol, String style, boolean grid) {
        if (symbol == ' ') {
            return grid ? new String[]{" ", " ", " ", " ", " "} : new String[]{" ", " ", " "};
        }
        if (symbol == '+') {
            return grid ? new String[]{"   ", " # ", "###", " # ", "   "} : new String[]{"   ", "_|_", " | "};
        }
        if (symbol == '-') {
            return grid ? new String[]{"   ", "   ", "###", "   ", "   "} : new String[]{"   ", "___", "   "};
        }
        String[] base = (grid ? GRID : SEGMENTS)[symbol - '0'];
        String[] result = new String[base.length];
        for (int row = 0; row < base.length; row++) {
            result[row] = switch (style) {
                case "dots" -> base[row].replace('#', 'o');
                default -> base[row];
            };
        }
        return result;
    }
}
