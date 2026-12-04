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
}
