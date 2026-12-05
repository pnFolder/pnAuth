package ru.privatenull.pnauth.ui;

import ru.privatenull.pnauth.message.Message;
import net.kyori.adventure.text.Component;

import java.util.Map;

/** Converts localized pnAuth messages into the configured component format. */
public interface AuthUiRenderer {
    Component render(Message message, Map<String, String> replacements);

    Component renderText(String text);

    default Component render(Message message) {
        return render(message, Map.of());
    }
}
