package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.Config;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;

/** Тексты объявлены один раз в классах файлов; язык переключает значения тех же полей. */
class MessagesTest {
    private static final Pattern RUSSIAN = Pattern.compile("[а-яёА-ЯЁ]");

    @Test
    void englishLeavesNothingRussian() {
        Map<String, Object> russian = AuthMessagesYamlConfig.forLocale("ru").toFlatMap();
        Map<String, Object> english = AuthMessagesYamlConfig.forLocale("en").toFlatMap();
        assertEquals(russian.keySet(), english.keySet());
        english.forEach((key, value) -> assertFalse(RUSSIAN.matcher(String.valueOf(value)).find(), key + ": " + value));
        assertEquals(russian, AuthMessagesYamlConfig.forLocale("ru").toFlatMap(), "switching back restores the declared texts");
    }

    @Test
    void keysComeFromFieldNames() {
        assertEquals("only-player", Config.TEXTS.COMMANDS.ONLY_PLAYER.key());
        assertEquals("admin.commands.unlink", Config.TEXTS.ADMIN.ADMIN.COMMANDS.UNLINK.key());
        assertEquals("screen.processing-code.subtitle-speed", Config.TEXTS.LOGIN.SCREEN.PROCESSING_CODE.SUBTITLE_SPEED.key());
        for (AuthResult result : AuthResult.values()) {
            assertNotNull(Messages.result(result).key());
        }
    }
}
