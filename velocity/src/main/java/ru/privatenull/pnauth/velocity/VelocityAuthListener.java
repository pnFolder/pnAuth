package ru.privatenull.pnauth.velocity;

import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.PlayerChooseInitialServerEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.command.CommandRoots;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.flow.AuthLifecycleCoordinator;
import ru.privatenull.pnauth.flow.ProxyEventHandler;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.velocity.dialog.VelocityDialogCoordinator;

/**
 * Тонкий слушатель событий Velocity: создаёт запрос-обёртку и передаёт его {@link ProxyEventHandler}.
 * Диалоги и капча остаются здесь, потому что завязаны на платформенные окна.
 */
public class VelocityAuthListener {
    private final ProxyServer proxy;
    private final AuthApi auth;
    private final AuthLifecycleCoordinator lifecycle;
    private final MessageFormat messageFormat;
    private final VelocityDialogCoordinator dialogs;
    private final AuthMessages messages;
    private final ProxyEventHandler handler;

    public VelocityAuthListener(
        ProxyServer proxy,
        AuthApi auth,
        AuthLifecycleCoordinator lifecycle,
        MessageFormat messageFormat,
        ProxySettings proxySettings,
        VelocityDialogCoordinator dialogs,
        AuthMessages messages
    ) {
        this(proxy, auth, lifecycle, messageFormat, proxySettings, dialogs, messages, null);
    }

    public VelocityAuthListener(
        ProxyServer proxy,
        AuthApi auth,
        AuthLifecycleCoordinator lifecycle,
        MessageFormat messageFormat,
        ProxySettings proxySettings,
        VelocityDialogCoordinator dialogs,
        AuthMessages messages,
        NetworkProxy proxyAdapter
    ) {
        this.proxy = proxy;
        this.auth = auth;
        this.lifecycle = lifecycle;
        this.messageFormat = messageFormat;
        this.dialogs = dialogs;
        this.messages = messages;
        this.handler = new ProxyEventHandler(lifecycle, auth, messages, proxySettings, proxyAdapter);
    }

    @Subscribe
    public EventTask onPreLogin(PreLoginEvent event) {
        return EventTask.resumeWhenComplete(
            lifecycle.preLogin(new VelocityPreLoginRequest(event, proxy, messageFormat)).toCompletableFuture()
        );
    }

    @Subscribe
    public EventTask onChooseInitialServer(PlayerChooseInitialServerEvent event) {
        return EventTask.resumeWhenComplete(
            handler.chooseInitialServer(new VelocityInitialServerRequest(event, proxy, messageFormat)).toCompletableFuture()
        );
    }

    @Subscribe
    public void onServerPostConnect(ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        String current = player.getCurrentServer()
            .map(connection -> connection.getServerInfo().getName())
            .orElse("");
        if (!lifecycle.isAuthServer(current) || auth.isAuthenticated(player.getUniqueId())) {
            return;
        }
        AuthStatus status = auth.status(player.getUniqueId());
        boolean dialogShown = dialogs != null && dialogs.show(player, status);
        boolean dialogStatus = status == AuthStatus.UNREGISTERED || status == AuthStatus.UNAUTHENTICATED;
        int protocol = player.getProtocolVersion().getProtocol();
        boolean platformSupportsDialogs = dialogs != null && dialogs.available();
        if (!dialogShown && (!dialogStatus || auth.shouldUseCommandFallback(player.getUniqueId(), protocol, platformSupportsDialogs))) {
            player.sendMessage(VelocityMessages.component(messages.prompt(auth.status(player.getUniqueId())), messageFormat));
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
            && dialogs != null
            && !dialogs.allowAuthenticationCommand(player)) {
            event.setResult(CommandExecuteEvent.CommandResult.denied());
            dialogs.requestCaptcha(player);
            return;
        }
        handler.command(new VelocityCommandRequest(event, player, messageFormat));
    }

    @Subscribe
    public void onServerPreConnect(ServerPreConnectEvent event) {
        handler.serverConnect(new VelocityServerRequest(event, proxy, messageFormat));
    }

    @Subscribe
    public void onKickedFromServer(KickedFromServerEvent event) {
        handler.kicked(new VelocityKickRequest(event, proxy, messageFormat));
    }
}
