package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.SecurityFile;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityFileTest {
    @Test
    void rejectsValuesThatCannotWork() {
        SecurityFile file = new SecurityFile();
        file.PASSWORD.MAX_LENGTH = file.PASSWORD.MIN_LENGTH - 1;
        assertThrows(IllegalArgumentException.class, file::check);

        SecurityFile hashing = new SecurityFile();
        hashing.HASHING.ALGORITHM = "md5";
        assertThrows(IllegalArgumentException.class, hashing::check);
    }

    @Test
    void noticesChangedRules() {
        SecurityFile active = new SecurityFile();
        SecurityFile reloaded = new SecurityFile();
        assertTrue(reloaded.sameAs(active), "unchanged rules are not applied again");

        reloaded.PASSWORD.LEAKS.MIN_COUNT = 10;
        assertFalse(reloaded.sameAs(active), "the Hub must notice a changed nested rule");
    }
}
