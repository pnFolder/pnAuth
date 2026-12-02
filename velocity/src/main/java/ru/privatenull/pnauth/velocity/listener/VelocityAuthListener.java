package ru.privatenull.pnauth.velocity.listener;

import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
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
        this.deadlines = new AuthDeadlines(auth, messages, config.features());
        this.ui = new AuthUiCoordinator(
            auth,
            commands,
            messages,
            config.features(),
            config.processingTitle(),
            config.security().maxPasswordLength(),
            config.proxy()::isAuthServer,
            platform,
            new AuthUiMessages(messages)
        );
    }

    @Subscribe
    public EventTask onPreLogin(PreLoginEvent event) {
        return EventTask.resumeWhenComplete(
            flow.preLogin(new VelocityPreLoginRequest(event, proxy, messageFormat)).toCompletableFuture()
        );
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
        String current = player.getCurrentServer()
            .map(connection -> connection.getServerInfo().getName())
            .orElse("");
        int protocol = player.getProtocolVersion().getProtocol();

        if (flow.isAuthServer(current)) {
            deadlines.start(playerId, protocol);
        } else {
            deadlines.cancel(playerId);
        }

        if (!flow.isAuthServer(current) || auth.isAuthenticated(playerId)) {
            return;
        }
        AuthStatus status = auth.status(playerId);
        boolean dialogShown = ui.show(playerId, status, protocol);
        boolean dialogStatus = status == AuthStatus.UNREGISTERED || status == AuthStatus.UNAUTHENTICATED;
        if (!dialogShown && (!dialogStatus || auth.shouldUseCommandFallback(playerId, protocol, true))) {
            player.sendMessage(VelocityMessages.component(messages.prompt(auth.status(playerId)), messageFormat));
        }
    }

    @Subscribe
    public void onCommand(CommandExecuteEvent event) {
        if (!(event.getCommandSource() instanceof Player player)) {
            return;
        }
        if (CommandRoots.isExactRoot(event.getCommand(), "pnauthui")) {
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
        flow.quit(playerId);
    }

    @Override
    public void close() {
        deadlines.close();
        ui.close();
    }
}
