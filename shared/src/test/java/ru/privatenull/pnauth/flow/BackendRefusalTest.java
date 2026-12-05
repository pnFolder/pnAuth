package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.message.Message;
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
        assertEquals(Config.TEXTS.LOGIN.ACCESS.BACKEND_OLD_CLIENT, ProxyAuthActions.refusalText(probe(true, 800, 774, 0), false));
        assertEquals(Config.TEXTS.LOGIN.ACCESS.BACKEND_NEW_CLIENT, ProxyAuthActions.refusalText(probe(true, 760, 774, 0), true));
        assertEquals(Config.TEXTS.LOGIN.ACCESS.BACKEND_FULL, ProxyAuthActions.refusalText(probe(true, 774, 774, 20), true));
        assertEquals(Config.TEXTS.LOGIN.ACCESS.BACKEND_REFUSED, ProxyAuthActions.refusalText(probe(true, 774, 774, 1), true));
        assertEquals(Config.TEXTS.LOGIN.ACCESS.BACKEND_MISSING, ProxyAuthActions.refusalText(probe(false, 0, 0, 0), false));
        assertEquals(Config.TEXTS.LOGIN.ACCESS.BACKEND_MISSING, ProxyAuthActions.refusalText(null, false));
    }

    @Test
    void everyCardHasText() {
        for (String locale : new String[] {"ru", "en"}) {
            AuthMessages messages = AuthMessages.load(locale);
            for (Message card : new Message[] {Config.TEXTS.LOGIN.ACCESS.BACKEND_OLD_CLIENT, Config.TEXTS.LOGIN.ACCESS.BACKEND_NEW_CLIENT,
                Config.TEXTS.LOGIN.ACCESS.BACKEND_FULL, Config.TEXTS.LOGIN.ACCESS.BACKEND_REFUSED, Config.TEXTS.LOGIN.ACCESS.BACKEND_MISSING}) {
                assertFalse(messages.text(card).equals(card.key()), locale + " " + card.key());
            }
        }
    }
}
