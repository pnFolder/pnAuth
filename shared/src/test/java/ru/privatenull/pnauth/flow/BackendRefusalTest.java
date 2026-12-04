package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.message.AuthMessages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BackendRefusalTest {
    private static ProxyAuthActions.Probe probe(boolean online, int server, int client, int players) {
        return new ProxyAuthActions.Probe(online, "26.2", server, "1.21.11", client, players, 20);
    }

    @Test
    void picksTheCardByCause() {
        assertEquals("access.backend_old_client", ProxyAuthActions.refusalKey(probe(true, 800, 774, 0), false));
        assertEquals("access.backend_new_client", ProxyAuthActions.refusalKey(probe(true, 760, 774, 0), true));
        assertEquals("access.backend_full", ProxyAuthActions.refusalKey(probe(true, 774, 774, 20), true));
        assertEquals("access.backend_refused", ProxyAuthActions.refusalKey(probe(true, 774, 774, 1), true));
        assertEquals("access.backend_missing", ProxyAuthActions.refusalKey(probe(false, 0, 0, 0), false));
        assertEquals("access.backend_missing", ProxyAuthActions.refusalKey(null, false));
    }

    @Test
    void everyCardHasText() {
        for (String locale : new String[] {"ru", "en"}) {
            AuthMessages messages = AuthMessages.load(locale);
            for (String key : new String[] {"access.backend_old_client", "access.backend_new_client",
                "access.backend_full", "access.backend_refused", "access.backend_missing"}) {
                assertFalse(messages.text(key).equals(key), locale + " " + key);
            }
        }
    }
}
