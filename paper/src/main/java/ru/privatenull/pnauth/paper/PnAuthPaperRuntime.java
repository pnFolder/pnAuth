package ru.privatenull.pnauth.paper;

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
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.config.settings.PaperSettings;
import ru.privatenull.pnauth.display.AuthDisplay;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.platform.PnAuthBootstrap;
import ru.privatenull.pnauth.platform.adapter.DeferredAuthBridgeAdapter;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs;
import ru.privatenull.pnauth.ui.AuthUiCoordinator;
import ru.privatenull.pnauth.ui.AuthUiMessages;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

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
    private PaperSettings paperSettings;
    private PaperAccessListener accessListener;
    private AuthUiCoordinator uiCoordinator;
    private AutoCloseable commandRegistration;
    private AuthMessages runtimeMessages;
    private final ConcurrentHashMap<UUID, Location> originalLocations = new ConcurrentHashMap<>();

    private PnAuthPaperRuntime(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private PnLogger log() {
        return Objects.requireNonNull(libraryContext).getLogger();
    }

    public PnAuthPaperRuntime library(ModuleContext context) {
        if (libraryContext != null) {
            throw new IllegalStateException("pnAuth module is already assigned");
        }
        this.configuration = new PnAuthConfiguration(
            context.getConfigs(),
            plugin.getDataFolder().toPath().resolve("config.yml"),
            context.getLogger()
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
        try {
            Path dataFolder = plugin.getDataFolder().toPath();

            AuthConfig config = acceptedConfig != null ? acceptedConfig : configuration.load();
            this.paperSettings = config.paper();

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

            AuthMessages messages = AuthMessages.load(
                dataFolder.resolve("messages"),
                config.locale(),
                config.messageFormat()
            );

            // Paper side-effects requested by shared authentication events
            PaperAuthActions actions = new PaperAuthActions(
                plugin,
                messages,
                Objects.requireNonNull(libraryContext),
                this::teleportAfterAuthentication
            );
            DeferredAuthBridgeAdapter bridge = new DeferredAuthBridgeAdapter();
            bridge.bind(actions);

            PnAuthBootstrap boot = PnAuthBootstrap.builder()
                .dataFolder(dataFolder)
                .configuration(config)
                .platform(paperPlatform)
                .display(paperDisplay)
                .dialogs(paperDialogs)
                .authBridge(bridge)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);
            this.runtimeMessages = boot.messages;

            // Commands
            this.commandRegistration = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                this::reloadConfiguration
            );

            AuthUiCoordinator ui = new AuthUiCoordinator(
                boot.authService,
                boot.commandService,
                boot.messages,
                config.features(),
                config.processingTitle(),
                config.security().maxPasswordLength(),
                name -> name.equalsIgnoreCase(plugin.getServer().getName()),
                paperPlatform,
                new AuthUiMessages(boot.messages)
            );
            this.uiCoordinator = ui;

            // Listeners
            plugin.getServer().getPluginManager().registerEvents(this, plugin);
            PaperAccessListener access = new PaperAccessListener(boot.authService, config.paper());
            this.accessListener = access;
            plugin.getServer().getPluginManager().registerEvents(access, plugin);

            log().info("pnAuth enabled for Paper/Folia.");
        } catch (Exception exception) {
            log().with("component", "startup").critical("pnAuth could not be initialized", exception);
            throw new IllegalStateException("pnAuth could not be initialized", exception);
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

    public synchronized String reloadConfiguration() {
        AuthMessages messagesBeforeReload = runtimeMessages;

        AuthConfig candidate;
        try {
            candidate = configuration.reload();
        } catch (Exception error) {
            if (messagesBeforeReload != null) {
                String detail = error.getMessage() != null ? error.getMessage() : "ошибка проверки";
                return messagesBeforeReload.text("config.reload.invalid", Map.of("error", detail));
            }
            return "Конфигурация pnAuth не перезагружена.";
        }
        try {
            close();
            onEnable(candidate);
            return Objects.requireNonNull(runtimeMessages).text("config.reload.success");
        } catch (Exception error) {
            log().with("component", "reload").error("pnAuth reload failed", error);
            AuthMessages activeMessages = runtimeMessages != null ? runtimeMessages : messagesBeforeReload;
            if (activeMessages != null) {
                String detail = error.getMessage() != null ? error.getMessage() : "неизвестная ошибка";
                return activeMessages.text("config.reload.failed", Map.of("error", detail));
            }
            return "Не удалось применить конфигурацию pnAuth.";
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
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
                schedule(player, () -> {
                    if (!player.isConnected() || uiCoordinator != coordinator) {
                        return;
                    }
                    boolean shown = coordinator != null
                        && coordinator.show(player.getUniqueId(), status, player.getProtocolVersion());
                    if (!shown && status != AuthStatus.AUTHENTICATED) {
                        player.sendMessage(renderer.renderText(Objects.requireNonNull(bootstrap).messages.prompt(status)));
                    }
                });
            });
        tryTeleport(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        originalLocations.remove(event.getPlayer().getUniqueId());
        if (uiCoordinator != null) {
            uiCoordinator.clearSession(event.getPlayer().getUniqueId());
        }
        if (bootstrap != null) {
            bootstrap.authService.onQuit(event.getPlayer().getUniqueId());
        }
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
        PaperSettings settings = paperSettings;
        if (settings == null || !settings.teleportEnabled()) {
            return;
        }
        World world = plugin.getServer().getWorld(settings.world());
        if (world == null) {
            log().warning("Paper authentication world is not loaded: " + settings.world());
            return;
        }
        Location target = new Location(
            world,
            settings.x(),
            settings.y(),
            settings.z(),
            settings.yaw(),
            settings.pitch()
        );
        schedule(player, () -> player.teleportAsync(target));
    }

    private void teleportAfterAuthentication(UUID playerId) {
        Player player = plugin.getServer().getPlayer(playerId);
        PaperSettings settings = paperSettings;
        if (player == null || settings == null) {
            return;
        }
        Location target = switch (settings.successDestination()) {
            case ORIGINAL -> originalLocations.remove(playerId);
            case SPAWN -> {
                World world = plugin.getServer().getWorld(settings.successWorld());
                yield world != null ? world.getSpawnLocation() : null;
            }
            case CUSTOM -> {
                World world = plugin.getServer().getWorld(settings.successWorld());
                yield world != null
                    ? new Location(
                        world,
                        settings.successX(),
                        settings.successY(),
                        settings.successZ(),
                        settings.successYaw(),
                        settings.successPitch()
                    )
                    : null;
            }
            case NONE -> null;
        };
        if (settings.successDestination() != PaperSettings.SuccessDestination.ORIGINAL) {
            originalLocations.remove(playerId);
        }
        if (target == null) {
            if (settings.successDestination() != PaperSettings.SuccessDestination.NONE) {
                log().warning("Paper success teleport destination is unavailable for " + player.getName() + ".");
            }
            return;
        }
        long ticks = Math.max((settings.successDelayMillis() + 49L) / 50L, 1L);
        schedule(player, Duration.ofMillis(ticks * 50), () -> player.teleportAsync(target));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private JavaPlugin plugin;

        public Builder plugin(JavaPlugin plugin) {
            this.plugin = plugin;
            return this;
        }

        public PnAuthPaperRuntime build() {
            JavaPlugin p = this.plugin;
            if (p == null) {
                throw new IllegalStateException("plugin must be specified");
            }
            return new PnAuthPaperRuntime(p);
        }
    }
}
