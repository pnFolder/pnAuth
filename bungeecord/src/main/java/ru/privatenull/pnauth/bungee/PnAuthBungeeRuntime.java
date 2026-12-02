package ru.privatenull.pnauth.bungee;

import com.github.retrooper.packetevents.PacketEvents;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.PluginManager;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.runtime.PnLibraryProvider;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.ExtensionKernel;
import ru.privatenull.pnauth.api.PnAuthHandle;
import ru.privatenull.pnauth.command.AuthCommands;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.config.settings.ServerTargetType;
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap;
import ru.privatenull.pnauth.display.AuthDisplay;
import ru.privatenull.pnauth.flow.ProxyAuthActions;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.platform.PnAuthBootstrap;
import ru.privatenull.pnauth.platform.adapter.DeferredAuthBridgeAdapter;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * BungeeCord runtime wiring for pnAuth.
 *
 * Keeps `PnAuthBungeePlugin` minimal: the plugin delegates lifecycle and getters to this class.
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
    private BungeeDialogListener dialogListener;
    private BungeeAuthTasks authTasks;
    private AuthDisplay playerDisplay;
    private PacketEventsPlayerDialogs playerDialogs;
    private AuthEnvironment platform;
    private NetworkProxy proxyAdapter;
    private boolean dependencyReady;

    private PnAuthBungeeRuntime(PnAuthBungeePlugin plugin, ProxyServer proxyServer) {
        this.plugin = plugin;
        this.proxyServer = proxyServer;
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

            AuthEnvironment bungeePlatform = new AuthEnvironment(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext),
                dialogs,
                display,
                PnLibraryProvider.get().getProxy(),
                ""
            );
            this.platform = bungeePlatform;

            NetworkProxy proxyFacade = Objects.requireNonNull(
                PnLibraryProvider.get().getProxy(),
                "pnLibrary proxy API is unavailable"
            );
            this.proxyAdapter = proxyFacade;

            DeferredAuthBridgeAdapter bridge = new DeferredAuthBridgeAdapter();

            PnAuthBootstrap boot = PnAuthBootstrap.builder()
                .dataFolder(dataFolder)
                .configuration(config)
                .platform(bungeePlatform)
                .display(display)
                .dialogs(dialogs)
                .proxy(proxyFacade)
                .authBridge(bridge)
                .retainedLimbo(retainedLimbo)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);

            bridge.bind(
                new ProxyAuthActions(
                    proxyFacade,
                    boot.proxySettings,
                    boot.messages,
                    uniqueId -> {
                        ProxiedPlayer player = proxyServer.getPlayer(uniqueId);
                        if (player == null || player.getPendingConnection().getVirtualHost() == null) {
                            return null;
                        }
                        return player.getPendingConnection().getVirtualHost().getHostString();
                    }
                )
            );

            BungeeDialogListener dListener = new BungeeDialogListener(
                plugin,
                boot.authService,
                boot.commandService,
                boot.messages,
                config.features(),
                config.processingTitle(),
                config.security().maxPasswordLength(),
                boot.proxySettings,
                bungeePlatform
            );
            this.dialogListener = dListener;

            this.commandRegistrar = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                plugin::reloadConfiguration
            );

            BungeeAuthListener aListener = new BungeeAuthListener(
                proxyServer,
                plugin,
                boot.lifecycleCoordinator,
                boot.authService,
                boot.messages,
                dListener,
                boot.proxySettings,
                proxyFacade
            );
            this.listener = aListener;

            this.authTasks = new BungeeAuthTasks(
                plugin,
                boot.authService,
                boot.messages,
                config.features(),
                boot.proxySettings
            );

            PluginManager pluginManager = proxyServer.getPluginManager();
            pluginManager.registerListener(plugin, listener);
            pluginManager.registerListener(plugin, dialogListener);
            pluginManager.registerListener(plugin, authTasks);

            log().info("pnAuth enabled for BungeeCord via NetworkProxy architecture.");
        } catch (Exception exception) {
            if (exception instanceof IOException || exception instanceof ProxyConfigurationException) {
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
        apiObserver.accept(null);
        if (listener != null) {
            proxyServer.getPluginManager().unregisterListener(listener);
        }
        if (dialogListener != null) {
            proxyServer.getPluginManager().unregisterListener(dialogListener);
            dialogListener.close();
        }
        if (authTasks != null) {
            proxyServer.getPluginManager().unregisterListener(authTasks);
            authTasks.close();
        }
        if (commandRegistrar != null) {
            commandRegistrar.close();
        }
        if (bootstrap != null) {
            bootstrap.close();
        }
        if (playerDisplay != null) {
            playerDisplay.close();
        }
        if (playerDialogs != null) {
            playerDialogs.close();
        }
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
            closeForReload();
            onEnable(retainedLimbo, candidate);
            return message("config.reload.success");
        } catch (Exception error) {
            log().with("component", "reload").error("pnAuth reload failed", error);
            String detail = error.getMessage() != null ? error.getMessage() : "неизвестная ошибка";
            return message("config.reload.failed", Map.of("error", detail));
        }
    }

    private void closeForReload() {
        apiObserver.accept(null);
        if (listener != null) {
            proxyServer.getPluginManager().unregisterListener(listener);
        }
        if (dialogListener != null) {
            proxyServer.getPluginManager().unregisterListener(dialogListener);
            dialogListener.close();
        }
        if (authTasks != null) {
            proxyServer.getPluginManager().unregisterListener(authTasks);
            authTasks.close();
        }
        if (commandRegistrar != null) {
            commandRegistrar.close();
        }
        if (bootstrap != null) {
            bootstrap.closeForReload();
        }
        if (playerDisplay != null) {
            playerDisplay.close();
        }
        if (playerDialogs != null) {
            playerDialogs.close();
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
        List<String> errors = new ArrayList<>();
        ProxySettings settings = config.proxy();

        for (String target : settings.getEffectiveAuthServers()) {
            boolean providedByEmbeddedLimbo = settings.serverType(target) == ServerTargetType.LIMBO;
            if (!providedByEmbeddedLimbo && proxyServer.getServerInfo(target) == null) {
                errors.add(
                    "Auth server '" + target + "' from servers.auth is not registered in BungeeCord config. "
                        + "Register it there, remove it from servers.auth, or use the embedded Limbo route '"
                        + config.limbo().serverName() + "'."
                );
            }
        }
        for (String target : settings.getEffectiveBackendServers()) {
            if (proxyServer.getServerInfo(target) == null) {
                errors.add(
                    "Backend server '" + target + "' from servers.backend is not registered in BungeeCord config. "
                        + "Register the lobby/backend server or remove it from servers.backend."
                );
            }
        }
        for (Map.Entry<String, String> entry : settings.forcedHosts().entrySet()) {
            String host = entry.getKey();
            String target = entry.getValue();
            if (proxyServer.getServerInfo(target) == null) {
                errors.add(
                    "Forced host '" + host + "' points to unknown backend server '" + target
                        + "'. Register that server in BungeeCord config."
                );
            }
        }

        if (!errors.isEmpty()) {
            StringBuilder message = new StringBuilder("Invalid server routing configuration:\n");
            for (int i = 0; i < errors.size(); i++) {
                if (i > 0) {
                    message.append('\n');
                }
                message.append(" - ").append(errors.get(i));
            }
            throw new ProxyConfigurationException(message.toString());
        }
    }

    private static final class ProxyConfigurationException extends IllegalArgumentException {
        private ProxyConfigurationException(String message) {
            super(message);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private PnAuthBungeePlugin plugin;

        public Builder plugin(PnAuthBungeePlugin plugin) {
            this.plugin = plugin;
            return this;
        }

        public PnAuthBungeeRuntime build() {
            PnAuthBungeePlugin p = this.plugin;
            if (p == null) {
                throw new IllegalStateException("plugin must be specified");
            }
            return new PnAuthBungeeRuntime(p, p.getProxy());
        }
    }
}
