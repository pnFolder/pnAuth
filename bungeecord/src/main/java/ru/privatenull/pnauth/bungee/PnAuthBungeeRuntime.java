package ru.privatenull.pnauth.bungee;

import ru.privatenull.pnauth.routing.ServerHealth;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.service.session.ClientTraits;
import com.github.retrooper.packetevents.PacketEvents;
import net.md_5.bungee.api.ProxyServer;
import ru.privatenull.pnauth.flow.OnlinePresence;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.ExtensionKernel;
import ru.privatenull.pnauth.api.PnAuthHandle;
import ru.privatenull.pnauth.bungee.listener.BungeeAuthListener;
import ru.privatenull.pnauth.command.AuthCommands;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.ConfigErrorNotice;
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap;
import ru.privatenull.pnauth.display.AuthDisplay;
import ru.privatenull.pnauth.flow.ProxyAuthActions;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.platform.PnAuthBootstrap;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsMovementBlocker;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.event.LoginEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;
import ru.privatenull.pnauth.config.HubConfigSync;
import ru.privatenull.pnauth.platform.StartupFailure;

/**
 * Жизненный цикл и wiring pnAuth на BungeeCord.
 */
@SuppressWarnings("deprecation")
public class PnAuthBungeeRuntime implements PnAuthHandle {
    private final PnAuthBungeePlugin plugin;
    private final ProxyServer proxyServer;
    private PnAuthConfiguration configuration;
    private ModuleContext libraryContext;
    private Consumer<AuthApi> apiObserver = ignored -> {
    };

    private PnAuthBootstrap bootstrap;
    private AuthCommands commandRegistrar;
    private BungeeAuthListener listener;
    private AuthDisplay playerDisplay;
    private PacketEventsPlayerDialogs playerDialogs;
    private PacketEventsMovementBlocker movementBlocker;
    private AuthEnvironment platform;
    private NetworkProxy proxyAdapter;
    private boolean dependencyReady;

    public PnAuthBungeeRuntime(PnAuthBungeePlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.proxyServer = plugin.getProxy();
        // Оборванного игрока BungeeCord отключает по timeout: ник не освобождается раньше.
        OnlinePresence.proxyTimeout(
            Duration.ofMillis(proxyServer.getConfig().getTimeout()));
    }

    /** Пинг сервера: версия и заполненность. Причину отказа BungeeCord плагину не отдаёт. */
    private CompletionStage<ProxyAuthActions.Probe> probeBackend(
        UUID playerId, String serverName) {
        CompletableFuture<ProxyAuthActions.Probe> result =
            new CompletableFuture<>();
        ProxiedPlayer player = proxyServer.getPlayer(playerId);
        ServerInfo server = proxyServer.getServerInfo(serverName);
        if (player == null || server == null) {
            result.complete(null);
            return result;
        }
        int client = player.getPendingConnection().getVersion();
        server.ping((ping, error) -> {
            if (error != null || ping == null || ping.getVersion() == null) {
                result.complete(new ProxyAuthActions.Probe(false, "", 0, "", client, 0, 0));
                return;
            }
            result.complete(new ProxyAuthActions.Probe(true,
                ping.getVersion().getName(), ping.getVersion().getProtocol(), "protocol " + client, client,
                ping.getPlayers() == null ? 0 : ping.getPlayers().getOnline(),
                ping.getPlayers() == null ? 0 : ping.getPlayers().getMax()));
        });
        return result;
    }

    private PnLogger log() {
        return Objects.requireNonNull(libraryContext).getLogger();
    }

