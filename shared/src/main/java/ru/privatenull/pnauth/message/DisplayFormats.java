package ru.privatenull.pnauth.message;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Как игроки и админы видят даты, длительности и списки: «03.12.2026 14:05», «5 мин 9 сек», «Steve, Alex и Bob».
 * Настраивается в {@code config.yml → formats}.
 */
public record DisplayFormats(
    String datePattern,
    Locale dateLocale,
    ZoneId zone,
    DurationStyle durationStyle,
    boolean russian,
    String separator,
    String lastSeparator,
    GhastStyle ghast,
    StepsStyle steps
) {
    /** Вид длительности. */
    public enum DurationStyle {
        /** 5м 9с */
        SHORT,
        /** 5 мин 9 сек */
        MEDIUM,
        /** 5 минут 9 секунд */
        FULL,
        /** 05:09, с часами 1:05:09 */
        CLOCK
    }

    public static final String DEFAULT_PATTERN = "dd.MM.yyyy HH:mm";

    public DisplayFormats {
        datePattern = datePattern == null || datePattern.isBlank() ? DEFAULT_PATTERN : datePattern;
        dateLocale = dateLocale != null ? dateLocale : Locale.ROOT;
        zone = zone != null ? zone : ZoneId.systemDefault();
        durationStyle = durationStyle != null ? durationStyle : DurationStyle.MEDIUM;
        separator = separator != null ? separator : ", ";
        lastSeparator = lastSeparator != null ? lastSeparator : separator;
        ghast = ghast != null ? ghast : GhastStyle.DEFAULT;
        steps = steps != null ? steps : StepsStyle.DEFAULT;
        DateTimeFormatter.ofPattern(datePattern, dateLocale);
    }

    /** С гастом по умолчанию. */
    public DisplayFormats(String datePattern, Locale dateLocale, ZoneId zone, DurationStyle durationStyle,
                          boolean russian, String separator, String lastSeparator) {
        this(datePattern, dateLocale, zone, durationStyle, russian, separator, lastSeparator, GhastStyle.DEFAULT, StepsStyle.DEFAULT);
    }

    public DisplayFormats withGhast(GhastStyle style) {
        return new DisplayFormats(datePattern, dateLocale, zone, durationStyle, russian, separator, lastSeparator, style, steps);
    }

    /** Показывать ли вход этапами ({@code config.yml → interface.steps}). */
    public DisplayFormats withSteps(boolean enabled) {
        return new DisplayFormats(datePattern, dateLocale, zone, durationStyle, russian, separator, lastSeparator, ghast, steps.withEnabled(enabled));
    }

    /** Все настройки входа этапами. */
    public DisplayFormats withStepsStyle(StepsStyle style) {
        return new DisplayFormats(datePattern, dateLocale, zone, durationStyle, russian, separator, lastSeparator, ghast, style);
    }

    public DisplayFormats withChatGap(int lines) {
        return withStepsStyle(steps.withChatGap(lines));
    }

    /** Стандартный вид для языка сообщений (ru или en). */
    public static DisplayFormats defaults(String locale) {
        boolean ru = !"en".equalsIgnoreCase(locale);
        return new DisplayFormats(DEFAULT_PATTERN, ru ? Locale.forLanguageTag("ru-RU") : Locale.US,
            ZoneId.systemDefault(), DurationStyle.MEDIUM, ru, ", ", ru ? " и " : " and ");
    }

    public DisplayFormats withStyle(DurationStyle style) {
        return new DisplayFormats(datePattern, dateLocale, zone, style, russian, separator, lastSeparator, ghast, steps);
    }

    public DateTimeFormatter dateFormatter() {
        return DateTimeFormatter.ofPattern(datePattern, dateLocale).withZone(zone);
    }

    public String date(Instant instant) {
        return instant != null ? dateFormatter().format(instant) : "";
    }

    public String date(long epochMillis) {
        return date(Instant.ofEpochMilli(epochMillis));
    }

    public String duration(long seconds) {
        return duration(Duration.ofSeconds(Math.max(0, seconds)));
    }

    public String duration(Duration duration) {
        long total = duration != null ? Math.max(0, (duration.toMillis() + 999) / 1000) : 0;
        long days = total / 86_400;
        long hours = total % 86_400 / 3600;
        long minutes = total % 3600 / 60;
        long seconds = total % 60;
        if (durationStyle == DurationStyle.CLOCK) {
            long allHours = days * 24 + hours;
            return allHours > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", allHours, minutes, seconds)
                : String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
        }
        List<String> parts = new ArrayList<>(4);
        add(parts, days, Unit.DAY);
        add(parts, hours, Unit.HOUR);
        add(parts, minutes, Unit.MINUTE);
        add(parts, seconds, Unit.SECOND);
        if (parts.isEmpty()) {
            add(parts, 0, Unit.SECOND, true);
        }
        return String.join(" ", parts);
    }

    /** «A, B и C»; для одного элемента — он сам. */
    public String list(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        if (items.size() == 1) {
            return items.get(0);
        }
        return String.join(separator, items.subList(0, items.size() - 1)) + lastSeparator + items.get(items.size() - 1);
    }

    private enum Unit {
        DAY("д", "дн", "день", "дня", "дней", "d", "d", "day"),
        HOUR("ч", "ч", "час", "часа", "часов", "h", "h", "hour"),
        MINUTE("м", "мин", "минута", "минуты", "минут", "m", "min", "minute"),
        SECOND("с", "сек", "секунда", "секунды", "секунд", "s", "sec", "second");

        private final String ruShort;
        private final String ruMedium;
        private final String ruOne;
        private final String ruFew;
        private final String ruMany;
        private final String enShort;
        private final String enMedium;
        private final String enFull;

        Unit(String ruShort, String ruMedium, String ruOne, String ruFew, String ruMany,
             String enShort, String enMedium, String enFull) {
            this.ruShort = ruShort;
            this.ruMedium = ruMedium;
            this.ruOne = ruOne;
            this.ruFew = ruFew;
            this.ruMany = ruMany;
            this.enShort = enShort;
            this.enMedium = enMedium;
            this.enFull = enFull;
        }
    }

    private void add(List<String> parts, long value, Unit unit) {
        add(parts, value, unit, false);
    }

    private void add(List<String> parts, long value, Unit unit, boolean evenZero) {
        if (value == 0 && !evenZero) {
            return;
        }
        parts.add(switch (durationStyle) {
            case SHORT -> value + (russian ? unit.ruShort : unit.enShort);
            case MEDIUM -> value + " " + (russian ? unit.ruMedium : unit.enMedium);
            default -> value + " " + (russian ? plural(value, unit) : unit.enFull + (value == 1 ? "" : "s"));
        });
    }

    private static String plural(long value, Unit unit) {
        long tens = value % 100;
        long ones = value % 10;
        if (tens >= 11 && tens <= 14) {
            return unit.ruMany;
        }
        if (ones == 1) {
            return unit.ruOne;
        }
        return ones >= 2 && ones <= 4 ? unit.ruFew : unit.ruMany;
    }
}
