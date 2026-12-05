package ru.privatenull.pnauth.ui;

import ru.privatenull.pnauth.message.Message;
import net.kyori.adventure.text.Component;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;

import java.util.Map;

/** Auth component renderer backed exclusively by the editable pnAuth message catalog. */
public class AuthUiMessages implements AuthUiRenderer {
    private final AuthMessages messages;

    public AuthUiMessages(AuthMessages messages) {
        this.messages = messages;
    }

    @Override
    public Component render(Message message, Map<String, String> replacements) {
        return MessageComponents.deserialize(messages.text(message, replacements), messages.format());
    }

    @Override
    public Component renderText(String text) {
        return MessageComponents.deserialize(text, messages.format());
    }
}