    public PnAuthBungeeRuntime library(ModuleContext context) {
        if (libraryContext != null) {
            throw new IllegalStateException("pnAuth module is already assigned");
        }
        // Настройки изменились в Hub: то же, что /pnauth reload.
        HubConfigSync.onChange(() -> reloadConfiguration(true));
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

    public boolean onLoad() {
        try {
            PacketEventsBootstrap.Result result = PacketEventsBootstrap.ensure(
                PacketEventsBootstrap.Platform.BUNGEECORD,
                plugin.getDataFolder().toPath(),
                plugin.getDataFolder().toPath().getParent(),
                message -> plugin.getLogger().info(message)
            );
            if (result == PacketEventsBootstrap.Result.INSTALLED_RESTART_REQUIRED) {
                PacketEventsBootstrap.logRestartNotice(PacketEventsBootstrap.Platform.BUNGEECORD, plugin.getLogger()::warning);
                proxyServer.stop("PacketEvents installed by pnAuth; restart the proxy");
                return false;
            }
            dependencyReady = PacketEvents.getAPI() != null && PacketEvents.getAPI().isLoaded();
            if (!dependencyReady) {
                throw new IllegalStateException("PacketEvents is not loaded; update or reinstall PacketEvents");
            }
            return true;
        } catch (Exception exception) {
            // Скажем об этом при включении, когда будет чем: и закроем вход.
            dependencyFailure = exception;
            return true;
        }
    }

    public void onEnable() {
        onEnable(null, null);
    }

    public void onEnable(LimboServer retainedLimbo, AuthConfig acceptedConfig) {
        if (gate != null) {
            proxyServer.getPluginManager().unregisterListener(gate);
            gate = null;
        }
        if (dependencyFailure != null) {
            fail(dependencyFailure, retainedLimbo);
            return;
        }
        if (!dependencyReady && dependencyFailure == null) {
            return;
        }
        try {
            Path dataFolder = plugin.getDataFolder().toPath();

            AuthConfig config = acceptedConfig != null ? acceptedConfig : configuration.load();
            if (acceptedConfig == null) {
                validateServerTargets(config);
            }
            StartupFailure.preflight(config.files().commands,
                id -> proxyServer.getPluginManager().getPlugin(id) != null,
                name -> proxyServer.getPluginManager().getCommands().stream()
                    .anyMatch(entry -> entry.getKey().equalsIgnoreCase(name)));

            AuthDisplay display = new AuthDisplay(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext).getTasks(),
                false,
                config.messageFormat()
            );
            this.playerDisplay = display;

            PacketEventsPlayerDialogs dialogs = new PacketEventsPlayerDialogs(
                proxyServer::getPlayer,
                log().with("component", "dialog-transport")
            );
            this.playerDialogs = dialogs;

            NetworkProxy proxyFacade = Objects.requireNonNull(
                PnLibraryProvider.get().getProxy(),
                "pnLibrary proxy API is unavailable"
            );
            this.proxyAdapter = proxyFacade;

            AuthEnvironment bungeePlatform = new AuthEnvironment(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext),
                dialogs,
                display,
                proxyFacade,
                ""
            );
            this.platform = bungeePlatform;

            PnAuthBootstrap boot = PnAuthBootstrap.builder()
                .dataFolder(dataFolder)
                .configuration(config)
                .platform(bungeePlatform)
                .display(display)
                .dialogs(dialogs)
                .proxy(proxyFacade)
                .authBridge(messages -> new ProxyAuthActions(
                    proxyFacade,
                    messages,
                    uniqueId -> {
                        ProxiedPlayer player = proxyServer.getPlayer(uniqueId);
                        if (player == null || player.getPendingConnection().getVirtualHost() == null) {
                            return null;
                        }
                        return player.getPendingConnection().getVirtualHost().getHostString();
                    }
                ).refusals(null, this::probeBackend)
                    .commands((uniqueId, line) -> {
                        ProxiedPlayer player = proxyServer.getPlayer(uniqueId);
                        return player != null && proxyServer.getPluginManager().dispatchCommand(player, line);
                    }))
                .retainedLimbo(retainedLimbo)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);
            boot.authService.installClientInfo(uniqueId -> {
                ProxiedPlayer player = proxyServer.getPlayer(uniqueId);
                // Язык появляется вместе с пакетом настроек клиента.
                if (player == null || player.getServer() == null || player.getLocale() == null) {
                    return null;
                }
                Map<String, String> traits = new LinkedHashMap<>();
                ClientTraits.put(traits, ClientTraits.VERSION, () -> player.getPendingConnection().getVersion());
                ClientTraits.put(traits, ClientTraits.LANGUAGE, player::getLocale);
                ClientTraits.put(traits, ClientTraits.VIEW_DISTANCE, player::getViewDistance);
                ClientTraits.put(traits, ClientTraits.MAIN_HAND, player::getMainHand);
                ClientTraits.put(traits, ClientTraits.SKIN_PARTS, () -> {
                    var skin = player.getSkinParts();
                    return "" + skin.hasCape() + skin.hasJacket() + skin.hasLeftSleeve() + skin.hasRightSleeve()
                        + skin.hasLeftPants() + skin.hasRightPants() + skin.hasHat();
                });
                ClientTraits.put(traits, ClientTraits.ADDRESS, () -> player.getPendingConnection().getVirtualHost() == null
                    ? null : player.getPendingConnection().getVirtualHost().getHostString());
                return traits;
            });

