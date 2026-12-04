package ru.privatenull.pnauth.paper.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.command.CommandRoots;
import ru.privatenull.pnauth.config.settings.PaperSettings;

import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import ru.privatenull.pnauth.command.UiCommand;

/** Запрещает неавторизованным игрокам на Paper/Folia действия в мире до входа. */
public class PaperAccessListener implements Listener {
    private static final Set<String> ALLOWED_COMMANDS = Set.of(
        "auth", "pnauth", "register", "reg", "login", "l", "totp", "2fa", "status", "pnauthmenu", CommandRoots.CAPTCHA
    );

    private final AuthApi auth;
    private final PaperSettings settings;

    public PaperAccessListener(AuthApi auth, PaperSettings settings) {
        this.auth = auth;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.hasChangedPosition()) {
            cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.MOVEMENT);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.INTERACTION);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.BREAKING);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.PLACING);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventory(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            cancelIfUnauthenticated(event, player.getUniqueId(), Restriction.INVENTORY);
        }
    }

    // Свой инвентарь не вызывает InventoryOpenEvent: выбрасывать и перекладывать вещи запрещаем отдельно.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.INVENTORY);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        cancelIfUnauthenticated(event, event.getWhoClicked().getUniqueId(), Restriction.INVENTORY);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.INVENTORY);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            cancelIfUnauthenticated(event, player.getUniqueId(), Restriction.INVENTORY);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.INTERACTION);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            cancelIfUnauthenticated(event, player.getUniqueId(), Restriction.INTERACTION);
        }
        if (event instanceof EntityDamageByEntityEvent attack
            && attack.getDamager() instanceof Player attacker) {
            cancelIfUnauthenticated(event, attacker.getUniqueId(), Restriction.INTERACTION);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.CHAT);
    }

    @EventHandler
    public void onCommandList(PlayerCommandSendEvent event) {
        // Список содержит и имена вида «плагин:команда».
        event.getCommands().removeIf(name -> UiCommand.NAME
            .equals(name.substring(name.indexOf(':') + 1)));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!isAllowedCommand(event.getMessage())) {
            cancelIfUnauthenticated(event, event.getPlayer().getUniqueId(), Restriction.COMMAND);
        }
    }

    private void cancelIfUnauthenticated(Cancellable event, UUID playerId, Restriction restriction) {
        if (restriction.enabled(settings) && auth.status(playerId) != AuthStatus.AUTHENTICATED) {
            event.setCancelled(true);
        }
    }

    private static boolean isAllowedCommand(String message) {
        for (String root : ALLOWED_COMMANDS) {
            if (CommandRoots.isExactRoot(message, root)) {
                return true;
            }
        }
        return false;
    }

    private enum Restriction {
        MOVEMENT(PaperSettings::blockMovement),
        INTERACTION(PaperSettings::blockInteraction),
        BREAKING(PaperSettings::blockBreaking),
        PLACING(PaperSettings::blockPlacing),
        INVENTORY(PaperSettings::blockInventory),
        CHAT(PaperSettings::blockChat),
        COMMAND(PaperSettings::blockCommands);

        private final Predicate<PaperSettings> check;

        Restriction(Predicate<PaperSettings> check) {
            this.check = check;
        }

        private boolean enabled(PaperSettings settings) {
            return check.test(settings);
        }
    }
}
