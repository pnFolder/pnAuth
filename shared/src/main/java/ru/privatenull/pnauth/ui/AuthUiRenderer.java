package ru.privatenull.pnauth.ui;

import net.kyori.adventure.text.Component;

import java.util.Map;

/** Converts localized pnAuth messages into the configured component format. */
public interface AuthUiRenderer {
    Component render(String key, Map<String, String> replacements);

    Component renderText(String text);

    default Component render(String key) {
        return render(key, Map.of());
    }
}