            this.commandRegistrar = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                (AuthCommands.ReloadAction) this::reloadConfiguration
            );

            this.listener = new BungeeAuthListener(
                proxyServer,
                plugin,
                boot.authService,
                boot.commandService,
                boot.messages,
                config,
                boot.proxyFlow,
                bungeePlatform
            );
            proxyServer.getPluginManager().registerListener(plugin, listener);
            this.movementBlocker = new PacketEventsMovementBlocker(
                boot.authService,
                Config.MAIN.BEFORE_LOGIN.BLOCK_MOVEMENT,
                log().with("component", "movement-blocker")
            );

            log().info("pnAuth enabled for BungeeCord via NetworkProxy architecture.");
        } catch (Exception | LinkageError failure) {
            fail(failure, retainedLimbo);
            return;
        }
    }

    @Override
    public void close() {
        shutdownComponents(false);
    }

    /** Включиться наполовину нельзя: всё снимается, а вход закрывается. */
    private void fail(Throwable failure, LimboServer retainedLimbo) {
        boolean built = bootstrap != null;
        try {
            shutdownComponents(false);
            if (!built && retainedLimbo != null) {
                retainedLimbo.close();
            }
        } catch (Exception cleanup) {
            failure.addSuppressed(cleanup);
        }
        gate = new ClosedGate();
        proxyServer.getPluginManager().registerListener(plugin, gate);
        StartupFailure.report(Objects.requireNonNull(libraryContext).getMessages(),
            log(), plugin.getDataFolder().toPath(), failure);
    }

    /** Пока авторизации нет, на прокси не пускают никого. */
    public static final class ClosedGate implements Listener {
        @EventHandler
        public void onLogin(LoginEvent event) {
            event.setCancelled(true);
            event.setCancelReason(TextComponent.fromLegacyText(
                StartupFailure.PLAYER_MESSAGE));
        }
    }

    private ClosedGate gate;
    private Exception dependencyFailure;

    public synchronized String reloadConfiguration() {
        return reloadConfiguration(false);
    }

    public synchronized String reloadConfiguration(boolean fromConsole) {
        Path configFile = plugin.getDataFolder().toPath().resolve("config.yml");
        AuthConfig candidate;
        try {
            AuthConfig reloaded = configuration.reload();
            validateServerTargets(reloaded);
            AuthConfig active = bootstrap != null ? bootstrap.config : null;
            if (active != null && !reloaded.files().limbo.sameAs(active.files().limbo)) {
                return Config.TEXTS.ADMIN.CONFIG.RELOAD.RESTART_REQUIRED.text(Map.of("section", "limbo"));
            }
            candidate = reloaded;
        } catch (Exception error) {
            ConfigErrorNotice.showReloadError(
                Objects.requireNonNull(libraryContext).getMessages(),
                log(),
                configFile,
                "/auth reload",
                error
            );
            return fromConsole ? "" : Config.TEXTS.ADMIN.CONFIG.RELOAD.INVALID.text(Map.of("error", ConfigErrorNotice.cleanErrorMessage(error)));
        }
        try {
            LimboServer retainedLimbo = bootstrap != null ? bootstrap.limbo : null;
            var waiting = bootstrap == null
                ? List.<ProxiedPlayer>of() : proxyServer.getPlayers().stream()
                .filter(player -> !bootstrap.authService.isAuthenticated(player.getUniqueId()))
                .toList();
            var entered = bootstrap == null ? List.<ProxiedPlayer>of() : proxyServer.getPlayers().stream()
                .filter(player -> bootstrap.authService.isAuthenticated(player.getUniqueId()))
                .toList();
            shutdownComponents(true);
            onEnable(retainedLimbo, candidate);
            if (!isActive()) {
                // Кто не успел войти, не должен остаться на сервере без проверки.
                waiting.forEach(player -> player.disconnect(TextComponent.fromLegacyText(
                    StartupFailure.PLAYER_MESSAGE)));
                return fromConsole ? "" : "pnAuth не запустился, подробности в консоли.";
            }
            waiting.forEach(player -> listener.resume(player, false));
            entered.forEach(player -> listener.resume(player, true));
            return Config.TEXTS.ADMIN.CONFIG.RELOAD.SUCCESS.text();
        } catch (Exception error) {
            ConfigErrorNotice.showReloadError(
                Objects.requireNonNull(libraryContext).getMessages(),
                log(),
                configFile,
                "/auth reload",
                error
            );
            return fromConsole ? "" : Config.TEXTS.ADMIN.CONFIG.RELOAD.FAILED.text(Map.of("error", ConfigErrorNotice.cleanErrorMessage(error)));
        }
    }

    private void shutdownComponents(boolean forReload) {
        apiObserver.accept(null);
        if (listener != null) {
            proxyServer.getPluginManager().unregisterListener(listener);
            listener.close();
            listener = null;
        }
        if (commandRegistrar != null) {
            commandRegistrar.close();
            commandRegistrar = null;
        }
        if (bootstrap != null) {
            if (forReload) {
                bootstrap.closeForReload();
            } else {
                bootstrap.close();
            }
            bootstrap = null;
        }
        if (playerDisplay != null) {
            playerDisplay.close();
            playerDisplay = null;
        }
        if (playerDialogs != null) {
            playerDialogs.close();
            playerDialogs = null;
        }
        if (movementBlocker != null) {
            movementBlocker.close();
            movementBlocker = null;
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
        return proxyAdapter;
    }

    private String message(String key) {
        return message(key, Map.of());
    }

    private String message(String key, Map<String, String> replacements) {
        return bootstrap != null ? bootstrap.messages.text(key, replacements) : key;
    }

    private void validateServerTargets(AuthConfig config) {
        ServerHealth.pinger(name -> {
            CompletableFuture<Boolean> alive = new CompletableFuture<>();
            ServerInfo info = ProxyServer.getInstance().getServerInfo(name);
            if (info == null) {
                alive.complete(false);
            } else {
                info.ping((ping, error) -> alive.complete(error == null));
            }
            return alive;
        });
        ProxyAuthFlow.warnUnregisteredServers(
            config,
            name -> proxyServer.getServerInfo(name) != null,
            "config.yml (BungeeCord)",
            Objects.requireNonNull(libraryContext).getMessages()
        );
    }
}
