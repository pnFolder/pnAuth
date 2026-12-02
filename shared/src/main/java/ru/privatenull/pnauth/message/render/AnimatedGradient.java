package ru.privatenull.pnauth.message.render;

import ru.privatenull.pnauth.message.MessageFormat;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AnimatedGradient {
    private AnimatedGradient() {
    }

    public static String frame(String text, MessageFormat format, List<String> colors, int step, int width) {
        if (text.isEmpty() || colors.isEmpty()) {
            return MessageRenderers.forFormat(format).render(text);
        }
        int textLength = text.length();
        int numColors = colors.size();
        List<Color> parsedColors = new ArrayList<>(numColors);
        for (String color : colors) {
            parsedColors.add(parseColor(color));
        }

        StringBuilder builder = new StringBuilder();
        if (format == MessageFormat.JSON) {
            builder.append("[");
        }

        int effectiveWidth = Math.max(width, 1);
        for (int i = 0; i < textLength; i++) {
            float progress = (float) ((i + step) % effectiveWidth) / effectiveWidth;
            float scaled = progress * (numColors - 1);
            int index = clamp((int) scaled, 0, numColors - 2);
            float factor = scaled - index;
            String hexColor = interpolateHex(parsedColors.get(index), parsedColors.get(index + 1), factor);
            char ch = text.charAt(i);

            switch (format) {
                case LEGACY -> {
                    builder.append("&x");
                    String hexDigits = hexColor.substring(1);
                    for (int j = 0; j < hexDigits.length(); j++) {
                        builder.append('&').append(hexDigits.charAt(j));
                    }
                    builder.append(ch);
                }
                case MINI_MESSAGE -> builder.append("<").append(hexColor).append(">").append(ch).append("</").append(hexColor).append(">");
                case JSON -> {
                    if (i > 0) {
                        builder.append(",");
                    }
                    builder.append("{\"text\":\"").append(ch).append("\",\"color\":\"").append(hexColor).append("\"}");
                }
                case PLAIN -> builder.append(ch);
            }
        }
        if (format == MessageFormat.JSON) {
            builder.append("]");
        }
        return builder.toString();
    }

    private static Color parseColor(String hex) {
        String c = hex.startsWith("#") ? hex.substring(1) : hex;
        int r = Integer.parseInt(c.substring(0, 2), 16);
        int g = Integer.parseInt(c.substring(2, 4), 16);
        int b = Integer.parseInt(c.substring(4, 6), 16);
        return new Color(r, g, b);
    }

    private static String interpolateHex(Color c1, Color c2, float factor) {
        int r = clamp((int) (c1.getRed() + (c2.getRed() - c1.getRed()) * factor), 0, 255);
        int g = clamp((int) (c1.getGreen() + (c2.getGreen() - c1.getGreen()) * factor), 0, 255);
        int b = clamp((int) (c1.getBlue() + (c2.getBlue() - c1.getBlue()) * factor), 0, 255);
        return String.format(Locale.ROOT, "#%02x%02x%02x", r, g, b);
    }

    private static int clamp(int value, int min, int max) {
        if (min > max) {
            throw new IllegalArgumentException("Cannot coerce value to an empty range: maximum " + max + " is less than minimum " + min + ".");
        }
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }
}
