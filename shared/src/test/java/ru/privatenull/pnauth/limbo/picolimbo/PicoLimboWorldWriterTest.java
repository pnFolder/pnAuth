package ru.privatenull.pnauth.limbo.picolimbo;

import ru.privatenull.pnauth.config.files.LimboFile;
import com.fasterxml.jackson.dataformat.toml.TomlMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.limbo.ForwardingDetector;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PicoLimboWorldWriterTest {
    @TempDir
    Path dir;

    @Test
    void writesWorldAndKeepsForeignKeys() throws Exception {
        Path toml = dir.resolve("pico_limbo.toml");
        // welcome_message здесь — старое значение в файле: его должна перезаписать настройка из limbo.yml.
        Files.writeString(toml, "welcome_message = 'hi'\nforwarding.method = 'NONE'\n[server_list]\nmax_players = 7\n");
        LimboFile.World world = new LimboFile.World();
        world.DIMENSION = "NETHER";
        world.SCHEMATIC = "missing.schem";
        world.GAME_MODE = "creative";
        world.VIEW_DISTANCE = 4;
        world.TIME = "23000";
        world.WELCOME_MESSAGE = "Введите пароль";
        world.FLYING_SPEED = 0.1;
        world.BOSS_BAR.ENABLED = true;
        world.BOSS_BAR.COLOR = "RED";
        world.TITLE.ENABLED = true;
        world.TITLE.TITLE = "Лобби";
        world.BOUNDARIES.MIN_Y = -32;

        String warning = PicoLimboWorldWriter.apply(toml, "127.0.0.1:1234", world,
            new LimboForwarding(LimboForwarding.Mode.MODERN, "s3cret", null), dir);

        var written = new TomlMapper().readTree(toml.toFile());
        assertNotNull(warning);
        // welcome_message взят из настроек, а не из прежнего файла.
        assertEquals("Введите пароль", written.get("welcome_message").asText());
        // Чужой ключ server_list сохранён.
        assertEquals(7, written.at("/server_list/max_players").asInt());
        assertEquals("nether", written.at("/world/dimension").asText());
        assertEquals(23000, written.at("/world/time").intValue());
        assertEquals(4, written.at("/world/experimental/view_distance").intValue());
        assertEquals(-32, written.at("/world/boundaries/min_y").intValue());
        assertTrue(written.at("/fly/flying").asBoolean());
        assertEquals(0.1, written.at("/fly/flying_speed").asDouble());
        // Tab по умолчанию выключен.
        assertFalse(written.at("/tab_list/enabled").asBoolean());
        assertTrue(written.at("/boss_bar/enabled").asBoolean());
        assertEquals("red", written.at("/boss_bar/color").asText());
        assertTrue(written.at("/title/enabled").asBoolean());
        assertEquals("Лобби", written.at("/title/title").asText());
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
        LimboFile.World moon = new LimboFile.World();
        moon.DIMENSION = "moon";
        assertThrows(IllegalArgumentException.class, moon::check);
        assertThrows(IllegalArgumentException.class, () -> LimboForwarding.of("modern", "", null));
    }
}
