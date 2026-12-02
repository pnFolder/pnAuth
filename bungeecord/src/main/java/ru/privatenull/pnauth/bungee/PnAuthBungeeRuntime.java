package ru.privatenull.pnauth.bungee;

import com.github.retrooper.packetevents.PacketEvents;
import net.md_5.bungee.api.ProxyServer;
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
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap;
import ru.privatenull.pnauth.display.AuthDisplay;
import ru.privatenull.pnauth.flow.ProxyAuthActions;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.platform.PnAuthBootstrap;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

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
    private AuthEnvironment platform;
    private NetworkProxy proxyAdapter;
    private boolean dependencyReady;

    public PnAuthBungeeRuntime(PnAuthBungeePlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.proxyServer = plugin.getProxy();
    }

    private PnLogger log() {
        return Objects.requireNonNull(libraryContext).getLogger();
    }

    public PnAuthBungeeRuntime library(ModuleContext context) {
        if (libraryContext != null) {
            throw new IllegalStateException("pnAuth module is already assigned");
        }
        this.configuration = new PnAuthConfiguration(
            context.getConfigs(),
            plugin.getDataFolder().toPath().resolve("config.yml"),
            this::validateServerTargets,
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
                throw new IllegalStateException("PacketEvents is not loaded; enable auto-install or install it manually");
            }
            return true;
        } catch (Exception exception) {
            throw new IllegalStateException("pnAuth could not be initialized", exception);
        }
    }

    public void onEnable() {
        onEnable(null, null);
    }

    public void onEnable(LimboServer retainedLimbo, AuthConfig acceptedConfig) {
        if (!dependencyReady) {
            return;
        }
        try {
            Path dataFolder = plugin.getDataFolder().toPath();

            AuthConfig config = acceptedConfig != null ? acceptedConfig : configuration.load();
            validateServerTargets(config);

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
                .authBridge((proxySettings, messages) -> new ProxyAuthActions(
                    proxyFacade,
                    proxySettings,
                    messages,
                    uniqueId -> {
                        ProxiedPlayer player = proxyServer.getPlayer(uniqueId);
                        if (player == null || player.getPendingConnection().getVirtualHost() == null) {
                            return null;
                        }
                        return player.getPendingConnection().getVirtualHost().getHostString();
                    }
                ))
                .retainedLimbo(retainedLimbo)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);

            this.commandRegistrar = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                plugin::reloadConfiguration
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

            log().info("pnAuth enabled for BungeeCord via NetworkProxy architecture.");
        } catch (Exception exception) {
            if (exception instanceof IOException || exception instanceof ProxyAuthFlow.ProxyConfigurationException) {
                log().with("component", "config")
                    .critical("pnAuth configuration error: " + exception.getMessage(), exception);
                return;
            }
            log().with("component", "startup").critical("pnAuth could not be initialized", exception);
            throw new IllegalStateException("pnAuth could not be initialized", exception);
        }
    }

    @Override
    public void close() {
        shutdownComponents(false);
    }

    public synchronized String reloadConfiguration() {
        AuthConfig candidate;
        try {
            AuthConfig reloaded = configuration.reload();
            validateServerTargets(reloaded);
            AuthConfig active = bootstrap != null ? bootstrap.config : null;
            if (active != null && !reloaded.limbo().equals(active.limbo())) {
                return message("config.reload.restart-required", Map.of("section", "limbo"));
            }
            candidate = reloaded;
        } catch (Exception error) {
            String detail = error.getMessage() != null ? error.getMessage() : "ошибка проверки";
            return message("config.reload.invalid", Map.of("error", detail));
        }
        try {
            LimboServer retainedLimbo = bootstrap != null ? bootstrap.limbo : null;
            shutdownComponents(true);
            onEnable(retainedLimbo, candidate);
            return message("config.reload.success");
        } catch (Exception error) {
            log().with("component", "reload").error("pnAuth reload failed", error);
            String detail = error.getMessage() != null ? error.getMessage() : "неизвестная ошибка";
            return message("config.reload.failed", Map.of("error", detail));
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
        ProxyAuthFlow.validateServerTargets(config, name -> proxyServer.getServerInfo(name) != null, "BungeeCord config");
    }
}
