package ru.privatenull.pnauth.paper;

import ru.privatenull.pnauth.config.files.PaperFile;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.service.session.ClientTraits;
import ru.privatenull.pnauth.paper.listener.PaperAccessListener;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.ExtensionKernel;
import ru.privatenull.pnauth.api.PnAuthHandle;
import ru.privatenull.pnauth.command.AuthCommands;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.ConfigErrorNotice;
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.display.AuthDisplay;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.platform.PnAuthBootstrap;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsInventoryHider;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs;
import ru.privatenull.pnauth.ui.AuthUiCoordinator;
import ru.privatenull.pnauth.ui.AuthUiMessages;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import com.destroystokyo.paper.ClientOption;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import ru.privatenull.pnauth.config.HubConfigSync;
import ru.privatenull.pnauth.platform.StartupFailure;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsCaptchaMap;

/**
 * Paper/Folia runtime wiring for pnAuth.
 *
 * Uses the shared `PnAuthBootstrap` builder to keep initialization consistent across platforms.
 */
@SuppressWarnings("deprecation")
public class PnAuthPaperRuntime implements PnAuthHandle, Listener {
    private final JavaPlugin plugin;
    private PnAuthConfiguration configuration;
    private ModuleContext libraryContext;
    private Consumer<AuthApi> apiObserver = ignored -> {
    };

    private PnAuthBootstrap bootstrap;
    private AuthDisplay display;
    private AuthEnvironment platform;
    private PacketEventsPlayerDialogs dialogs;
    private PaperAccessListener accessListener;
    private PacketEventsInventoryHider inventoryHider;
    private AuthDeadlines deadlines;
    private AuthUiCoordinator uiCoordinator;
    private AutoCloseable commandRegistration;
    private AuthMessages runtimeMessages;
    private final ConcurrentHashMap<UUID, Location> originalLocations = new ConcurrentHashMap<>();

    public PnAuthPaperRuntime(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    private PnLogger log() {
        return Objects.requireNonNull(libraryContext).getLogger();
    }

    public PnAuthPaperRuntime library(ModuleContext context) {
        if (libraryContext != null) {
            throw new IllegalStateException("pnAuth module is already assigned");
        }
        // Настройки изменились в Hub: то же, что /pnauth reload.
        HubConfigSync.onChange(() -> reloadConfiguration(true));
        this.configuration = new PnAuthConfiguration(
            context.getConfigs(),
            plugin.getDataFolder().toPath().resolve("config.yml"),
            config -> {
            },
            context.getLogger(),
            true
        );
        this.libraryContext = context;
        return this;
    }

    public void observeApi(Consumer<AuthApi> observer) {
        this.apiObserver = observer != null ? observer : ignored -> {
        };
        this.apiObserver.accept(bootstrap != null ? bootstrap.authService : null);
    }

    public void onEnable() {
        onEnable(null);
    }

    public void onEnable(AuthConfig acceptedConfig) {
        if (gate != null) {
            HandlerList.unregisterAll(gate);
            gate = null;
        }
        try {
            Path dataFolder = plugin.getDataFolder().toPath();

            AuthConfig config = acceptedConfig != null ? acceptedConfig : configuration.load();
            StartupFailure.preflight(config.files().commands,
                id -> plugin.getServer().getPluginManager().getPlugin(id) != null,
                name -> false);

            AuthDisplay paperDisplay = new AuthDisplay(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext).getTasks(),
                true,
                config.messageFormat(),
                id -> plugin.getServer().getPlayer(id)
            );
            this.display = paperDisplay;

            PacketEventsPlayerDialogs paperDialogs = new PacketEventsPlayerDialogs(
                uniqueId -> plugin.getServer().getPlayer(uniqueId),
                log().with("component", "dialog-transport")
            );
            this.dialogs = paperDialogs;

            AuthEnvironment paperPlatform = new AuthEnvironment(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext),
                paperDialogs,
                paperDisplay,
                null,
                plugin.getServer().getName(),
                id -> plugin.getServer().getPlayer(id)
            );
            this.platform = paperPlatform;

            PnAuthBootstrap boot = PnAuthBootstrap.builder()
                .dataFolder(dataFolder)
                .configuration(config)
                .platform(paperPlatform)
                .display(paperDisplay)
                .dialogs(paperDialogs)
                .authBridge(messages -> new PaperAuthActions(
                    messages,
                    Objects.requireNonNull(libraryContext),
                    this::teleportAfterAuthentication
                ))
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);
            boot.authService.installClientInfo(uniqueId -> {
                Player player = plugin.getServer().getPlayer(uniqueId);
                if (player == null || player.getClientBrandName() == null) {
                    return null;
                }
                Map<String, String> traits = new LinkedHashMap<>();
                ClientTraits.put(traits, ClientTraits.VERSION, player::getProtocolVersion);
                ClientTraits.put(traits, ClientTraits.BRAND, player::getClientBrandName);
                ClientTraits.put(traits, ClientTraits.LANGUAGE, player::getLocale);
                ClientTraits.put(traits, ClientTraits.VIEW_DISTANCE, player::getClientViewDistance);
                ClientTraits.put(traits, ClientTraits.MAIN_HAND, player::getMainHand);
                ClientTraits.put(traits, ClientTraits.SKIN_PARTS,
                    () -> player.getClientOption(ClientOption.SKIN_PARTS).getRaw());
                return traits;
            });
            this.runtimeMessages = boot.messages;

