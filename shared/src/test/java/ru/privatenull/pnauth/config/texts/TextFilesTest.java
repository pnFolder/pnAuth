package ru.privatenull.pnauth.config.texts;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextFilesTest {
    @Test
    void textFromTheFileReachesTheField() {
        AuthMessages messages = AuthMessagesYamlConfig.compose("ru",
            Map.of("session.restored", "Мой текст", "session.client-totp", List.of("первая", "вторая")), MessageFormat.MINI_MESSAGE);

        assertEquals("Мой текст", messages.texts().SESSION.SESSION.RESTORED.value());
        assertEquals(List.of("первая", "вторая"), messages.texts().SESSION.SESSION.CLIENT_TOTP.value());
        assertEquals("Мой текст", messages.text("session.restored"), "ключ для аддонов работает по-прежнему");
    }
}
