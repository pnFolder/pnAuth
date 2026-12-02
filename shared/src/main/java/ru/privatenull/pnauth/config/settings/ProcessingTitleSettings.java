package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

/** Visual settings for the title displayed while a password operation is running. */
public record ProcessingTitleSettings(boolean enabled, Animation animation, Timings timings) {
    public ProcessingTitleSettings(boolean enabled) {
        this(enabled, Animation.defaults(), Timings.defaults());
    }

    public ProcessingTitleSettings(boolean enabled, Animation animation) {
        this(enabled, animation, Timings.defaults());
    }

    public record Animation(Type type, List<String> colors, int frameCount, List<String> frames) {
        private static final Pattern COLOR_PATTERN = Pattern.compile("#[0-9a-fA-F]{6}");
        private static final List<String> DEFAULT_COLORS = List.of(
            "#7c3aed",
            "#a855f7",
            "#6366f1",
            "#38bdf8",
            "#7c3aed"
        );

        public Animation {
            if (type == null) {
                throw new IllegalArgumentException("Animation type must not be null");
            }
            colors = colors == null ? List.of() : List.copyOf(colors);
            frames = frames == null ? List.of() : List.copyOf(frames);
            if (type == Type.GRADIENT && colors.size() < 2) {
                throw new IllegalArgumentException("A gradient requires at least two colors");
            }
            for (String color : colors) {
                if (color == null || !COLOR_PATTERN.matcher(color).matches()) {
                    throw new IllegalArgumentException("Invalid gradient color: " + color);
                }
            }
            if (frameCount < 1 || frameCount > 120) {
                throw new IllegalArgumentException("frameCount must be between 1 and 120");
            }
            if (type == Type.FRAMES && frames.isEmpty()) {
                throw new IllegalArgumentException("FRAMES animation requires at least one frame");
            }
            if (frames.size() > 120) {
                throw new IllegalArgumentException("frames must contain at most 120 entries");
            }
        }

        public Animation() {
            this(Type.GRADIENT, DEFAULT_COLORS, 48, List.of());
        }

        public Animation(Type type) {
            this(type, DEFAULT_COLORS, 48, List.of());
        }

        public Animation(Type type, List<String> colors) {
            this(type, colors, 48, List.of());
        }

        public Animation(Type type, List<String> colors, int frameCount) {
            this(type, colors, frameCount, List.of());
        }

        public static Animation defaults() {
            return new Animation();
        }
    }

    public record Timings(
        Duration frameInterval,
        Duration minimumDisplay,
        Duration resultFadeIn,
        Duration resultDisplay,
        Duration resultFadeOut,
        Duration fadeIn,
        Duration stay,
        Duration fadeOut
    ) {
        public Timings {
            positive(frameInterval, "frameInterval");
            nonNegative(minimumDisplay, "minimumDisplay");
            nonNegative(resultFadeIn, "resultFadeIn");
            nonNegative(resultDisplay, "resultDisplay");
            nonNegative(resultFadeOut, "resultFadeOut");
            nonNegative(fadeIn, "fadeIn");
            positive(stay, "stay");
            nonNegative(fadeOut, "fadeOut");
        }

        public static Timings defaults() {
            return new Timings(
                Duration.ofMillis(100),
                Duration.ofMillis(2500),
                Duration.ZERO,
                Duration.ofMillis(1000),
                Duration.ofMillis(500),
                Duration.ZERO,
                Duration.ofSeconds(5),
                Duration.ZERO
            );
        }

        private static Duration positive(Duration value, String name) {
            if (value == null || value.isZero() || value.isNegative()) {
                throw new IllegalArgumentException(name + " must be positive");
            }
            return value;
        }

        private static Duration nonNegative(Duration value, String name) {
            if (value == null || value.isNegative()) {
                throw new IllegalArgumentException(name + " must not be negative");
            }
            return value;
        }
    }

    public enum Type {
        NONE,
        GRADIENT,
        FRAMES
    }
}