            // Commands
            this.commandRegistration = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                (AuthCommands.ReloadAction) this::reloadConfiguration
            );

            AuthUiCoordinator ui = new AuthUiCoordinator(
                boot.authService,
                boot.commandService,
                boot.messages,
                config.files(),
                Config.SECURITY.PASSWORD.MAX_LENGTH,
                name -> name.equalsIgnoreCase(plugin.getServer().getName()),
                paperPlatform,
                new AuthUiMessages(boot.messages)
            );
            this.deadlines = new AuthDeadlines(boot.authService, boot.messages, config.files(), this::kickTimedOutPlayer)
                .fallbackKick((playerId, reason) -> {
                    Player player = plugin.getServer().getPlayer(playerId);
                    if (player != null) {
                        schedule(player, () -> {
                            if (player.isConnected()) {
                                player.kick(reason);
                            }
                        });
                    }
                });
            ui.mapView(new PacketEventsCaptchaMap(
                uniqueId -> plugin.getServer().getPlayer(uniqueId), false, log()));
            this.inventoryHider = Config.PAPER.BLOCK.HIDE_INVENTORY ? new PacketEventsInventoryHider(boot.authService, log()) : null;
            ui.connection(
                uniqueId -> {
                    Player player = plugin.getServer().getPlayer(uniqueId);
                    return player != null && player.getAddress() != null
                        ? player.getAddress().getAddress().getHostAddress() : null;
                },
                (uniqueId, reason) -> {
                    Player player = plugin.getServer().getPlayer(uniqueId);
                    if (player != null) {
                        schedule(player, () -> player.kick(reason));
                    }
                });
            this.uiCoordinator = ui;

            // Listeners
            plugin.getServer().getPluginManager().registerEvents(this, plugin);
            PaperAccessListener access = new PaperAccessListener(boot.authService);
            this.accessListener = access;
            plugin.getServer().getPluginManager().registerEvents(access, plugin);

            log().info("pnAuth enabled for Paper/Folia.");
        } catch (Exception | LinkageError failure) {
            fail(failure);
            return;
        }
    }

    @Override
    public void close() {
        apiObserver.accept(null);
        HandlerList.unregisterAll((Listener) this);
        if (accessListener != null) {
            HandlerList.unregisterAll(accessListener);
        }
        originalLocations.clear();
        if (inventoryHider != null) { inventoryHider.close(); inventoryHider = null; }
        if (deadlines != null) {
            deadlines.close();
            deadlines = null;
        }
        if (uiCoordinator != null) {
            uiCoordinator.close();
        }
        if (commandRegistration != null) {
            try {
                commandRegistration.close();
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        }
        if (display != null) {
            display.close();
        }
        if (dialogs != null) {
            dialogs.close();
        }
        if (bootstrap != null) {
            bootstrap.close();
        }
        uiCoordinator = null;
        commandRegistration = null;
        bootstrap = null;
        display = null;
        dialogs = null;
        platform = null;
        runtimeMessages = null;
    }

    /** Включиться наполовину нельзя: всё снимается, а вход закрывается. */
    private void fail(Throwable failure) {
        try {
            close();
        } catch (Exception cleanup) {
            failure.addSuppressed(cleanup);
        }
        gate = new ClosedGate();
        plugin.getServer().getPluginManager().registerEvents(gate, plugin);
        StartupFailure.report(Objects.requireNonNull(libraryContext).getMessages(),
            log(), plugin.getDataFolder().toPath(), failure);
    }

    /** Пока авторизации нет, на сервер не пускают никого. */
    public static final class ClosedGate implements Listener {
        @EventHandler(priority = EventPriority.HIGHEST)
        public void onPreLogin(AsyncPlayerPreLoginEvent event) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                Component.text(StartupFailure.PLAYER_MESSAGE));
        }
    }

    private ClosedGate gate;

    public synchronized String reloadConfiguration() {
        return reloadConfiguration(false);
    }

    public synchronized String reloadConfiguration(boolean fromConsole) {
        AuthMessages messagesBeforeReload = runtimeMessages;
        Path configFile = plugin.getDataFolder().toPath().resolve("config.yml");

        AuthConfig candidate;
        try {
            candidate = configuration.reload();
        } catch (Exception error) {
            ConfigErrorNotice.showReloadError(
                Objects.requireNonNull(libraryContext).getMessages(),
                log(),
                configFile,
                "/auth reload",
                error
            );
            if (fromConsole) {
                return "";
            }
            String detail = ConfigErrorNotice.cleanErrorMessage(error);
            if (messagesBeforeReload != null) {
                return messagesBeforeReload.text(Config.TEXTS.ADMIN.CONFIG.RELOAD.INVALID, Map.of("error", detail));
            }
            return "Конфигурация pnAuth не перезагружена: " + detail;
        }
        try {
            var waiting = bootstrap == null
                ? List.<Player>of() : plugin.getServer().getOnlinePlayers().stream()
                .filter(player -> !bootstrap.authService.isAuthenticated(player.getUniqueId()))
                .map(player -> (Player) player)
                .toList();
            close();
            onEnable(candidate);
            if (bootstrap == null) {
                // Кто не успел войти, не должен остаться на сервере без проверки.
                waiting.forEach(player -> schedule(player, () -> player.kick(Component.text(
                    StartupFailure.PLAYER_MESSAGE))));
                return fromConsole ? "" : "pnAuth не запустился, подробности в консоли.";
            }
            return Objects.requireNonNull(runtimeMessages).text(Config.TEXTS.ADMIN.CONFIG.RELOAD.SUCCESS);
        } catch (Exception error) {
            ConfigErrorNotice.showReloadError(
                Objects.requireNonNull(libraryContext).getMessages(),
                log(),
                configFile,
                "/auth reload",
                error
            );
            if (fromConsole) {
                return "";
            }
            String detail = ConfigErrorNotice.cleanErrorMessage(error);
            AuthMessages activeMessages = runtimeMessages != null ? runtimeMessages : messagesBeforeReload;
            if (activeMessages != null) {
                return activeMessages.text(Config.TEXTS.ADMIN.CONFIG.RELOAD.FAILED, Map.of("error", detail));
            }
            return "Не удалось применить конфигурацию pnAuth: " + detail;
        }
    }

    /** Раньше запрета чата: сообщение во время капчи — это ответ на неё. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCaptchaChat(AsyncChatEvent event) {
        AuthUiCoordinator coordinator = uiCoordinator;
        if (coordinator != null && coordinator.answerFromChat(event.getPlayer().getUniqueId(),
            PlainTextComponentSerializer.plainText().serialize(event.message()))) {
            event.setCancelled(true);
        }
    }

    /** Заморозка, баны по IP, лимиты аккаунтов, задержка перезахода и вид ника — до входа на сервер. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        PnAuthBootstrap active = bootstrap;
        if (active == null || event.getLoginResult()
            != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        String ip = event.getAddress().getHostAddress();
        int online = (int) Bukkit.getOnlinePlayers().stream()
            .filter(player -> player.getAddress() != null && player.getAddress().getAddress() != null
                && ip.equals(player.getAddress().getAddress().getHostAddress()))
            .count();
        String refusal;
        try {
            var decision = active.authService.checkAdmission(event.getName(), ip, online)
                .get(10, TimeUnit.SECONDS);
            if (decision.allowed()) {
                return;
            }
            refusal = active.proxyFlow.denialText(decision, event.getName());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
        } catch (ExecutionException | TimeoutException failure) {
            // Проверить нечем — не пускаем, как и на прокси.
            refusal = Config.TEXTS.LOGIN.ACCESS.DATABASE.text();
        }
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
            new AuthUiMessages(active.messages).renderText(refusal));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (bootstrap != null && !Bukkit.getServer().getOnlineMode()) {
            // Без online-mode ник лицензионного игрока может взять любой.
            bootstrap.authService.premiumVerifiable(false);
        }
        Player player = event.getPlayer();
        originalLocations.put(player.getUniqueId(), player.getLocation().clone());
        String ip = (player.getAddress() != null && player.getAddress().getAddress() != null)
            ? player.getAddress().getAddress().getHostAddress()
            : null;
        AuthUiCoordinator coordinator = uiCoordinator;
        PnAuthBootstrap activeBootstrap = bootstrap;
        AuthUiMessages renderer = new AuthUiMessages(Objects.requireNonNull(activeBootstrap).messages);
        activeBootstrap.authService.onJoin(player.getUniqueId(), player.getName(), ip)
            .whenComplete((status, error) -> {
                if (error != null || status == null || !player.isConnected()) {
                    return;
                }
                // Читаем выбранный вид из базы здесь, пока мы не в потоке игрока.
                activeBootstrap.messages.views().compact(player.getUniqueId());
                schedule(player, () -> {
                    if (!player.isConnected() || uiCoordinator != coordinator) {
                        return;
                    }
                    if (status != AuthStatus.AUTHENTICATED && deadlines != null) {
                        deadlines.start(player.getUniqueId(), player.getProtocolVersion());
                    }
                    boolean shown = coordinator != null
                        && coordinator.show(player.getUniqueId(), status, player.getProtocolVersion());
                    if (!shown && status != AuthStatus.AUTHENTICATED) {
                        var texts = Objects.requireNonNull(bootstrap).messages;
                        player.sendMessage(renderer.renderText(texts.welcome(status, player.getName(), player.getUniqueId())));
                    }
                });
            });
        tryTeleport(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        originalLocations.remove(event.getPlayer().getUniqueId());
        if (deadlines != null) {
            deadlines.cancel(event.getPlayer().getUniqueId());
        }
        if (uiCoordinator != null) {
            uiCoordinator.clearSession(event.getPlayer().getUniqueId());
        }
        if (bootstrap != null) {
            bootstrap.authService.onQuit(event.getPlayer().getUniqueId());
        }
    }

    public boolean isActive() {
        return bootstrap != null && bootstrap.authService != null;
    }

    @Override
    public AuthApi api() {
        if (bootstrap == null || bootstrap.authService == null) {
            throw new IllegalStateException("pnAuth is not enabled");
        }
        return bootstrap.authService;
    }

    @Override
    public ExtensionKernel kernel() {
        return api();
    }

    @Override
    public AuthEnvironment platform() {
        return platform;
    }

    @Override
    public NetworkProxy proxy() {
        return null;
    }

    private void schedule(Player player, Runnable action) {
        schedule(player, Duration.ZERO, action);
    }

    private void schedule(Player player, Duration delay, Runnable action) {
        Objects.requireNonNull(libraryContext).getTasks().schedule(
            TaskSpec.builder()
                .execution(TaskExecution.entity(player))
                .delay(delay)
                .action(ctx -> action.run())
                .build()
        );
    }

    private void tryTeleport(Player player) {
        PaperFile.Point point = Config.PAPER.WAITING_POINT;
        if (!point.ENABLED) {
            return;
        }
        World world = plugin.getServer().getWorld(point.WORLD);
        if (world == null) {
            log().warning("Paper authentication world is not loaded: " + point.WORLD);
            return;
        }
        Location target = new Location(
            world,
            point.X,
            point.Y,
            point.Z,
            point.YAW,
            point.PITCH
        );
        schedule(player, () -> player.teleportAsync(target));
    }

    private void kickTimedOutPlayer(UUID playerId) {
        Player player = plugin.getServer().getPlayer(playerId);
        AuthMessages messages = runtimeMessages;
        if (player == null || messages == null) {
            return;
        }
        schedule(player, () -> {
            if (player.isConnected()) {
                player.kick(MessageComponents.deserialize(Config.TEXTS.LOGIN.KICK.TIMEOUT.text(), messages.format()));
            }
        });
    }

    private void teleportAfterAuthentication(UUID playerId) {
        if (deadlines != null) {
            deadlines.cancel(playerId);
        }
        Player player = plugin.getServer().getPlayer(playerId);
        PaperFile.AfterLogin after = Config.PAPER.AFTER_LOGIN;
        if (player == null) {
            return;
        }
        if (inventoryHider != null) { schedule(player, player::updateInventory); }
        Location target = switch (after.destination()) {
            case ORIGINAL -> originalLocations.remove(playerId);
            case SPAWN -> {
                World world = plugin.getServer().getWorld(after.WORLD);
                yield world != null ? world.getSpawnLocation() : null;
            }
            case CUSTOM -> {
                World world = plugin.getServer().getWorld(after.WORLD);
                yield world != null
                    ? new Location(
                        world,
                        after.X,
                        after.Y,
                        after.Z,
                        after.YAW,
                        after.PITCH
                    )
                    : null;
            }
            case NONE -> null;
        };
        if (after.destination() != PaperFile.Destination.ORIGINAL) {
            originalLocations.remove(playerId);
        }
        if (target == null) {
            if (after.destination() != PaperFile.Destination.NONE) {
                log().warning("Paper success teleport destination is unavailable for " + player.getName() + ".");
            }
            return;
        }
        long ticks = Math.max((after.DELAY.toMillis() + 49L) / 50L, 1L);
        schedule(player, Duration.ofMillis(ticks * 50), () -> player.teleportAsync(target));
    }
}
