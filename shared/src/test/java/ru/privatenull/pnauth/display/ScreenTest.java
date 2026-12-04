package ru.privatenull.pnauth.display;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScreenTest {
    @Test
    void titleAndSubtitleCycleIndependently() {
        Screen screen = new Screen(List.of("a", "b"), List.of("1", "2", "3"),
            Duration.ofMillis(100), Duration.ofMillis(400));
        assertEquals("b", screen.titleAt(Duration.ofMillis(300)));
        assertEquals("1", screen.subtitleAt(Duration.ofMillis(300)));
        assertEquals("3", screen.subtitleAt(Duration.ofMillis(800)));
        assertEquals(Duration.ofMillis(250), Screen.ticks("5", Duration.ZERO));
        assertEquals(Duration.ofMillis(100), Screen.ticks("быстро", Duration.ofMillis(100)));
    }
}
