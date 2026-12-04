package ru.privatenull.pnauth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class DurationParseTest {
    @Test
    void readsEveryUnit() {
        assertEquals(Duration.ofMillis(700), AuthConfig.parseDuration("700ms"));
        assertEquals(Duration.ofMinutes(90), AuthConfig.parseDuration("1h 30M"));
        assertEquals(Duration.ofDays(14), AuthConfig.parseDuration("2w"));
        assertEquals(Duration.ofDays(180), AuthConfig.parseDuration("6mo"));
        assertEquals(Duration.ofDays(365), AuthConfig.parseDuration("1y"));
        assertEquals(Duration.ofHours(24), AuthConfig.parseDuration("PT24H"));
    }
}
