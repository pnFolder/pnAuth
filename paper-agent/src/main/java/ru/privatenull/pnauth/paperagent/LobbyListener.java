package ru.privatenull.pnauth.paperagent;

import java.util.logging.Level;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

/**
 * Делает поднятый мир витриной для лобби, не игровым сервером: игроки ничего не ломают, не строят, не
 * командуют и не видят друг друга. Один раз на загрузке мира ставит спавн, время/погоду и схематику.
 */
final class LobbyListener implements Listener {
    private final LobbyAgentPlugin plugin;
    private final LobbyAgentConfig config;
    private Location spawn;

    LobbyListener(LobbyAgentPlugin plugin, LobbyAgentConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (spawn != null) {
            // Пустой мир-генератор создаёт ровно один мир; второй — это уже ошибка конфигурации.
            plugin.getLogger().warning("Загрузился второй мир (" + event.getWorld().getName() + "), пропускаю настройку");
            return;
        }
        spawn = new Location(event.getWorld(), 0.5, 65.0, 0.5, 180.0f, 0.0f);
        event.getWorld().setAutoSave(false);
        applyTime(event.getWorld());
        event.getWorld().setGameRule(GameRule.DO_WEATHER_CYCLE, config.weather());
        event.getWorld().setGameRule(GameRule.DO_MOB_SPAWNING, false);
        if (config.schematic() != null) {
            try {
                SchematicPaste.paste(event.getWorld(), spawn, config.schematic());
            } catch (Exception broken) {
                plugin.getLogger().log(Level.SEVERE, "Не удалось вставить схематику " + config.schematic(), broken);
            }
        }
        plugin.getLogger().info("Лобби готово");
    }

    private void applyTime(org.bukkit.World world) {
        long ticks = switch (config.time()) {
            case "day" -> 1000L;
            case "noon" -> 6000L;
            case "night" -> 13000L;
            case "midnight" -> 18000L;
            default -> parseTicks(config.time());
        };
        world.setTime(ticks);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
    }

    private long parseTicks(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException notANumber) {
            return 1000L;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (!other.equals(player)) {
                player.hidePlayer(plugin, other);
                other.hidePlayer(plugin, player);
            }
        }
        if (spawn != null) {
            player.teleport(spawn);
        }
        if (config.book()) {
            player.getInventory().addItem(instructionBook());
        }
        event.setJoinMessage(null);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        event.setQuitMessage(null);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.setCancelled(true);
        Player player = event.getEntity();
        player.setHealth(player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue());
        if (spawn != null) {
            player.teleport(spawn);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Player player) {
            event.setCancelled(true);
            if (spawn != null) {
                player.teleport(spawn);
            }
        } else {
            entity.remove();
        }
    }

    @EventHandler
    public void onSpawn(EntitySpawnEvent event) {
        event.setCancelled(!(event.getEntity() instanceof Player));
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        boolean readingBook = config.book() && event.getItem() != null && event.getItem().getType() == Material.WRITTEN_BOOK;
        event.setCancelled(!readingBook);
        if (readingBook) {
            event.setUseItemInHand(Event.Result.ALLOW);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        event.setCancelled(true);
    }

    private ItemStack instructionBook() {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.setTitle("Добро пожаловать");
        meta.setAuthor("pnAuth");
        meta.addPage("Это лобби, в котором проходит вход. После входа вы попадёте на игровой сервер.");
        book.setItemMeta(meta);
        return book;
    }
}
