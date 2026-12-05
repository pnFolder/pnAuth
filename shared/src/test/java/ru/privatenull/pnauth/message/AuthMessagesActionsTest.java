package ru.privatenull.pnauth.message;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthMessagesActionsTest {
    @Test
    void actionLinesRunAndAreNotPartOfTheText() {
        AuthMessages messages = AuthMessagesYamlConfig.compose("ru",
            Map.of("auth.success", List.of("<green>Привет", "[sound] minecraft:entity.player.levelup")),
            MessageFormat.MINI_MESSAGE);

        String text = messages.text("auth.success");

        assertTrue(text.contains("Привет"), text);
        assertTrue(!text.contains("levelup"), text);
        assertEquals(1, messages.effects("auth.success").size(), String.valueOf(messages.effects("auth.success")));
    }

    @Test
    void ghastStandsOnlyWhereItsLineIs() {
        AuthMessages with = AuthMessagesYamlConfig.compose("ru",
            Map.of("reminder.urgent", List.of("[ghast] urgent", "[message] Скорее")), MessageFormat.MINI_MESSAGE);
        AuthMessages without = AuthMessagesYamlConfig.compose("ru",
            Map.of("reminder.urgent", List.of("[message] Скорее")), MessageFormat.MINI_MESSAGE);

        assertTrue(with.card("reminder.urgent", null, GhastCard.Mood.URGENT, Map.of()).contains("█"));
        assertTrue(!without.card("reminder.urgent", null, GhastCard.Mood.URGENT, Map.of()).contains("█"));
    }
}
