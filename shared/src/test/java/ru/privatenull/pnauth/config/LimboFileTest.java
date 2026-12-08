package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.LimboFile;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimboFileTest {
    @Test
    void noticesChangesInNestedSections() {
        LimboFile active = new LimboFile();
        LimboFile reloaded = new LimboFile();
        assertTrue(reloaded.sameAs(active), "unchanged settings need no restart");

        reloaded.WORLD.SPAWN.Y = 80;
        assertFalse(reloaded.sameAs(active), "a changed spawn needs a restart");
    }

    @Test
    void noticesTabListBossBarAndDimensionChanges() {
        LimboFile active = new LimboFile();

        LimboFile tab = new LimboFile();
        tab.WORLD.TAB_LIST.ENABLED = true;
        assertFalse(tab.sameAs(active), "a changed tab list needs a restart");

        LimboFile boss = new LimboFile();
        boss.WORLD.BOSS_BAR.COLOR = "blue";
        assertFalse(boss.sameAs(active), "a changed boss bar needs a restart");

        LimboFile dimension = new LimboFile();
        dimension.WORLD.DIMENSION = "overworld";
        assertFalse(dimension.sameAs(active), "a changed dimension needs a restart");
    }

    @Test
    void netherIsTheDefaultDimension() {
        assertTrue("nether".equals(new LimboFile().WORLD.DIMENSION), "по умолчанию лобби в аду");
    }
}
