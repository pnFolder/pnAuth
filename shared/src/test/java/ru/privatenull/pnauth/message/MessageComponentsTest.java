package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
