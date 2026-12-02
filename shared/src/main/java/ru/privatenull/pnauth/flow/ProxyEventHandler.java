package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.access.AuthAccessService;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.routing.ServerBalancer;
import ru.privatenull.pnauth.routing.ServerBalancerFactory;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Вся логика прокси-событий входа: выбор сервера, доступ к командам, чату и переходам, перенаправление.
 * Платформенные слушатели только создают запрос и передают его сюда.
 */
public class ProxyEventHandler {
    private final AuthLifecycleCoordinator lifecycle;
    private final AuthApi auth;
    private final AuthMessages messages;
    private final ProxySettings settings;
    private final NetworkProxy proxy;

    public ProxyEventHandler(
        AuthLifecycleCoordinator lifecycle,
        AuthApi auth,
        AuthMessages messages,
        ProxySettings settings,
        NetworkProxy proxy
    ) {
        this.lifecycle = lifecycle;
        this.auth = auth;
        this.messages = messages;
        this.settings = settings;
        this.proxy = proxy;
    }

    public CompletionStage<JoinDecision> join(PlayerConnection connection) {
        return lifecycle.join(connection);
    }

    public void quit(UUID uniqueId) {
        lifecycle.quit(uniqueId);
    }

    public CompletionStage<Void> chooseInitialServer(InitialServerRequest request) {
        return lifecycle.join(new PlayerConnection(request.getUniqueId(), request.getUsername(), request.getIp()))
            .handle((decision, error) -> {
                if (error != null) {
                    request.useServer(null);
                    request.disconnect(messages.text("access.database"));
                } else if (decision.route() == JoinDecision.Route.BACKEND) {
                    String backend = backendServer(request.getVirtualHost());
                    request.useServer(backend != null ? backend : authServer());
                } else {
                    String target = authServer();
                    request.useServer(target);
                    if (target == null) {
                        request.disconnect(lifecycle.authServerMissingMessage());
                    }
                }
                return null;
            });
    }

    public void command(CommandRequest request) {
        if (lifecycle.command(request.getUniqueId(), request.getCommandLine()) == AuthAccessService.AccessDecision.DENY) {
            request.deny(lifecycle.blockedMessage());
        }
    }

    public void chat(ChatRequest request) {
        boolean denied = request.isCommand()
            ? lifecycle.command(request.getUniqueId(), request.getMessage()) == AuthAccessService.AccessDecision.DENY
            : lifecycle.chat(request.getUniqueId()) == AuthAccessService.AccessDecision.DENY;
        if (denied) {
            request.deny(lifecycle.blockedMessage());
        }
    }

    public void serverConnect(ServerRequest request) {
        if (lifecycle.server(request.getUniqueId(), request.getServerName()) == AuthAccessService.ServerAccessDecision.ALLOW) {
            return;
        }
        String target = authServer();
        if (target == null || !request.redirect(target)) {
            request.deny(lifecycle.authServerMissingMessage());
        }
    }

    public void kicked(KickRequest request) {
        if (!lifecycle.isAuthServer(request.getServerName())) {
            return;
        }
        if (auth.isAuthenticated(request.getUniqueId())) {
            String backend = backendServer(request.getVirtualHost());
            if (backend != null && request.redirect(backend)) {
                return;
            }
        }
        request.disconnect(lifecycle.authServerMissingMessage());
    }

    private String authServer() {
        return select(settings.getEffectiveAuthServers());
    }

    private String backendServer(String virtualHost) {
        if (!settings.hasBackendServer() && settings.forcedHosts().isEmpty()) {
            return null;
        }
        List<String> targets = settings.getEffectiveBackendServers();
        String forced = virtualHost != null ? settings.forcedHosts().get(virtualHost.toLowerCase(Locale.ROOT)) : null;
        if (forced != null && !forced.isBlank()) {
            targets = List.of(forced);
        }
        if (targets.isEmpty()) {
            return null;
        }
        return select(targets);
    }

    private String select(List<String> targets) {
        ServerBalancer balancer = ServerBalancerFactory.create(
            settings.balancerMode(),
            settings.maxPlayersPerServer(),
            settings.serverLimits()
        );
        String selected = balancer.selectServer(targets, proxy).orElse(null);
        if (selected != null) {
            return selected;
        }
        return targets.isEmpty() ? null : targets.get(0);
    }
}
