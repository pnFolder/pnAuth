package ru.privatenull.pnauth.display.model;

import java.time.Duration;

public record ActionBarOptions(String text, Duration refreshInterval, Duration lifetime) {
    public ActionBarOptions {
        text = text != null ? text : "";
        refreshInterval = valid(refreshInterval);
        lifetime = valid(lifetime);
    }

    public static ActionBarOptions once(String text) {
        return new ActionBarOptions(text, Duration.ZERO, Duration.ZERO);
    }

    /** Отрицательная или пустая длительность считается нулевой. */
    static Duration valid(Duration value) {
        return (value == null || value.isNegative()) ? Duration.ZERO : value;
    }
}
