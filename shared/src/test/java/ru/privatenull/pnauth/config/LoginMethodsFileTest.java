package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginMethodsFileTest {
    @Test
    void normalizesListsAndRejectsUnknownValues() {
        LoginMethodsFile file = new LoginMethodsFile();
        file.CAPTCHA.CHAT.TASKS = List.of(" MATH ", "largest");
        file.check();
        assertEquals(List.of("math"), file.CAPTCHA.CHAT.TASKS);

        file.CAPTCHA.MODES = List.of("hologram");
        assertThrows(IllegalArgumentException.class, file::check);

        LoginMethodsFile blocks = new LoginMethodsFile();
        blocks.CAPTCHA.PROTECTION.BLOCK_TIMES = List.of("soon");
        assertThrows(IllegalArgumentException.class, blocks::check);
    }

    @Test
    void noticesChangedMethods() {
        LoginMethodsFile active = new LoginMethodsFile();
        LoginMethodsFile reloaded = new LoginMethodsFile();
        assertTrue(reloaded.sameAs(active));
        reloaded.TOTP.MAX_ATTEMPTS = 9;
        assertFalse(reloaded.sameAs(active));
    }
}
