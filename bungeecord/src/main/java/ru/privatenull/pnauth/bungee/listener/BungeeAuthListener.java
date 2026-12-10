package ru.privatenull.pnauth.bungee.listener;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import ru.privatenull.pnauth.platform.StartupFailure;
import net.md_5.bungee.api.chat.TextComponent;

import ru.privatenull.pnauth.config.Config;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.ChatEvent;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.event.PreLoginEvent;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.event.ServerSwitchEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.bungee.request.BungeeChatRequest;
import ru.privatenull.pnauth.bungee.request.BungeePreLoginRequest;
import ru.privatenull.pnauth.bungee.request.BungeeServerRequest;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.command.CommandRoots;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.flow.OnlineIpIndex;
import ru.privatenull.pnauth.flow.PlayerConnection;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.flow.FirstShow;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.ui.AuthUiCoordinator;
import ru.privatenull.pnauth.ui.AuthUiMessages;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.net.InetSocketAddress;
import ru.privatenull.pnauth.command.UiCommand;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsCaptchaMap;

/**
 * Единый слушатель событий BungeeCord: прокси-поток входа, таймауты и платформенные диалоги.
 */
@SuppressWarnings("deprecation")
public class BungeeAuthListener implements Listener, AutoCloseable {
    private final ProxyServer proxy;
    private final Plugin owner;
    private final AuthApi auth;
    private final AuthMessages messages;
    private final ProxyAuthFlow flow;
    private final AuthDeadlines deadlines;
    private final AuthUiCoordinator ui;
    private final AuthEnvironment platform;
    private final OnlineIpIndex onlineIps = new OnlineIpIndex();
    private final ConcurrentHashMap<UUID, TaskHandle> pendingDialogs = new ConcurrentHashMap<>();

    public BungeeAuthListener(
        ProxyServer proxy,
        Plugin owner,
        AuthApi auth,
        AuthCommandService commands,
        AuthMessages messages,
        AuthConfig config,
        ProxyAuthFlow flow,
        AuthEnvironment platform
    ) {
        this.proxy = proxy;
        this.owner = owner;
        this.auth = auth;
        this.messages = messages;
        this.flow = flow;
        this.platform = platform;
        this.deadlines = new AuthDeadlines(auth, messages, config.files());
        this.ui = new AuthUiCoordinator(
            auth,
            commands,
            messages,
            config.files(),
            Config.SECURITY.PASSWORD.MAX_LENGTH,
            Config.SERVERS::isAuthServer,
            platform,
            new AuthUiMessages(messages)
        );
        this.ui.mapView(new PacketEventsCaptchaMap(
            proxy::getPlayer, true, platform.getModule().getLogger()));
        this.ui.connection(
            id -> {
                ProxiedPlayer player = proxy.getPlayer(id);
                return player != null && player.getSocketAddress() instanceof InetSocketAddress address
                    ? address.getAddress().getHostAddress() : null;
            },
            null);
        for (ProxiedPlayer player : proxy.getPlayers()) {
            onlineIps.track(player.getUniqueId(), player.getAddress());
        }
    }

    @EventHandler
    public void onPreLogin(PreLoginEvent event) {
        event.registerIntent(owner);
        int onlineFromIp = onlineIps.count(event.getConnection().getSocketAddress());
        flow.preLogin(new BungeePreLoginRequest(event, messages.format(), onlineFromIp))
            .whenComplete((ignored, error) -> event.completeIntent(owner));
    }

    @EventHandler
    public void onPostLogin(PostLoginEvent event) {
        ProxiedPlayer player = event.getPlayer();
        onlineIps.track(player.getUniqueId(), player.getAddress());
        flow.join(new PlayerConnection(player.getUniqueId(), player.getName(), BungeePreLoginRequest.extractIp(player.getAddress())));
    }

    @EventHandler
    public void onServerConnect(ServerConnectEvent event) {
        flow.serverConnect(new BungeeServerRequest(event, proxy, messages.format()));
    }

    @EventHandler
    public void onServerSwitch(ServerSwitchEvent event) {
        // Не ServerConnectedEvent: тогда клиент ещё не зашёл на сервер, и первые надписи теряются.
        ProxiedPlayer player = event.getPlayer();
        if (player.getServer() == null) {
            return;
        }
        if (!flow.isAuthServer(player.getServer().getInfo().getName())) {
            deadlines.cancel(player.getUniqueId());
            scheduleDialog(player);
            return;
        }
        whenInGame(player, () -> FirstShow.run(() -> {
            // За время задержки игрок мог выйти или уже уйти с сервера входа.
            if (player.isConnected() && (player.getServer() == null || flow.isAuthServer(player.getServer().getInfo().getName()))) {
                deadlines.start(player.getUniqueId(), player.getPendingConnection().getVersion());
                scheduleDialog(player);
            }
        }));
    }

