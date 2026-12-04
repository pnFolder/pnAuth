package ru.privatenull.pnauth.security;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.settings.CaptchaProtection;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaptchaGuardTest {
    @Test
    void blocksAfterTooManyFailuresAndAdminCanReset() {
        CaptchaGuard guard = new CaptchaGuard(CaptchaProtection.defaults(), Clock.systemUTC());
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
