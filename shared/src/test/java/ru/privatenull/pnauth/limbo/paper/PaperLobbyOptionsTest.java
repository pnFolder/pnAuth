package ru.privatenull.pnauth.limbo.paper;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.LimboFile;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperLobbyOptionsTest {
    @Test
    void schematicsNeedMinecraft113OrNewer() {
        assertFalse(PaperLimboProvider.supportsSchematics("1.8.8"));
        assertFalse(PaperLimboProvider.supportsSchematics("1.12.2"));
        assertTrue(PaperLimboProvider.supportsSchematics("1.16.5"));
        assertTrue(PaperLimboProvider.supportsSchematics("1.21.4"));
        assertFalse(PaperLimboProvider.supportsSchematics("latest"));
    }

    @Test
    void agentGetsTheLobbySettingsFromTheLimboConfigDirectly() {
        LimboFile limbo = new LimboFile();
        limbo.WEATHER = true;
        limbo.WORLD.TIME = "night";
        limbo.WORLD.LOCK_TIME = false;
        limbo.WORLD.SPAWN.X = 3.5;
        limbo.WORLD.SPAWN.Y = 70.0;
        limbo.WORLD.SCHEMATIC = "schematics/auth.schem";
        limbo.WORLD.BOOK = List.of("Первая", "Вторая, с запятой");

        var config = PaperLimboProvider.agentConfig(Path.of("plugins/pnAuth"), limbo);

        assertEquals("night", config.get("time"));
        assertEquals(false, config.get("lock-time"));
        assertEquals(true, config.get("weather"));
        assertEquals(List.of("Первая", "Вторая, с запятой"), config.get("book"));
        assertTrue(((String) config.get("schematic")).endsWith("auth.schem"));
        assertTrue(Path.of((String) config.get("schematic")).isAbsolute());
        var spawn = (java.util.Map<?, ?>) config.get("spawn");
        assertEquals(3.5, spawn.get("x"));
        assertEquals(70.0, spawn.get("y"));
        assertTrue(config.get("owner-pid") instanceof Long);
    }

    @Test
    void noSchematicMeansAnEmptyPath() {
        assertEquals("", PaperLimboProvider.agentConfig(Path.of("plugins/pnAuth"), new LimboFile()).get("schematic"));
    }

    @Test
    void emptyBookPagesAreDropped() {
        LimboFile.World world = new LimboFile().WORLD;
        world.BOOK = java.util.Arrays.asList("первая", " ", null, "вторая");
        assertEquals(List.of("первая", "вторая"), world.book());
    }
}
