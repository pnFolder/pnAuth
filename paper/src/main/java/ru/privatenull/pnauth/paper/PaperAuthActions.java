package ru.privatenull.pnauth.paper;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageComponents;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Paper/Folia side effects requested by shared authentication events. */
class PaperAuthActions implements AuthPlatformBridge {
    private final Plugin plugin;
    private final AuthMessages messages;
    private final ModuleContext module;
    private final Consumer<UUID> onAuthenticated;

    PaperAuthActions(
        Plugin plugin,
        AuthMessages messages,
        ModuleContext module,
        Consumer<UUID> onAuthenticated
    ) {
        this.plugin = plugin;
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
    public void loggedOut(UUID uniqueId) {
        disconnect(uniqueId, messages.text("logout.disconnect"));
    }

    @Override
    public void accountDeleted(UUID uniqueId) {
        disconnect(uniqueId, messages.text("unregister.disconnect"));
    }

    @Override
    public void accountDeleted(String username) {
        Player player = Bukkit.getPlayerExact(username);
        if (player != null) {
            schedule(player, () -> player.kick(component(messages.text("unregister.disconnect"))));
        }
    }

    @Override
    public void broadcast(String message) {
        String rendered = messages.text("broadcast.message", Map.of("message", message));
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
