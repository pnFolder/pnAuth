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

    @Test
    void rulesGoToTheAgentAndAreStrictByDefault() {
        var strict = (java.util.Map<?, ?>) PaperLimboProvider.agentConfig(Path.of("p"), new LimboFile()).get("rules");
        assertEquals(false, strict.get("chat"));
        assertEquals(false, strict.get("build"));
        assertEquals(List.of(), strict.get("commands"));

        LimboFile open = new LimboFile();
        open.RULES.CHAT = true;
        open.RULES.COMMANDS = List.of("rules", " ");
        open.RULES.GAME_MODE = "Creative";
        var rules = (java.util.Map<?, ?>) PaperLimboProvider.agentConfig(Path.of("p"), open).get("rules");
        assertEquals(true, rules.get("chat"));
        assertEquals(List.of("rules"), rules.get("commands"));
        assertEquals("creative", rules.get("game-mode"));
        open.RULES.GAME_MODE = "god";
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, open::check);
    }

    @Test
    void overlayCopiesFilesOverTheServerButNeverTheAgent(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        Path pnAuth = dir.resolve("pnAuth");
        Path server = dir.resolve("server");
        java.nio.file.Files.createDirectories(pnAuth.resolve("lobby/plugins/Other"));
        java.nio.file.Files.writeString(pnAuth.resolve("lobby/plugins/Other/config.yml"), "a: 1");
        java.nio.file.Files.writeString(pnAuth.resolve("lobby/plugins/pnAuthLobbyAgent.jar"), "fake");
        java.nio.file.Files.createDirectories(server);
        LimboFile limbo = new LimboFile();
        assertEquals(0, PaperLimboProvider.copyOverlay(server, pnAuth, limbo));
        limbo.OVERLAY = "lobby";
        assertEquals(1, PaperLimboProvider.copyOverlay(server, pnAuth, limbo));
        assertTrue(java.nio.file.Files.exists(server.resolve("plugins/Other/config.yml")));
        assertFalse(java.nio.file.Files.exists(server.resolve("plugins/pnAuthLobbyAgent.jar")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rulesReachTheAgentFileExactlyAsConfigured() {
        LimboFile limbo = new LimboFile();
        limbo.RULES.CHAT = true;
        limbo.RULES.HUNGER = true;
        limbo.RULES.GAME_MODE = "Adventure";
        limbo.RULES.COMMANDS = List.of("/Rules", " ");
        var rules = (java.util.Map<String, Object>) PaperLimboProvider.agentConfig(java.nio.file.Path.of("."), limbo).get("rules");
        assertEquals(true, rules.get("chat"));
        assertEquals(true, rules.get("hunger"));
        assertEquals(false, rules.get("build"));
        assertEquals("adventure", rules.get("game-mode"));
        // Пустые записи отброшены; регистр и «/» агент приводит сам при чтении (LobbyRules.Builder).
        assertEquals(List.of("/Rules"), rules.get("commands"));
    }

    @Test
    void onlyRulesChangedMeansNoRestart() {
        LimboFile before = new LimboFile();
        LimboFile after = new LimboFile();
        after.RULES.CHAT = true;
        assertFalse(before.sameAs(after));
        assertTrue(before.sameApartFromRules(after));
        after.PORT = before.PORT + 1;
        assertFalse(before.sameApartFromRules(after));
    }
}