    /** Ждёт, пока клиент зайдёт в игру, и ещё немного, пока он получит сам вход на сервер. */
    private void whenInGame(ProxiedPlayer player, Runnable action) {
        if (!player.isConnected()) {
            return;
        }
        boolean ready = GameState.ready(player);
        CompletableFuture.delayedExecutor(ready ? 500 : 100, TimeUnit.MILLISECONDS)
            .execute(ready ? action : () -> whenInGame(player, action));
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (!(event.getSender() instanceof ProxiedPlayer sender)) {
            return;
        }
        if (event.isCommand() && UiCommand.matches(event.getMessage())) {
            return;
        }
        if (event.isCommand()
            && CommandRoots.isPasswordAuthenticationCommand(event.getMessage())
            && !ui.allowAuthenticationCommand(sender.getUniqueId())) {
            event.setCancelled(true);
            ui.requestCaptcha(sender.getUniqueId());
            return;
        }
        if (!event.isCommand() && ui.answerFromChat(sender.getUniqueId(), event.getMessage())) {
            event.setCancelled(true);
            return;
        }
        flow.chat(new BungeeChatRequest(event, sender, messages.format()));
    }

    @EventHandler
    public void onDisconnect(PlayerDisconnectEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        TaskHandle removed = pendingDialogs.remove(playerId);
        if (removed != null) {
            removed.cancel();
        }
        ui.clearSession(playerId);
        deadlines.cancel(playerId);
        onlineIps.untrack(playerId);
        flow.quit(playerId);
    }

    /**
     * Заново ведёт игрока, который был на прокси во время /auth reload: новая служба входа о нём не знает.
     *
     * @param wasAuthenticated игрок уже вошёл до перезагрузки — второй раз пароль не спрашиваем
     */
    public void resume(ProxiedPlayer player, boolean wasAuthenticated) {
        UUID playerId = player.getUniqueId();
        auth.onJoin(playerId, player.getName(), BungeePreLoginRequest.extractIp(player.getAddress()))
            .thenCompose(status -> wasAuthenticated && !auth.isAuthenticated(playerId)
                ? auth.forceLogin(player.getName()).thenApply(result -> status)
                : CompletableFuture.completedFuture(status))
            .whenComplete((status, error) -> {
                if (error != null) {
                    player.disconnect(TextComponent.fromLegacyText(StartupFailure.PLAYER_MESSAGE));
                    return;
                }
                if (player.getServer() == null || !flow.isAuthServer(player.getServer().getInfo().getName())) {
                    return;
                }
                if (auth.isAuthenticated(playerId)) {
                    String backend = flow.selectBackendServer(null);
                    if (backend != null && proxy.getServerInfo(backend) != null) {
                        player.connect(proxy.getServerInfo(backend));
                    }
                    return;
                }
                deadlines.start(playerId, player.getPendingConnection().getVersion());
                scheduleDialog(player);
            });
    }

    private void scheduleDialog(ProxiedPlayer player) {
        UUID playerId = player.getUniqueId();
        TaskHandle existing = pendingDialogs.remove(playerId);
        if (existing != null) {
            existing.cancel();
        }
        if (!player.isConnected()) {
            return;
        }
        pendingDialogs.put(
            playerId,
            platform.getTasks().schedule(
                TaskSpec.builder()
                    .delay(Duration.ofMillis(50))
                    .interval(Duration.ofMillis(50))
                    .action(ctx -> {
                        if (!player.isConnected()
                            || auth.status(playerId) != AuthStatus.NOT_LOADED && GameState.ready(player)) {
                            TaskHandle handle = pendingDialogs.remove(playerId);
                            if (handle != null) {
                                handle.cancel();
                            }
                            if (player.isConnected()) {
                                showAuthPrompt(player);
                            }
                        }
                    })
                    .build()
            )
        );
    }

    /** Окно входа, а если его не будет — приветствие с подсказкой в чат (как на Velocity). */
    private void showAuthPrompt(ProxiedPlayer player) {
        UUID playerId = player.getUniqueId();
        AuthStatus status = auth.status(playerId);
        int protocol = player.getPendingConnection().getVersion();
        if (ui.show(playerId, status, protocol) || status == AuthStatus.AUTHENTICATED
                || player.getServer() == null || !flow.isAuthServer(player.getServer().getInfo().getName())) {
            return;
        }
        boolean usesDialogFlow = status == AuthStatus.UNREGISTERED || status == AuthStatus.UNAUTHENTICATED;
        NetworkPlayer receiver = platform.getProxy().player(playerId);
        if (receiver != null && (!usesDialogFlow || auth.shouldUseCommandFallback(playerId, protocol, true))) {
            receiver.sendMessage(MessageComponents.deserialize(
                messages.welcome(status, player.getName(), playerId), messages.format()));
        }
    }

    @Override
    public void close() {
        pendingDialogs.values().forEach(TaskHandle::cancel);
        pendingDialogs.clear();
        onlineIps.clear();
        deadlines.close();
        ui.close();
    }
}
