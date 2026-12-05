package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.config.Config;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.message.Messages;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class TextsFieldsTest {
    @Test
    void fileTextAndLanguageEndUpInTheFields() {
        String key = Texts.declared().COMMANDS.NO_PERMISSION.key();
        Messages.use(AuthMessagesYamlConfig.compose("en", Map.of(), MessageFormat.MINI_MESSAGE));
        Object english = Config.TEXTS.COMMANDS.NO_PERMISSION.value();
        assertNotEquals(Texts.declared().COMMANDS.NO_PERMISSION.value(), english);

        AuthMessages own = AuthMessagesYamlConfig.compose("ru", Map.of(key, "<red>Своё</red>"), MessageFormat.MINI_MESSAGE);
        Messages.use(own);
        assertEquals("<red>Своё</red>", Config.TEXTS.COMMANDS.NO_PERMISSION.value());

        AuthMessages plain = AuthMessagesYamlConfig.compose("ru", Map.of(key, "Просто мой текст"), MessageFormat.MINI_MESSAGE);
        Messages.use(plain);
        assertEquals("Просто мой текст", Config.TEXTS.COMMANDS.NO_PERMISSION.value(), "своё оформление не навязывается");

        Messages.use(AuthMessages.load("ru"));
    }
}
