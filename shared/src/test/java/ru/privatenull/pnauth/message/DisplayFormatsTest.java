package ru.privatenull.pnauth.message;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisplayFormatsTest {
    private static DisplayFormats ru(DisplayFormats.DurationStyle style) {
        return new DisplayFormats("d MMMM yyyy, HH:mm", Locale.forLanguageTag("ru-RU"), ZoneId.of("Europe/Moscow"),
            style, true, ", ", " и ");
    }

    @Test
    void formatsDatesInChosenZoneAndLanguage() {
        Instant noonUtc = Instant.parse("2026-12-03T12:00:00Z");
        assertEquals("3 декабря 2026, 15:00", ru(DisplayFormats.DurationStyle.MEDIUM).date(noonUtc));
        assertThrows(IllegalArgumentException.class, () -> new DisplayFormats("dd.MM.yyyy {", Locale.ROOT,
            ZoneId.of("UTC"), null, true, null, null));
    }

    @Test
    void formatsDurationsInEveryStyle() {
        assertEquals("5м 9с", ru(DisplayFormats.DurationStyle.SHORT).duration(309));
        assertEquals("5 мин 9 сек", ru(DisplayFormats.DurationStyle.MEDIUM).duration(309));
        assertEquals("1 час 1 минута 21 секунда", ru(DisplayFormats.DurationStyle.FULL).duration(3681));
        assertEquals("2 дня 5 минут", ru(DisplayFormats.DurationStyle.FULL).duration(2 * 86_400 + 300));
        assertEquals("11 секунд", ru(DisplayFormats.DurationStyle.FULL).duration(11));
        assertEquals("05:09", ru(DisplayFormats.DurationStyle.CLOCK).duration(309));
        assertEquals("1:01:21", ru(DisplayFormats.DurationStyle.CLOCK).duration(3681));
        assertEquals("0 сек", ru(DisplayFormats.DurationStyle.MEDIUM).duration(0));
        assertEquals("1 minute 1 second", DisplayFormats.defaults("en")
            .withStyle(DisplayFormats.DurationStyle.FULL).duration(61));
    }

    @Test
    void joinsListsWithLastSeparator() {
        DisplayFormats ru = DisplayFormats.defaults("ru");
        assertEquals("Steve, Alex и Bob", ru.list(List.of("Steve", "Alex", "Bob")));
        assertEquals("Steve", ru.list(List.of("Steve")));
        assertEquals("A and B", DisplayFormats.defaults("en").list(List.of("A", "B")));
    }

    @Test
    void messagesGetDurationNextToSeconds() {
        AuthMessages messages = AuthMessages.of(Map.of("k", "{seconds} = {duration}; {ban_seconds} = {ban_duration}"),
            MessageFormat.PLAIN).formats(DisplayFormats.defaults("ru"));
        String text = messages.text("k", Map.of("seconds", "65", "ban_seconds", "3600"));
        assertTrue(text.contains("65 = 1 мин 5 сек") && text.contains("3600 = 1 ч"), text);
    }
}
