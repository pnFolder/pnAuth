package ru.privatenull.pnauth.limbo.picolimbo;

import com.fasterxml.jackson.dataformat.toml.TomlMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.settings.LimboWorld;
import ru.privatenull.pnauth.limbo.ForwardingDetector;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PicoLimboWorldWriterTest {
    @TempDir
    Path dir;

    @Test
    void writesWorldAndKeepsForeignKeys() throws Exception {
        Path toml = dir.resolve("pico_limbo.toml");
        Files.writeString(toml, "welcome_message = 'hi'\nforwarding.method = 'NONE'\n[server_list]\nmax_players = 7\n");
        LimboWorld world = new LimboWorld("NETHER", "missing.schem", 1, 2, 3, 90, 0, "creative", false, true, 4, "23000", true);

        String warning = PicoLimboWorldWriter.apply(toml, "127.0.0.1:1234", world,
            new LimboForwarding(LimboForwarding.Mode.MODERN, "s3cret", null), dir);

        var written = new TomlMapper().readTree(toml.toFile());
        assertNotNull(warning);
        assertEquals("hi", written.get("welcome_message").asText());
        assertEquals(7, written.at("/server_list/max_players").asInt());
        assertEquals("nether", written.at("/world/dimension").asText());
        assertEquals(23000, written.at("/world/time").intValue());
        assertEquals(4, written.at("/world/experimental/view_distance").intValue());
        assertTrue(written.at("/fly/flying").asBoolean());
        assertEquals(0.05, written.at("/fly/flying_speed").asDouble());
        assertEquals("MODERN", written.at("/forwarding/method").asText());
        assertEquals("s3cret", written.at("/forwarding/secret").asText());
        assertTrue(Files.exists(dir.resolve("pico_limbo.toml.bak")));
    }

    @Test
    void detectsForwardingOfTheProxy() throws Exception {
        assertEquals(LimboForwarding.Mode.NONE, ForwardingDetector.detect(dir).mode());
        Files.writeString(dir.resolve("config.yml"), "ip_forward: true\n");
        assertEquals(LimboForwarding.Mode.LEGACY, ForwardingDetector.detect(dir).mode());
        Files.writeString(dir.resolve("velocity.toml"), "player-info-forwarding-mode = \"modern\"\n");
        Files.writeString(dir.resolve("forwarding.secret"), "abc\n");
        assertEquals("abc", ForwardingDetector.detect(dir).secret());
    }

    @Test
    void explainsWrongValues() {
        assertThrows(IllegalArgumentException.class,
            () -> new LimboWorld("moon", "", 0, 0, 0, 0, 0, "adventure", false, true, 2, "day", true));
        assertThrows(IllegalArgumentException.class, () -> LimboForwarding.of("modern", "", null));
    }
}
