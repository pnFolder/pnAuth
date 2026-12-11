package ru.privatenull.pnauth.verification.bot;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MessengersFile;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoPlaceTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @AfterEach
    void reset() {
        Config.MESSENGERS = new MessengersFile();
        GeoPlace.clearCache();
    }

    @Test
    void formatsWhateverTheServiceKnows() throws Exception {
        assertEquals("Москва, Россия", GeoPlace.format(JSON.readTree("{\"city\":\"Москва\",\"country\":\"Россия\"}"), "city", "country"));
        assertEquals("Россия", GeoPlace.format(JSON.readTree("{\"country\":\"Россия\"}"), "city", "country"));
        assertEquals("", GeoPlace.format(JSON.readTree("{}"), "city", "country"));
    }

    @Test
    void localAddressesAreNeverSent() {
        assertFalse(GeoPlace.publicAddress("127.0.0.1"));
        assertFalse(GeoPlace.publicAddress("192.168.1.5"));
        assertFalse(GeoPlace.publicAddress("10.0.0.2"));
        assertFalse(GeoPlace.publicAddress("evil.example/../x"));
        assertFalse(GeoPlace.publicAddress(null));
        assertTrue(GeoPlace.publicAddress("8.8.8.8"));
    }

    @Test
    void lineWithPlaceDisappearsWhenPlaceIsUnknown() {
        String template = "a\n📍 {place}\nb";
        assertEquals("a\nb", GeoPlace.applyPlace(template, ""));
        assertEquals("a\n📍 Рим, Италия\nb", GeoPlace.applyPlace(template, "Рим, Италия"));
    }

    @Test
    void unknownPlaceKeepsClosingTagsOfItsLine() {
        String template = "<blockquote>IP: <code>{ip}</code>\n📍 {place}</blockquote>\nНе вы?";
        assertEquals("<blockquote>IP: <code>{ip}</code></blockquote>\nНе вы?", GeoPlace.applyPlace(template, ""));
    }

    @Test
    void disabledByDefaultAndCachedWhenOn() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        GeoPlace.fetch = url -> {
            calls.incrementAndGet();
            try {
                return JSON.readTree("{\"city\":\"Рим\",\"country\":\"Италия\"}");
            } catch (Exception error) {
                throw new IllegalStateException(error);
            }
        };
        assertEquals("", GeoPlace.describe("8.8.8.8").get());
        assertEquals(0, calls.get());

        Config.MESSENGERS.GEO.ENABLED = true;
        assertEquals("Рим, Италия", GeoPlace.describe("8.8.8.8").get());
        assertEquals("Рим, Италия", GeoPlace.describe("8.8.8.8").get());
        assertEquals(1, calls.get());
    }

    @Test
    void failedLookupGivesEmptyPlace() throws Exception {
        Config.MESSENGERS.GEO.ENABLED = true;
        GeoPlace.fetch = url -> {
            throw new IllegalStateException("нет сети");
        };
        assertEquals("", GeoPlace.describe("1.1.1.1").get());
    }
}
