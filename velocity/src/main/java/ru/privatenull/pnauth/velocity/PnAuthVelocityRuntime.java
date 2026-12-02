package ru.privatenull.pnauth.velocity;

import com.github.retrooper.packetevents.PacketEvents;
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
import ru.privatenull.pnauth.dependency.PacketEventsBootstrap;
import ru.privatenull.pnauth.display.AuthDisplay;
import ru.privatenull.pnauth.flow.ProxyAuthActions;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.platform.PnAuthBootstrap;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsPlayerDialogs;
import ru.privatenull.pnauth.velocity.listener.VelocityAuthListener;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Жизненный цикл и wiring pnAuth на Velocity.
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
    private VelocityAuthListener authListener;
    private AuthDisplay playerDisplay;
    private PacketEventsPlayerDialogs playerDialogs;
    private AuthEnvironment platform;
    private NetworkProxy proxyAdapter;

    public PnAuthVelocityRuntime(Object owner, ProxyServer proxy, Path dataDirectory) {
        this.owner = Objects.requireNonNull(owner, "owner");
        this.proxy = Objects.requireNonNull(proxy, "proxy");
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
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

            NetworkProxy proxyFacade = Objects.requireNonNull(
                PnLibraryProvider.get().getProxy(),
                "pnLibrary proxy API is unavailable"
            );
            this.proxyAdapter = proxyFacade;

            AuthEnvironment vPlatform = new AuthEnvironment(
                PnLibraryProvider.get().getAudiences(),
                Objects.requireNonNull(libraryContext),
                pDialogs,
                display,
                proxyFacade,
                ""
            );
            this.platform = vPlatform;

            PnAuthBootstrap boot = PnAuthBootstrap.builder()
                .dataFolder(dataDirectory)
                .configuration(config)
                .platform(vPlatform)
                .display(display)
                .dialogs(pDialogs)
                .proxy(proxyFacade)
                .authBridge((proxySettings, messages) -> new ProxyAuthActions(
                    proxyFacade,
                    proxySettings,
                    messages,
                    uniqueId -> proxy.getPlayer(uniqueId)
                        .flatMap(Player::getVirtualHost)
                        .map(InetSocketAddress::getHostString)
                        .orElse(null)
                ))
                .retainedLimbo(retainedLimbo)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);

            this.commandRegistrar = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                this::reloadConfiguration
            );

            this.authListener = new VelocityAuthListener(
                proxy,
                boot.authService,
                boot.commandService,
                boot.messages,
                config,
                boot.proxyFlow,
                vPlatform
            );
            proxy.getEventManager().register(owner, authListener);
        } catch (Exception exception) {
            if (exception instanceof IOException || exception instanceof ProxyAuthFlow.ProxyConfigurationException) {
                log().with("component", "config")
                    .critical("pnAuth configuration error: " + exception.getMessage(), exception);
                return;
            }
            log().with("component", "startup").critical("pnAuth could not be initialized", exception);
            throw new IllegalStateException("pnAuth could not be initialized", exception);
        }

        log().info("pnAuth enabled for Velocity via NetworkProxy architecture.");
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
            onProxyInitialization(retainedLimbo, candidate);
            return message("config.reload.success");
        } catch (Exception error) {
            log().with("component", "reload").error("pnAuth reload failed", error);
            String detail = error.getMessage() != null ? error.getMessage() : "неизвестная ошибка";
            return message("config.reload.failed", Map.of("error", detail));
        }
    }

    private void shutdownComponents(boolean forReload) {
        apiObserver.accept(null);
        if (authListener != null) {
            proxy.getEventManager().unregisterListener(owner, authListener);
            authListener.close();
            authListener = null;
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
        ProxyAuthFlow.validateServerTargets(config, name -> proxy.getServer(name).isPresent(), "velocity.toml");
    }
}
