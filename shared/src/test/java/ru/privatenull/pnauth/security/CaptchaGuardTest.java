package ru.privatenull.pnauth.security;

import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaptchaGuardTest {
    @Test
    void blocksAfterTooManyFailuresAndAdminCanReset() {
        CaptchaGuard guard = new CaptchaGuard(new LoginMethodsFile.Protection(), Clock.systemUTC());
        for (int i = 0; i < 5; i++) {
            assertFalse(guard.failure("1.2.3.4", "Bot"));
        }
        assertTrue(guard.failure("1.2.3.4", "Bot"));
        assertTrue(guard.blockedSeconds("1.2.3.4") > 0);
        assertEquals(1, guard.blocked().size());
        assertTrue(guard.reset("bot"));
        assertEquals(0, guard.blockedSeconds("1.2.3.4"));
    }
}
