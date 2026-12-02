package ru.privatenull.pnauth.bungee;

import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.chat.ComponentSerializer;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.message.MessageFormat;

@SuppressWarnings("deprecation")
public final class BungeeMessages {
    private BungeeMessages() {
    }

    public static BaseComponent component(String message, MessageFormat format) {
        return TextComponent.fromArray(components(message, format));
    }

    public static BaseComponent[] components(String message, MessageFormat format) {
        Component component = MessageComponents.deserialize(message, format);
        return ComponentSerializer.parse(MessageComponents.serializeJson(component));
    }

    public static Component adventureComponent(String message, MessageFormat format) {
        return MessageComponents.deserialize(message, format);
    }
}
