package ru.privatenull.pnauth.paperagent;

import java.util.List;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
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
 * Написано под API 1.8.8: всё новее проверяется по {@link ServerVersion} или берётся через reflection.
 */
final class LobbyListener implements Listener {
    private final LobbyAgentPlugin plugin;
    private final LobbyAgentConfig config;
    private Location spawn;
    private volatile boolean schematicPasted;

    LobbyListener(LobbyAgentPlugin plugin, LobbyAgentConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        World world = event.getWorld();
        if (spawn != null) {
            // Мир лобби один; следующие (Незер, Энд) не настраиваем.
            plugin.getLogger().warning("Загрузился ещё мир (" + world.getName() + "), пропускаю настройку");
            return;
        }
        spawn = new Location(world, config.spawnX(), config.spawnY(), config.spawnZ(), config.spawnYaw(), config.spawnPitch());
        world.setAutoSave(false);
        applyTime(world);
        world.setGameRuleValue("doWeatherCycle", Boolean.toString(config.weather()));
        world.setGameRuleValue("doMobSpawning", Boolean.toString(config.rules().mobs()));
        pasteSchematic(world);
        plugin.getLogger().info("Лобби готово");
    }

    /** Вставлена ли схематика: сообщается прокси при знакомстве. */
    boolean schematicPasted() {
        return schematicPasted;
    }

    /** Правила изменились на ходу: что применялось один раз при загрузке мира, применяем заново. */
    void rulesChanged() {
        if (spawn == null) {
            return;
        }
        spawn.getWorld().setGameRuleValue("doMobSpawning", Boolean.toString(config.rules().mobs()));
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            applyGameMode(player);
        }
    }

    private void pasteSchematic(World world) {
        if (config.schematic() == null) {
            return;
        }
        if (!ServerVersion.supportsSchematics()) {
            plugin.getLogger().warning("Схематика " + config.schematic() + " не вставлена: она работает только на "
                + "Minecraft 1.13 и новее, а здесь 1." + ServerVersion.minor() + ". Лобби останется пустым.");
            return;
        }
        if (plugin.getServer().getPluginManager().getPlugin("WorldEdit") == null) {
            plugin.getLogger().warning("Схематика " + config.schematic() + " не вставлена: на сервере нет WorldEdit.");
            return;
        }
        try {
            SchematicPaster paster = SchematicPaster.load();
            if (paster == null) {
                plugin.getLogger().warning("Схематика " + config.schematic() + " не вставлена: не загрузился WorldEdit.");
                return;
            }
            paster.paste(world, config.schematic());
            schematicPasted = true;
        } catch (Exception | LinkageError broken) {
            plugin.getLogger().log(Level.SEVERE, "Не удалось вставить схематику " + config.schematic(), broken);
        }
    }

    private void applyTime(World world) {
        long ticks;
        switch (config.time()) {
            case "day":
                ticks = 1000L;
                break;
            case "noon":
                ticks = 6000L;
                break;
            case "night":
                ticks = 13000L;
                break;
            case "midnight":
                ticks = 18000L;
                break;
            default:
                ticks = parseTicks(config.time());
        }
        world.setTime(ticks);
        world.setGameRuleValue("doDaylightCycle", Boolean.toString(!config.lockTime()));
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
            if (!config.rules().seeEachOther() && !other.equals(player)) {
                Visibility.hide(plugin, player, other);
                Visibility.hide(plugin, other, player);
            }
        }
        if (spawn != null) {
            player.teleport(spawn);
        }
        if (!config.bookPages().isEmpty()) {
            player.getInventory().addItem(instructionBook(config.bookPages()));
        }
        applyGameMode(player);
        if (!config.rules().joinMessages()) {
            event.setJoinMessage(null);
        }
    }

    private void applyGameMode(Player player) {
        String mode = config.rules().gameMode();
        if (mode.isEmpty()) {
            return;
        }
        try {
            player.setGameMode(org.bukkit.GameMode.valueOf(mode));
        } catch (IllegalArgumentException unknown) {
            plugin.getLogger().warning("rules.game-mode: неизвестный режим '" + mode + "'");
        }
    }

    @EventHandler
    public void onHunger(org.bukkit.event.entity.FoodLevelChangeEvent event) {
        if (!config.rules().hunger()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (!config.rules().joinMessages()) {
            event.setQuitMessage(null);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        // Смерть отменить нельзя: игрок воскресает сразу на спавне, а сообщение о смерти не показывается.
        event.setDeathMessage(null);
        event.setKeepInventory(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        Player player = event.getEntity();
        plugin.getServer().getScheduler().runTask(plugin, new Runnable() {
            @Override
            public void run() {
                player.spigot().respawn();
                if (spawn != null) {
                    player.teleport(spawn);
                }
            }
        });
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Player) {
            event.setCancelled(!config.rules().damage());
            // Падение и огонь просто не наносят урона; вернуть на спавн нужно только упавшему в бездну.
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID && spawn != null) {
                entity.teleport(spawn);
            }
        } else if (!config.rules().mobs()) {
            entity.remove();
        }
    }

    @EventHandler
    public void onSpawn(EntitySpawnEvent event) {
        event.setCancelled(!config.rules().mobs() && !(event.getEntity() instanceof Player));
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        boolean readingBook = !config.bookPages().isEmpty() && event.getItem() != null
            && event.getItem().getType() == Material.WRITTEN_BOOK;
        event.setCancelled(!config.rules().interact() && !readingBook);
        if (readingBook) {
            event.setUseItemInHand(Event.Result.ALLOW);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        event.setCancelled(!config.rules().build());
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        event.setCancelled(!config.rules().build());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        event.setCancelled(!config.rules().drop());
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        event.setCancelled(!config.rules().commandAllowed(event.getMessage()));
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        event.setCancelled(!config.rules().chat());
    }

    private ItemStack instructionBook(List<String> pages) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        meta.setTitle("Добро пожаловать");
        meta.setAuthor("pnAuth");
        for (String page : pages) {
            meta.addPage(page);
        }
        book.setItemMeta(meta);
        return book;
    }
}
