package ru.privatenull.pnauth.paper;

import ru.privatenull.pnauth.config.Config;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Paper/Folia side effects requested by shared authentication events. */
class PaperAuthActions implements AuthPlatformBridge {
    private final AuthMessages messages;
    private final ModuleContext module;
    private final Consumer<UUID> onAuthenticated;

    PaperAuthActions(
        AuthMessages messages,
        ModuleContext module,
        Consumer<UUID> onAuthenticated
    ) {
        this.messages = messages;
        this.module = module;
        this.onAuthenticated = onAuthenticated;
    }

    @Override
    public void authenticated(UUID uniqueId) {
        onAuthenticated.accept(uniqueId);
    }

    @Override
    public void authenticated(String username) {
        Player player = Bukkit.getPlayerExact(username);
        if (player != null) {
            onAuthenticated.accept(player.getUniqueId());
        }
    }

    @Override
    public boolean runAsPlayer(UUID uniqueId, String commandLine) {
        Player player = Bukkit.getPlayer(uniqueId);
        if (player == null) {
            return false;
        }
        schedule(player, () -> player.performCommand(commandLine));
        return true;
    }

    @Override
    public void loggedOut(UUID uniqueId) {
        disconnect(uniqueId, Config.TEXTS.COMMANDS.LOGOUT.DISCONNECT.text());
    }

    @Override
    public void accountDeleted(UUID uniqueId) {
        disconnect(uniqueId, Config.TEXTS.COMMANDS.UNREGISTER.DISCONNECT.text());
    }

    @Override
    public void accountDeleted(String username) {
        Player player = Bukkit.getPlayerExact(username);
        if (player != null) {
            schedule(player, () -> player.kick(component(Config.TEXTS.COMMANDS.UNREGISTER.DISCONNECT.text())));
        }
    }

    @Override
    public void broadcast(String message) {
        String rendered = Config.TEXTS.ADMIN.BROADCAST.MESSAGE.text(Map.of("message", message));
        for (Player player : Bukkit.getOnlinePlayers()) {
            schedule(player, () -> player.sendMessage(component(rendered)));
        }
    }

    private void disconnect(UUID uniqueId, String reason) {
        Player player = Bukkit.getPlayer(uniqueId);
        if (player != null) {
            schedule(player, () -> player.kick(component(reason)));
        }
    }

    private void schedule(Player player, Runnable action) {
        module.getTasks().schedule(
            TaskSpec.builder()
                .execution(TaskExecution.entity(player))
                .action(ctx -> action.run())
                .build()
        );
    }

    private Component component(String value) {
        return MessageComponents.deserialize(value, messages.format());
    }
}
