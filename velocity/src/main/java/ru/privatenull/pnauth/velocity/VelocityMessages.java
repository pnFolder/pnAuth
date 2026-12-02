package ru.privatenull.pnauth.velocity;

import net.kyori.adventure.text.Component;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.message.MessageFormat;

public final class VelocityMessages {
    private VelocityMessages() {
    }

    public static Component component(String message) {
        return component(message, MessageFormat.LEGACY);
    }

    public static Component component(String message, MessageFormat format) {
        return MessageComponents.deserialize(message, format);
    }
}
