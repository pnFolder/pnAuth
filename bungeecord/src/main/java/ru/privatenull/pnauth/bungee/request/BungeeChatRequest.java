package ru.privatenull.pnauth.bungee.request;

import ru.privatenull.pnauth.bungee.BungeeMessages;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.ChatEvent;
import ru.privatenull.pnauth.flow.request.ChatRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.UUID;

/** Сообщение в чат или команда игрока на BungeeCord. */
@SuppressWarnings("deprecation")
public class BungeeChatRequest implements ChatRequest {
    private final ChatEvent event;
    private final ProxiedPlayer sender;
    private final MessageFormat messageFormat;
    private final UUID uniqueId;
    private final String message;
    private final boolean isCommand;

    public BungeeChatRequest(ChatEvent event, ProxiedPlayer sender, MessageFormat messageFormat) {
        this.event = event;
        this.sender = sender;
        this.messageFormat = messageFormat;
        this.uniqueId = sender.getUniqueId();
        this.message = event.getMessage();
        this.isCommand = event.isCommand();
    }

    @Override
    public UUID getUniqueId() {
        return uniqueId;
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public boolean isCommand() {
        return isCommand;
    }

    @Override
    public void deny(String message) {
        event.setCancelled(true);
        sender.sendMessage(BungeeMessages.components(message, messageFormat));
    }
}
