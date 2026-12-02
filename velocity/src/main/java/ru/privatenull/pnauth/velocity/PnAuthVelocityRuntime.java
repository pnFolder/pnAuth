package ru.privatenull.pnauth.velocity;

import com.github.retrooper.packetevents.PacketEvents;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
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
import ru.privatenull.pnauth.velocity.dialog.VelocityDialogCoordinator;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Velocity runtime wiring for pnAuth.
 *
 * Keeps `PnAuthVelocityPlugin` minimal: the plugin delegates lifecycle and getters to this class.
 */
public class PnAuthVelocityRuntime implements PnAuthHandle {
    private final Object owner;
    private final ProxyServer proxy;
    private final Path dataDirectory;
    private PnAuthConfiguration configuration;
    private ModuleContext libraryContext;
    private Consumer<AuthApi> apiObserver = ignored -> {
    };

    private PnAuthBootstrap bootstrap;
    private AuthCommands commandRegistrar;
    private ProxyAuthActions actions;
    private VelocityAuthTasks authTasks;
    private VelocityAuthListener authListener;
    private VelocityDialogCoordinator dialogs;
    private AuthDisplay playerDisplay;
    private PacketEventsPlayerDialogs playerDialogs;
    private AuthEnvironment platform;
    private NetworkProxy proxyAdapter;

    private PnAuthVelocityRuntime(Object owner, ProxyServer proxy, Path dataDirectory) {
        this.owner = owner;
        this.proxy = proxy;
        this.dataDirectory = dataDirectory;
    }

    private PnLogger log() {
        return Objects.requireNonNull(libraryContext).getLogger();
    }

    public PnAuthVelocityRuntime library(ModuleContext context) {
        if (libraryContext != null) {
            throw new IllegalStateException("pnAuth module is already assigned");
        }
        this.configuration = new PnAuthConfiguration(
            context.getConfigs(),
            dataDirectory.resolve("config.yml"),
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

    public void onProxyInitialization() {
        onProxyInitialization(null, null);
    }

    public void onProxyInitialization(LimboServer retainedLimbo, AuthConfig acceptedConfig) {
        try {
            PacketEventsBootstrap.Result dependency = PacketEventsBootstrap.ensure(
                PacketEventsBootstrap.Platform.VELOCITY,
                dataDirectory,
                dataDirectory.getParent(),
                log()::info
            );
            if (dependency == PacketEventsBootstrap.Result.INSTALLED_RESTART_REQUIRED) {
                PacketEventsBootstrap.logRestartNotice(PacketEventsBootstrap.Platform.VELOCITY, log()::warning);
                proxy.shutdown(Component.text("PacketEvents installed by pnAuth; restart the proxy"));
                return;
            }
            if (PacketEvents.getAPI() == null || !PacketEvents.getAPI().isLoaded()) {
                throw new IllegalStateException("PacketEvents is not loaded; enable auto-install or install it manually");
            }

            AuthConfig config = acceptedConfig != null ? acceptedConfig : configuration.load();
            validateServerTargets(config);

            AuthDisplay display = new AuthDisplay(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext).getTasks(),
                false,
                config.messageFormat()
            );
            this.playerDisplay = display;

            PacketEventsPlayerDialogs pDialogs = new PacketEventsPlayerDialogs(
                uniqueId -> proxy.getPlayer(uniqueId).orElse(null),
                log().with("component", "dialog-transport")
            );
            this.playerDialogs = pDialogs;

            AuthEnvironment vPlatform = new AuthEnvironment(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext),
                pDialogs,
                display,
                PnLibraryProvider.get().getProxy(),
                ""
            );
            this.platform = vPlatform;

            NetworkProxy proxyFacade = Objects.requireNonNull(
                PnLibraryProvider.get().getProxy(),
                "pnLibrary proxy API is unavailable"
            );
            this.proxyAdapter = proxyFacade;

            DeferredAuthBridgeAdapter bridge = new DeferredAuthBridgeAdapter();

            PnAuthBootstrap boot = PnAuthBootstrap.builder()
                .dataFolder(dataDirectory)
                .configuration(config)
                .platform(vPlatform)
                .display(display)
                .dialogs(pDialogs)
                .proxy(proxyFacade)
                .authBridge(bridge)
                .retainedLimbo(retainedLimbo)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);

            ProxyAuthActions vActions = new ProxyAuthActions(
                proxyFacade,
                boot.proxySettings,
                boot.messages,
                uniqueId -> proxy.getPlayer(uniqueId)
                    .flatMap(Player::getVirtualHost)
                    .map(InetSocketAddress::getHostString)
                    .orElse(null)
            );
            this.actions = vActions;
            bridge.bind(vActions);

            VelocityDialogCoordinator vDialogs = new VelocityDialogCoordinator(
                owner,
                proxy,
                boot.authService,
                boot.commandService,
                boot.messages,
                config.features(),
                config.processingTitle(),
                config.messageFormat(),
                config.security().maxPasswordLength(),
                boot.proxySettings,
                vPlatform
            );
            this.dialogs = vDialogs;

            this.commandRegistrar = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                this::reloadConfiguration
            );

