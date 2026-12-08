package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent.Cause;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginNoticeTest {
    @Test
    void reportsLoginsButNotRegistrationOrAdminForce() {
        assertTrue(LoginNotice.reported(Cause.PASSWORD));
        assertTrue(LoginNotice.reported(Cause.TOTP));
        assertTrue(LoginNotice.reported(Cause.PREMIUM));
        assertTrue(LoginNotice.reported(Cause.SESSION));
        assertFalse(LoginNotice.reported(Cause.REGISTER));
        assertFalse(LoginNotice.reported(Cause.ADMIN));
    }
}
