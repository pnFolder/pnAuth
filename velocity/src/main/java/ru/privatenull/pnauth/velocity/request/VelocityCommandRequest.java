package ru.privatenull.pnauth.velocity.request;

import ru.privatenull.pnauth.velocity.VelocityMessages;

import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.proxy.Player;
import ru.privatenull.pnauth.flow.request.CommandRequest;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.UUID;

/** Команда игрока на Velocity. */
public class VelocityCommandRequest implements CommandRequest {
    private final CommandExecuteEvent event;
    private final Player player;
    private final MessageFormat messageFormat;
    private final UUID uniqueId;
    private final String commandLine;

    public VelocityCommandRequest(CommandExecuteEvent event, Player player, MessageFormat messageFormat) {
        this.event = event;
        this.player = player;
        this.messageFormat = messageFormat;
        this.uniqueId = player.getUniqueId();
        this.commandLine = event.getCommand();
    }

    @Override
    public UUID getUniqueId() {
        return uniqueId;
    }

    @Override
    public String getCommandLine() {
        return commandLine;
    }

    @Override
    public void deny(String message) {
        event.setResult(CommandExecuteEvent.CommandResult.denied());
        player.sendMessage(VelocityMessages.component(message, messageFormat));
    }
}
