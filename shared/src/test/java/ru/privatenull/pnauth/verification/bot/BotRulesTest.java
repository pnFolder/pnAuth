package ru.privatenull.pnauth.verification.bot;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MessengersFile;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BotRulesTest {
    @AfterEach
    void reset() {
        Config.MESSENGERS = new MessengersFile();
    }

    @Test
    void menuWordsArePerBotAndCaseInsensitive() {
        Config.MESSENGERS.TELEGRAM.MENU_WORDS = List.of("Привязать", " !привязка ");
        assertTrue(BotRules.menuWord("telegram", "привязать"));
        assertTrue(BotRules.menuWord("telegram", "!ПРИВЯЗКА"));
        assertFalse(BotRules.menuWord("vk", "привязать"));
        assertFalse(BotRules.menuWord("telegram", "что-то другое"));
        assertFalse(BotRules.menuWord("unknown", "привязать"));
    }

    @Test
    void ownFloodOverridesCommonOnlyWhenBothAreSet() {
        Config.MESSENGERS.FLOOD.ACTIONS = 20;
        assertSame(Config.MESSENGERS.FLOOD, BotRules.flood("vk"));

        Config.MESSENGERS.VK.FLOOD_ACTIONS = 3;
        assertSame(Config.MESSENGERS.FLOOD, BotRules.flood("vk"), "без окна остаётся общий");

        Config.MESSENGERS.VK.FLOOD_WINDOW = Duration.ofSeconds(5);
        var own = BotRules.flood("vk");
        assertEquals(3, own.ACTIONS);
        assertEquals(Duration.ofSeconds(5), own.WINDOW);
        assertSame(Config.MESSENGERS.FLOOD, BotRules.flood("telegram"));
    }

    @Test
    void botLookupKnowsOnlyTheThreeMessengers() {
        assertSame(Config.MESSENGERS.DISCORD, Config.MESSENGERS.bot("discord"));
        assertNull(Config.MESSENGERS.bot("icq"));
        assertNull(Config.MESSENGERS.bot(null));
    }
}
