package ru.privatenull.pnauth.display.model;

import java.time.Duration;

public record TitleOptions(
    String title,
    String subtitle,
    Duration fadeIn,
    Duration stay,
    Duration fadeOut,
    Duration repeatInterval,
    Duration lifetime
) {
    public TitleOptions {
        title = title != null ? title : "";
        subtitle = subtitle != null ? subtitle : "";
        fadeIn = ActionBarOptions.valid(fadeIn);
        stay = ActionBarOptions.valid(stay);
        fadeOut = ActionBarOptions.valid(fadeOut);
        repeatInterval = ActionBarOptions.valid(repeatInterval);
        lifetime = ActionBarOptions.valid(lifetime);
    }
}
