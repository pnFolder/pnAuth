package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.settings.AccessSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.config.settings.ServerTargetType;
import ru.privatenull.pnauth.event.PreAuthOperationEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.flow.request.ChatRequest;
import ru.privatenull.pnauth.flow.request.CommandRequest;
import ru.privatenull.pnauth.flow.request.InitialServerRequest;
import ru.privatenull.pnauth.flow.request.KickRequest;
import ru.privatenull.pnauth.flow.request.PreLoginRequest;
import ru.privatenull.pnauth.flow.request.ServerRequest;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.routing.ServerBalancerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.function.Predicate;

/**
 * Единая точка координации прокси-потока: pre-login, выбор начального сервера,
 * проверка доступа к командам/чату/переходам и перенаправление при кике.
 */
public final class ProxyAuthFlow {
    private final AuthApi auth;
    private final ProxySettings proxySettings;
    private final AccessSettings accessSettings;
    private final AuthMessages messages;
    private final NetworkProxy proxy;

    public ProxyAuthFlow(
        AuthApi auth,
        ProxySettings proxySettings,
        AccessSettings accessSettings,
        AuthMessages messages,
        NetworkProxy proxy
    ) {
        this.auth = auth;
        this.proxySettings = proxySettings;
        this.accessSettings = accessSettings;
        this.messages = messages;
        this.proxy = proxy;
    }

    public CompletionStage<Void> preLogin(PreLoginRequest request) {
        return auth.checkAdmission(request.getUsername(), request.getIp(), request.getOnlineFromIp())
            .handle((decision, error) -> {
                if (error != null) {
                    request.deny(messages.text("access.database"));
                } else if (!decision.allowed()) {
                    request.deny(messages.text(denialKey(decision.reason())));
                } else {
                    request.setOnlineMode(decision.forceOnlineMode());
                }
                return null;
            });
    }

    public CompletionStage<Void> chooseInitialServer(InitialServerRequest request) {
        return auth.onJoin(request.getUniqueId(), request.getUsername(), request.getIp())
            .handle((status, error) -> {
                if (error != null) {
                    request.useServer(null);
                    request.disconnect(messages.text("access.database"));
                } else if (auth.isAuthenticated(request.getUniqueId())) {
                    String backend = selectBackendServer(request.getVirtualHost());
                    request.useServer(backend != null ? backend : selectAuthServer());
                } else {
                    String target = selectAuthServer();
                    request.useServer(target);
                    if (target == null) {
                        request.disconnect(authServerMissingMessage());
                    }
                }
                return null;
            });
    }

    public void join(PlayerConnection connection) {
        auth.onJoin(connection.uniqueId(), connection.username(), connection.ip());
    }

    public void quit(UUID uniqueId) {
        auth.onQuit(uniqueId);
    }

    public void command(CommandRequest request) {
        if (!allowCommand(request.getUniqueId(), request.getCommandLine())) {
            request.deny(messages.text("access.blocked"));
        }
    }

    public void chat(ChatRequest request) {
        boolean allowed = request.isCommand()
            ? allowCommand(request.getUniqueId(), request.getMessage())
            : allowChat(request.getUniqueId());
        if (!allowed) {
            request.deny(messages.text("access.blocked"));
        }
    }

    public void serverConnect(ServerRequest request) {
        String serverName = request.getServerName() != null ? request.getServerName() : "";
        boolean allowed = !firePreAuthEvent(AuthOperation.SERVER_ACCESS, request.getUniqueId(), Map.of("server", serverName))
            && (!proxySettings.requireServerAuth() || auth.isAuthenticated(request.getUniqueId()) || proxySettings.isAuthServer(serverName));
        if (allowed) {
            return;
        }
        String target = selectAuthServer();
        if (target == null || !request.redirect(target)) {
            request.deny(authServerMissingMessage());
        }
    }

    public void kicked(KickRequest request) {
        if (!proxySettings.isAuthServer(request.getServerName())) {
            return;
        }
        if (auth.isAuthenticated(request.getUniqueId())) {
            String backend = selectBackendServer(request.getVirtualHost());
            if (backend != null && request.redirect(backend)) {
                return;
            }
        }
        request.disconnect(authServerMissingMessage());
    }

    public boolean isAuthServer(String serverName) {
        return proxySettings.isAuthServer(serverName);
    }

    public String selectBackendServer(String virtualHost) {
        return selectBackendServer(proxySettings, proxy, virtualHost);
    }