            VelocityAuthListener listener = new VelocityAuthListener(
                proxy,
                boot.authService,
                boot.lifecycleCoordinator,
                config.messageFormat(),
                boot.proxySettings,
                vDialogs,
                boot.messages,
                proxyFacade
            );
            this.authListener = listener;
            proxy.getEventManager().register(owner, listener);

            VelocityAuthTasks tasks = new VelocityAuthTasks(
                owner,
                proxy,
                boot.authService,
                boot.messages,
                config.features(),
                boot.proxySettings,
                config.messageFormat(),
                vDialogs
            );
            this.authTasks = tasks;
            proxy.getEventManager().register(owner, tasks);
        } catch (Exception exception) {
            if (exception instanceof IOException || exception instanceof ProxyConfigurationException) {
                log().with("component", "config")
                    .critical("pnAuth configuration error: " + exception.getMessage(), exception);
                return;
            }
            log().with("component", "startup").critical("pnAuth could not be initialized", exception);
            throw new IllegalStateException("pnAuth could not be initialized", exception);
        }

        log().info("pnAuth enabled for Velocity via NetworkProxy architecture.");
    }

    public void onDisconnect(DisconnectEvent event) {
        if (dialogs != null) {
            dialogs.clearSession(event.getPlayer());
        }
        if (bootstrap != null && bootstrap.lifecycleCoordinator != null) {
            bootstrap.lifecycleCoordinator.quit(event.getPlayer().getUniqueId());
        }
    }

    @Override
    public void close() {
        apiObserver.accept(null);
        if (authListener != null) {
            proxy.getEventManager().unregisterListener(owner, authListener);
        }
        if (authTasks != null) {
            proxy.getEventManager().unregisterListener(owner, authTasks);
        }
        if (bootstrap != null) {
            bootstrap.close();
        }
        if (playerDisplay != null) {
            playerDisplay.close();
        }
        if (commandRegistrar != null) {
            commandRegistrar.close();
        }
        if (authTasks != null) {
            authTasks.close();
        }
        if (dialogs != null) {
            dialogs.close();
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
            onProxyInitialization(retainedLimbo, candidate);
            return message("config.reload.success");
        } catch (Exception error) {
            log().with("component", "reload").error("pnAuth reload failed", error);
            String detail = error.getMessage() != null ? error.getMessage() : "неизвестная ошибка";
            return message("config.reload.failed", Map.of("error", detail));
        }
    }

    private void closeForReload() {
        apiObserver.accept(null);
        if (authListener != null) {
            proxy.getEventManager().unregisterListener(owner, authListener);
        }
        if (authTasks != null) {
            proxy.getEventManager().unregisterListener(owner, authTasks);
        }
        if (bootstrap != null) {
            bootstrap.closeForReload();
        }
        if (playerDisplay != null) {
            playerDisplay.close();
        }
        if (commandRegistrar != null) {
            commandRegistrar.close();
        }
        if (authTasks != null) {
            authTasks.close();
        }
        if (dialogs != null) {
            dialogs.close();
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
            if (!providedByEmbeddedLimbo && proxy.getServer(target).isEmpty()) {
                errors.add(
                    "Auth server '" + target + "' from servers.auth is not registered in velocity.toml. "
                        + "Register it there, remove it from servers.auth, or use the embedded Limbo route '"
                        + config.limbo().serverName() + "'."
                );
            }
        }
        for (String target : settings.getEffectiveBackendServers()) {
            if (proxy.getServer(target).isEmpty()) {
                errors.add(
                    "Backend server '" + target + "' from servers.backend is not registered in velocity.toml. "
                        + "Register the lobby/backend server or remove it from servers.backend."
                );
            }
        }
        for (Map.Entry<String, String> entry : settings.forcedHosts().entrySet()) {
            String host = entry.getKey();
            String target = entry.getValue();
            if (proxy.getServer(target).isEmpty()) {
                errors.add(
                    "Forced host '" + host + "' points to unknown backend server '" + target
                        + "'. Register that server in velocity.toml."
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
        private Object owner;
        private ProxyServer proxy;
        private Path dataDirectory;

        public Builder owner(Object owner) {
            this.owner = owner;
            return this;
        }

        public Builder proxy(ProxyServer proxy) {
            this.proxy = proxy;
            return this;
        }

        public Builder dataDirectory(Path path) {
            this.dataDirectory = path;
            return this;
        }

        public PnAuthVelocityRuntime build() {
            if (this.owner == null) {
                throw new IllegalStateException("owner must be specified");
            }
            if (this.proxy == null) {
                throw new IllegalStateException("proxy must be specified");
            }
            if (this.dataDirectory == null) {
                throw new IllegalStateException("dataDirectory must be specified");
            }
            return new PnAuthVelocityRuntime(this.owner, this.proxy, this.dataDirectory);
        }
    }
}
