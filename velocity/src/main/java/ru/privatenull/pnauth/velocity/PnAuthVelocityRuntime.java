package ru.privatenull.pnauth.velocity;

import ru.privatenull.pnauth.routing.ServerHealth;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.service.session.ClientTraits;
import com.github.retrooper.packetevents.PacketEvents;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.flow.OnlinePresence;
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
import ru.privatenull.pnauth.velocity.listener.VelocityAuthListener;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import com.velocitypowered.api.event.ResultedEvent;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.network.ProtocolVersion;
import com.velocitypowered.api.proxy.ConnectionRequestBuilder;
import com.velocitypowered.api.proxy.server.PingOptions;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import ru.privatenull.pnauth.config.HubConfigSync;
import ru.privatenull.pnauth.platform.StartupFailure;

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
    private PacketEventsMovementBlocker movementBlocker;
    private AuthEnvironment platform;
    private NetworkProxy proxyAdapter;

    public PnAuthVelocityRuntime(Object owner, ProxyServer proxy, Path dataDirectory) {
        this.owner = Objects.requireNonNull(owner, "owner");
        this.proxy = Objects.requireNonNull(proxy, "proxy");
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
        // Оборванного игрока Velocity отключает по read-timeout: ник не освобождается раньше.
        OnlinePresence.proxyTimeout(
            Duration.ofMillis(proxy.getConfiguration().getReadTimeout()));
    }

    /** Перевод игрока средствами Velocity: только так видно, что ответил сервер. */
    private CompletionStage<ProxyAuthActions.Attempt> connectBackend(
        UUID playerId, String serverName) {
        Player player = proxy.getPlayer(playerId).orElse(null);
        RegisteredServer server = proxy.getServer(serverName).orElse(null);
        if (player == null || server == null) {
            return CompletableFuture.completedFuture(
                new ProxyAuthActions.Attempt(false, null));
        }
        return player.createConnectionRequest(server).connect().thenApply(result -> {
            boolean connected = result.isSuccessful() || result.getStatus()
                == ConnectionRequestBuilder.Status.ALREADY_CONNECTED;
            Component reason = result.getReasonComponent().orElse(null);
            if (!connected) {
                log().warning("Игрок " + player.getUsername() + " не перешёл на " + serverName + ": " + result.getStatus()
                    + (reason == null ? "" : " — " + PlainTextComponentSerializer
                        .plainText().serialize(reason)));
            }
            return new ProxyAuthActions.Attempt(connected, reason);
        });
    }

    /** Пинг сервера «от имени» клиента игрока: версия и заполненность. */
    private CompletionStage<ProxyAuthActions.Probe> probeBackend(
        UUID playerId, String serverName) {
        Player player = proxy.getPlayer(playerId).orElse(null);
        RegisteredServer server = proxy.getServer(serverName).orElse(null);
        if (player == null || server == null) {
            return CompletableFuture.completedFuture(null);
        }
        ProtocolVersion client = player.getProtocolVersion();
        return server.ping(PingOptions.builder().version(client).build())
            .thenApply(ping -> new ProxyAuthActions.Probe(true,
                ping.getVersion().getName(), ping.getVersion().getProtocol(),
                client.getMostRecentSupportedVersion(), client.getProtocol(),
                ping.getPlayers().map(players -> players.getOnline()).orElse(0),
                ping.getPlayers().map(players -> players.getMax()).orElse(0)))
            .exceptionally(error -> new ProxyAuthActions.Probe(false, "", 0, "", 0, 0, 0));
    }

    private PnLogger log() {
        return Objects.requireNonNull(libraryContext).getLogger();
    }

    public PnAuthVelocityRuntime library(ModuleContext context) {
        if (libraryContext != null) {
            throw new IllegalStateException("pnAuth module is already assigned");
        }
        // Настройки изменились в Hub: то же, что /pnauth reload.
        HubConfigSync.onChange(() -> reloadConfiguration(true));
        this.configuration = new PnAuthConfiguration(
            context.getConfigs(),
            dataDirectory.resolve("config.yml"),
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
        if (gate != null) {
            proxy.getEventManager().unregisterListener(owner, gate);
            gate = null;
        }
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
                throw new IllegalStateException("PacketEvents is not loaded; update or reinstall PacketEvents");
            }

            AuthConfig config = acceptedConfig != null ? acceptedConfig : configuration.load();
            if (acceptedConfig == null) {
                validateServerTargets(config);
            }
            StartupFailure.preflight(config.files().commands,
                id -> proxy.getPluginManager().getPlugin(id.toLowerCase(Locale.ROOT)).isPresent(),
                name -> proxy.getCommandManager().hasCommand(name));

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
                .authBridge(messages -> new ProxyAuthActions(
                    proxyFacade,
                    messages,
                    uniqueId -> proxy.getPlayer(uniqueId)
                        .flatMap(Player::getVirtualHost)
                        .map(InetSocketAddress::getHostString)
                        .orElse(null)
                ).refusals(this::connectBackend, this::probeBackend)
                    .commands((uniqueId, line) -> proxy.getPlayer(uniqueId).map(player -> {
                        proxy.getCommandManager().executeAsync(player, line);
                        return true;
                    }).orElse(false)))
                .retainedLimbo(retainedLimbo)
                .build();
            this.bootstrap = boot;
            apiObserver.accept(boot.authService);
            boot.authService.installClientInfo(uniqueId -> proxy.getPlayer(uniqueId)
                // Пока игрок не на сервере, клиент мог ещё не прислать настройки, а переносить его рано.
                .filter(player -> player.getCurrentServer().isPresent() && player.getClientBrand() != null)
                .map(player -> {
                    Map<String, String> traits = new LinkedHashMap<>();
                    ClientTraits.put(traits, ClientTraits.VERSION, () -> player.getProtocolVersion().getProtocol());
                    ClientTraits.put(traits, ClientTraits.BRAND, player::getClientBrand);
                    ClientTraits.put(traits, ClientTraits.LANGUAGE, () -> player.getPlayerSettings().getLocale());
                    ClientTraits.put(traits, ClientTraits.VIEW_DISTANCE, () -> player.getPlayerSettings().getViewDistance());
                    ClientTraits.put(traits, ClientTraits.MAIN_HAND, () -> player.getPlayerSettings().getMainHand());
                    ClientTraits.put(traits, ClientTraits.SKIN_PARTS, () -> {
                        var skin = player.getPlayerSettings().getSkinParts();
                        return "" + skin.hasCape() + skin.hasJacket() + skin.hasLeftSleeve() + skin.hasRightSleeve()
                            + skin.hasLeftPants() + skin.hasRightPants() + skin.hasHat();
                    });
                    ClientTraits.put(traits, ClientTraits.ADDRESS,
                        () -> player.getVirtualHost().map(InetSocketAddress::getHostString).orElse(null));
                    return traits;
                })
                .orElse(null));

            this.commandRegistrar = new AuthCommands(
                Objects.requireNonNull(libraryContext),
                boot.commandService,
                boot.messages,
                (AuthCommands.ReloadAction) this::reloadConfiguration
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
            this.movementBlocker = new PacketEventsMovementBlocker(
                boot.authService,
                Config.MAIN.BEFORE_LOGIN.BLOCK_MOVEMENT,
                log().with("component", "movement-blocker")
            );
        } catch (Exception | LinkageError failure) {
            fail(failure, retainedLimbo);
            return;
        }

        log().info("pnAuth enabled for Velocity via NetworkProxy architecture.");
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
        proxy.getEventManager().register(owner, gate);
        StartupFailure.report(
            Objects.requireNonNull(libraryContext).getMessages(), log(), dataDirectory, failure);
    }

    /** Пока авторизации нет, на прокси не пускают никого. */
    public static final class ClosedGate {
        @Subscribe
        public void onLogin(LoginEvent event) {
            event.setResult(ResultedEvent.ComponentResult.denied(
                Component.text(StartupFailure.PLAYER_MESSAGE)));
        }
    }

    private ClosedGate gate;

    public synchronized String reloadConfiguration() {
        return reloadConfiguration(false);
    }

    public synchronized String reloadConfiguration(boolean fromConsole) {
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
                dataDirectory.resolve("config.yml"),
                "/auth reload",
                error
            );
            return fromConsole ? "" : Config.TEXTS.ADMIN.CONFIG.RELOAD.INVALID.text(Map.of("error", ConfigErrorNotice.cleanErrorMessage(error)));
        }
        try {
            LimboServer retainedLimbo = bootstrap != null ? bootstrap.limbo : null;
            var waiting = bootstrap == null ? List.<Player>of() : proxy.getAllPlayers().stream()
                .filter(player -> !bootstrap.authService.isAuthenticated(player.getUniqueId()))
                .toList();
            var entered = bootstrap == null ? List.<Player>of() : proxy.getAllPlayers().stream()
                .filter(player -> bootstrap.authService.isAuthenticated(player.getUniqueId()))
                .toList();
            shutdownComponents(true);
            onProxyInitialization(retainedLimbo, candidate);
            if (!isActive()) {
                // Кто не успел войти, не должен остаться на сервере без проверки.
                waiting.forEach(player -> player.disconnect(
                    Component.text(StartupFailure.PLAYER_MESSAGE)));
                return fromConsole ? "" : "pnAuth не запустился, подробности в консоли.";
            }
            waiting.forEach(player -> authListener.resume(player, false));
            entered.forEach(player -> authListener.resume(player, true));
            return Config.TEXTS.ADMIN.CONFIG.RELOAD.SUCCESS.text();
        } catch (Exception error) {
            ConfigErrorNotice.showReloadError(
                Objects.requireNonNull(libraryContext).getMessages(),
                log(),
                dataDirectory.resolve("config.yml"),
                "/auth reload",
                error
            );
            return fromConsole ? "" : Config.TEXTS.ADMIN.CONFIG.RELOAD.FAILED.text(Map.of("error", ConfigErrorNotice.cleanErrorMessage(error)));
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
        ServerHealth.pinger(name -> proxy.getServer(name)
            .map(server -> server.ping().thenApply(ping -> true).exceptionally(error -> false))
            .orElseGet(() -> CompletableFuture.completedFuture(false)));
        ProxyAuthFlow.warnUnregisteredServers(
            config,
            name -> proxy.getServer(name).isPresent(),
            "velocity.toml",
            Objects.requireNonNull(libraryContext).getMessages()
        );
    }
}
