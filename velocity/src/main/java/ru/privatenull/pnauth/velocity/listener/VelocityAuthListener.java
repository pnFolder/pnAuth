package ru.privatenull.pnauth.velocity.listener;

import java.nio.charset.StandardCharsets;
import com.velocitypowered.api.event.player.GameProfileRequestEvent;
import ru.privatenull.pnauth.flow.FirstShow;
import ru.privatenull.pnauth.config.Config;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.command.CommandRoots;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.flow.OnlineIpIndex;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.ui.AuthUiCoordinator;
import ru.privatenull.pnauth.ui.AuthUiMessages;
import ru.privatenull.pnauth.velocity.VelocityMessages;
import ru.privatenull.pnauth.velocity.request.VelocityCommandRequest;
import ru.privatenull.pnauth.velocity.request.VelocityInitialServerRequest;
import ru.privatenull.pnauth.velocity.request.VelocityKickRequest;
import ru.privatenull.pnauth.velocity.request.VelocityPreLoginRequest;
import ru.privatenull.pnauth.velocity.request.VelocityServerRequest;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import ru.privatenull.pnauth.platform.StartupFailure;
import com.velocitypowered.api.event.command.PlayerAvailableCommandsEvent;
import ru.privatenull.pnauth.command.UiCommand;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsCaptchaChat;
import ru.privatenull.pnauth.transport.packetevents.PacketEventsCaptchaMap;

/**
 * Единый слушатель событий Velocity: прокси-поток входа, таймауты и платформенные диалоги.
 */
public class VelocityAuthListener implements AutoCloseable {
    private final ProxyServer proxy;
    private final AuthApi auth;
    private final AuthMessages messages;
    private final MessageFormat messageFormat;
    private final ProxyAuthFlow flow;
    private final AuthDeadlines deadlines;
    private final AuthUiCoordinator ui;
    private final OnlineIpIndex onlineIps = new OnlineIpIndex();