    public static String selectBackendServer(ProxySettings settings, NetworkProxy proxy, String virtualHost) {
        if (!settings.hasBackendServer() && settings.forcedHosts().isEmpty()) {
            return null;
        }
        List<String> targets = settings.getEffectiveBackendServers();
        String forced = virtualHost != null ? settings.forcedHosts().get(virtualHost.toLowerCase(Locale.ROOT)) : null;
        if (forced != null && !forced.isBlank()) {
            targets = List.of(forced);
        }
        return targets.isEmpty() ? null : selectFrom(settings, proxy, targets);
    }

    public static void validateServerTargets(
        AuthConfig config,
        Predicate<String> serverRegistered,
        String proxyConfigName
    ) {
        List<String> errors = new ArrayList<>();
        ProxySettings settings = config.proxy();

        for (String target : settings.getEffectiveAuthServers()) {
            boolean providedByEmbeddedLimbo = settings.serverType(target) == ServerTargetType.LIMBO;
            if (!providedByEmbeddedLimbo && !serverRegistered.test(target)) {
                errors.add(
                    "Auth server '" + target + "' from servers.auth is not registered in " + proxyConfigName + ". "
                        + "Register it there, remove it from servers.auth, or use the embedded Limbo route '"
                        + config.limbo().serverName() + "'."
                );
            }
        }
        for (String target : settings.getEffectiveBackendServers()) {
            if (!serverRegistered.test(target)) {
                errors.add(
                    "Backend server '" + target + "' from servers.backend is not registered in " + proxyConfigName + ". "
                        + "Register the lobby/backend server or remove it from servers.backend."
                );
            }
        }
        for (Map.Entry<String, String> entry : settings.forcedHosts().entrySet()) {
            String host = entry.getKey();
            String target = entry.getValue();
            if (!serverRegistered.test(target)) {
                errors.add(
                    "Forced host '" + host + "' points to unknown backend server '" + target
                        + "'. Register that server in " + proxyConfigName + "."
                );
            }
        }

        if (!errors.isEmpty()) {
            throw new ProxyConfigurationException("Invalid server routing configuration:\n - " + String.join("\n - ", errors));
        }
    }

    public static final class ProxyConfigurationException extends IllegalArgumentException {
        private ProxyConfigurationException(String message) {
            super(message);
        }
    }

    private String selectAuthServer() {
        return selectFrom(proxySettings, proxy, proxySettings.getEffectiveAuthServers());
    }

    private static String selectFrom(ProxySettings settings, NetworkProxy proxy, List<String> targets) {
        if (targets.isEmpty()) {
            return null;
        }
        return ServerBalancerFactory.create(
            settings.balancerMode(),
            settings.maxPlayersPerServer(),
            settings.serverLimits()
        ).selectServer(targets, proxy).orElse(targets.get(0));
    }

    private boolean allowCommand(UUID uniqueId, String commandLine) {
        String root = commandName(commandLine);
        if (firePreAuthEvent(AuthOperation.COMMAND, uniqueId, Map.of("command", root))) {
            return false;
        }
        return auth.isAuthenticated(uniqueId) || accessSettings.unauthenticatedCommands().contains(root);
    }

    private boolean allowChat(UUID uniqueId) {
        if (firePreAuthEvent(AuthOperation.CHAT, uniqueId, Map.of())) {
            return false;
        }
        return !accessSettings.blockChat() || auth.isAuthenticated(uniqueId);
    }

    private boolean firePreAuthEvent(AuthOperation operation, UUID uniqueId, Map<String, String> attributes) {
        AuthUser user = auth.user(uniqueId).orElse(null);
        PreAuthOperationEvent event = new PreAuthOperationEvent(
            new AuthOperationContext(
                operation,
                uniqueId,
                user != null ? user.username() : "",
                user != null ? user.lastIp() : null,
                attributes
            )
        );
        auth.events().callEvent(event);
        return event.cancelled();
    }

    private String authServerMissingMessage() {
        return messages.text(
            "access.auth_server_missing",
            Map.of("server", String.join(", ", proxySettings.authServers()))
        );
    }

    private static String denialKey(AdmissionDecision.Reason reason) {
        return switch (reason) {
            case BANNED -> "access.banned";
            case ONLINE_IP_LIMIT -> "access.ip_online_limit";
            case POLICY_DENIED -> "access.blocked";
            default -> "access.ip_registered_limit";
        };
    }

    private static String commandName(String commandLine) {
        String command = commandLine != null ? commandLine.trim().toLowerCase(Locale.ROOT) : "";
        if (command.startsWith("/")) {
            command = command.substring(1);
        }
        int separator = command.indexOf(' ');
        return separator < 0 ? command : command.substring(0, separator);
    }
}
