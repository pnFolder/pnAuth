package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageComponentsTest {
    @Test
    @DisplayName("auth open dialog tag creates a portable click and hover component")
    void authOpenDialogTagCreatesAPortableClickAndHoverComponent() {
        Component component = MessageComponents.deserialize(
            "<auth:open_dialog><hover:show_text:'<gray>Подсказка</gray>'>[Повторить]</hover></auth>",
            MessageFormat.MINI_MESSAGE
        );
        String json = MessageComponents.serializeJson(component);

        assertTrue(json.contains("pnauth:open_dialog"));
        assertTrue(json.contains("custom"));
        assertTrue(json.contains("show_text"));
        assertTrue(json.contains("Повторить"));
    }

    @Test
    @DisplayName("auth action remains available when ordinary messages use legacy")
    void authActionRemainsAvailableWhenOrdinaryMessagesUseLegacy() {
        Component component = MessageComponents.deserialize(
            "<auth:open_dialog>[Повторить]</auth>",
            MessageFormat.LEGACY
        );

        assertTrue(MessageComponents.serializeJson(component).contains("pnauth:open_dialog"));
    }

    @Test
    @DisplayName("auth action remains available with every configured message format")
    void authActionRemainsAvailableWithEveryConfiguredMessageFormat() {
        for (MessageFormat format : MessageFormat.values()) {
            Component component = MessageComponents.deserialize(
                "<auth:open_dialog><hover:show_text:'Подсказка'>[Повторить]</hover></auth>",
                format
            );
            String json = MessageComponents.serializeJson(component);
            assertTrue(json.contains("pnauth:open_dialog"), "missing action for " + format);
            assertTrue(json.contains("show_text"), "missing hover for " + format);
        }
    }

    @Test
    @DisplayName("message renderer does not expose nested hover markup")
    void messageRendererDoesNotExposeNestedHoverMarkup() {
        String template = "<gray>Ошибка</gray> <auth:open_dialog>"
            + "<hover:show_text:'<gray>Подсказка</gray>'>[Повторить]</hover></auth>";
        String rendered = MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE).render(template);
        String json = MessageComponents.serializeJson(
            MessageComponents.deserialize(rendered, MessageFormat.MINI_MESSAGE)
        );

        assertTrue(json.contains("show_text"));
        assertTrue(json.contains("Подсказка"));
        assertTrue(!json.contains("hover:show_text"));
    }

    @Test
    @DisplayName("formatted error replacement is inserted as visible text without escaped tags")
    void formattedErrorReplacementIsInsertedAsVisibleTextWithoutEscapedTags() {
        String formattedError = "<gradient:#a855f7:#38bdf8>Неверный пароль.</gradient>";
        String visibleError = MessageComponents.serializePlain(
            MessageComponents.deserialize(formattedError, MessageFormat.MINI_MESSAGE)
        );
        String rendered = MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE).render(
            "<red>{error}</red> <auth:open_dialog>[Повторить]</auth>",
            java.util.Map.of("error", visibleError)
        );
        String json = MessageComponents.serializeJson(
            MessageComponents.deserialize(rendered, MessageFormat.MINI_MESSAGE)
        );

        assertTrue(json.contains("Неверный пароль."));
        assertTrue(!json.contains("gradient:#"));
        assertTrue(json.contains("pnauth:open_dialog"));
    }

    @Test
    @DisplayName("mini message color tags render without escaping while placeholders stay escaped")
    void miniMessageColorTagsRenderWithoutEscapingWhilePlaceholdersStayEscaped() {
        String template = "<gradient:#e9d5ff:#f0abfc><bold>✦ {action}</bold></gradient>  "
            + "<color:#c084fc>│</color>  <color:#f5d0fe>Осталось</color> <white><bold>{seconds} сек.</bold></white>";
        String rendered = MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE).render(
            template,
            java.util.Map.of("action", "Регистрация", "seconds", "54")
        );
        Component component = MessageComponents.deserialize(rendered, MessageFormat.MINI_MESSAGE);
        String plain = MessageComponents.serializePlain(component);
        String json = MessageComponents.serializeJson(component);

        String lowerJson = json.toLowerCase(Locale.ROOT);
        assertFalse(rendered.contains("\\<color"));
        assertFalse(rendered.contains("</color\\>"));
        assertEquals("✦ Регистрация  │  Осталось 54 сек.", plain);
        assertTrue(lowerJson.contains("#c084fc"), () -> "Unexpected JSON: " + json);
        assertTrue(lowerJson.contains("#f5d0fe"), () -> "Unexpected JSON: " + json);

        String injected = MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE).render(
            "<color:#c084fc>{name}</color>",
            java.util.Map.of("name", "<color:#ff0000>bad</color>")
        );
        Component injectedComponent = MessageComponents.deserialize(injected, MessageFormat.MINI_MESSAGE);
        String injectedJson = MessageComponents.serializeJson(injectedComponent).toLowerCase(Locale.ROOT);
        assertTrue(MessageComponents.serializePlain(injectedComponent).contains("bad"));
        assertTrue(injectedJson.contains("\"color\":\"#c084fc\""), () -> "Unexpected JSON: " + injectedJson);
        assertFalse(injectedJson.contains("\"color\":\"#ff0000\""), () -> "Unexpected JSON: " + injectedJson);

        String legacy = MessageRenderers.toLegacy("<color:#c084fc>│</color>", MessageFormat.MINI_MESSAGE);
        assertFalse(legacy.contains("<color"));
        assertEquals("&x&c&0&8&4&f&c│&r", legacy);
    }
}