    public VelocityAuthListener(
        ProxyServer proxy,
        AuthApi auth,
        AuthCommandService commands,
        AuthMessages messages,
        AuthConfig config,
        ProxyAuthFlow flow,
        AuthEnvironment platform
    ) {
        this.proxy = proxy;
        this.auth = auth;
        this.messages = messages;
        this.messageFormat = config.messageFormat();
        this.flow = flow;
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
            id -> proxy.getPlayer(id).orElse(null), true, platform.getModule().getLogger()));
        // Velocity отключает клиента, если отменить подписанное сообщение событием, поэтому ловим пакет.
        this.ui.connection(
            id -> proxy.getPlayer(id).map(player -> player.getRemoteAddress().getAddress().getHostAddress()).orElse(null),
            null);
        this.ui.chatCapture(new PacketEventsCaptchaChat(ui::answerFromChat,
            id -> !flow.chatAllowed(id)));
        for (Player player : proxy.getAllPlayers()) {
            onlineIps.track(player.getUniqueId(), player.getRemoteAddress());
        }
    }

    /**
     * Лицензионному игроку на пиратском прокси оставляет прежний UUID (login/premium.yml → keep-uuid):
     * иначе после /premium у него «пропали» бы вещи и права. Скин остаётся лицензионный.
     */
    @Subscribe
    public void onProfile(GameProfileRequestEvent event) {
        // Лицензионную проверку на самом прокси включил его владелец: там UUID и так всегда от Mojang.
        if (event.isOnlineMode() && !proxy.getConfiguration().isOnlineMode() && Config.METHODS.PREMIUM.KEEP_UUID) {
            UUID offline = UUID.nameUUIDFromBytes(("OfflinePlayer:" + event.getUsername()).getBytes(StandardCharsets.UTF_8));
            event.setGameProfile(event.getGameProfile().withId(offline));
        }
    }

    @Subscribe
    public EventTask onPreLogin(PreLoginEvent event) {
        int onlineFromIp = onlineIps.count(event.getConnection().getRemoteAddress());
        return EventTask.resumeWhenComplete(
            flow.preLogin(new VelocityPreLoginRequest(event, messageFormat, onlineFromIp)).toCompletableFuture()
        );
    }

    @Subscribe
    public void onPostLogin(PostLoginEvent event) {
        Player player = event.getPlayer();
        onlineIps.track(player.getUniqueId(), player.getRemoteAddress());
    }

    @Subscribe
    public EventTask onChooseInitialServer(PlayerChooseInitialServerEvent event) {
        return EventTask.resumeWhenComplete(
            flow.chooseInitialServer(new VelocityInitialServerRequest(event, proxy, messageFormat)).toCompletableFuture()
        );
    }

    @Subscribe
    public void onServerPostConnect(ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (!flow.isAuthServer(currentServerName(player))) {
            deadlines.cancel(playerId);
            return;
        }
        int protocol = player.getProtocolVersion().getProtocol();
        FirstShow.run(() -> {
            // За время задержки игрок мог выйти или уже уйти с сервера входа.
            if (player.isActive() && flow.isAuthServer(currentServerName(player))) {
                deadlines.start(playerId, protocol);
                showAuthPrompt(player, playerId, protocol);
            }
        });
    }

    /**
     * Заново ведёт игрока, который был на прокси во время /auth reload: новая служба входа о нём не знает,
     * без этого пропали бы боссбар и этапы, а пароль не принимался бы.
     *
     * @param wasAuthenticated игрок уже вошёл до перезагрузки — второй раз пароль не спрашиваем
     */
    public void resume(Player player, boolean wasAuthenticated) {
        UUID playerId = player.getUniqueId();
        auth.onJoin(playerId, player.getUsername(), player.getRemoteAddress().getAddress().getHostAddress())
            .thenCompose(status -> wasAuthenticated && !auth.isAuthenticated(playerId)
                ? auth.forceLogin(player.getUsername()).thenApply(result -> status)
                : CompletableFuture.completedFuture(status))
            .whenComplete((status, error) -> {
                if (error != null) {
                    // Не смогли восстановить вход — не оставляем игрока без проверки.
                    player.disconnect(Component.text(StartupFailure.PLAYER_MESSAGE));
                    return;
                }
                if (!flow.isAuthServer(currentServerName(player))) {
                    return;
                }
                if (auth.isAuthenticated(playerId)) {
                    String backend = flow.selectBackendServer(null);
                    if (backend != null) {
                        proxy.getServer(backend).ifPresent(server -> player.createConnectionRequest(server).fireAndForget());
                    }
                    return;
                }
                int protocol = player.getProtocolVersion().getProtocol();
                deadlines.start(playerId, protocol);
                showAuthPrompt(player, playerId, protocol);
            });
    }

    private void showAuthPrompt(Player player, UUID playerId, int protocol) {
        AuthStatus status = auth.status(playerId);
        if (status == AuthStatus.AUTHENTICATED || ui.show(playerId, status, protocol)) {
            return;
        }
        boolean usesDialogFlow = status == AuthStatus.UNREGISTERED || status == AuthStatus.UNAUTHENTICATED;
        if (!usesDialogFlow || auth.shouldUseCommandFallback(playerId, protocol, true)) {
            player.sendMessage(VelocityMessages.component(messages.welcome(status, player.getUsername(), playerId), messageFormat));
        }
    }

    private static String currentServerName(Player player) {
        return player.getCurrentServer()
            .map(connection -> connection.getServerInfo().getName())
            .orElse("");
    }

    @Subscribe
    public void onAvailableCommands(PlayerAvailableCommandsEvent event) {
        event.getRootNode().getChildren()
            .removeIf(node -> UiCommand.NAME.equals(node.getName()));
    }

    @Subscribe
    public void onCommand(CommandExecuteEvent event) {
        if (!(event.getCommandSource() instanceof Player player)) {
            return;
        }
        if (UiCommand.matches(event.getCommand())) {
            return;
        }
        if (CommandRoots.isPasswordAuthenticationCommand(event.getCommand())
            && !ui.allowAuthenticationCommand(player.getUniqueId())) {
            event.setResult(CommandExecuteEvent.CommandResult.denied());
            ui.requestCaptcha(player.getUniqueId());
            return;
        }
        flow.command(new VelocityCommandRequest(event, player, messageFormat));
    }

    @Subscribe
    public void onServerPreConnect(ServerPreConnectEvent event) {
        flow.serverConnect(new VelocityServerRequest(event, proxy, messageFormat));
    }

    @Subscribe
    public void onKickedFromServer(KickedFromServerEvent event) {
        flow.kicked(new VelocityKickRequest(event, proxy, messageFormat));
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        ui.clearSession(playerId);
        deadlines.cancel(playerId);
        onlineIps.untrack(playerId);
        flow.quit(playerId);
    }

    @Override
    public void close() {
        onlineIps.clear();
        deadlines.close();
        ui.close();
    }
}
