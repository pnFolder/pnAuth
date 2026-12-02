package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.access.AuthAccessService;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.event.PreAuthOperationEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Platform-neutral application layer. Proxy listeners translate native events into these methods
 * and only apply the returned decision; authentication policy remains in shared.
 */
public class AuthLifecycleCoordinator {
    private final AuthApi auth;
    private final AuthAccessService access;

    public AuthLifecycleCoordinator(AuthApi auth, AuthAccessService access) {
        this.auth = auth;
        this.access = access;
    }

    public CompletionStage<AdmissionDecision> admit(String username, String ip, int onlineFromIp) {
        return auth.checkAdmission(username, ip, onlineFromIp);
    }

    /**
     * Проверка входа до авторизации игрока. Сама решает, пускать ли игрока, и применяет решение к запросу.
     * Ошибка проверки становится отказом с сообщением о недоступной базе.
     */
    public CompletionStage<Void> preLogin(PreLoginRequest request) {
        return admit(request.getUsername(), request.getIp(), request.getOnlineFromIp()).handle((decision, error) -> {
            if (error != null) {
                request.deny(message("access.database"));
            } else if (!decision.allowed()) {
                request.deny(message(denialKey(decision.reason())));
            } else {
                request.setOnlineMode(decision.forceOnlineMode());
            }
            return null;
        });
    }

    public CompletionStage<JoinDecision> join(PlayerConnection player) {
        return auth.onJoin(player.uniqueId(), player.username(), player.ip())
            .thenApply(status -> new JoinDecision(
                status,
                auth.isAuthenticated(player.uniqueId()) ? JoinDecision.Route.BACKEND : JoinDecision.Route.AUTH_SERVER
            ));
    }

    public void quit(UUID uniqueId) {
        auth.onQuit(uniqueId);
    }

    public AuthAccessService.AccessDecision command(UUID uniqueId, String commandLine) {
        if (cancelled(AuthOperation.COMMAND, uniqueId, Map.of("command", commandRoot(commandLine)))) {
            return AuthAccessService.AccessDecision.DENY;
        }
        return access.command(uniqueId, commandLine);
    }

    public AuthAccessService.AccessDecision chat(UUID uniqueId) {
        if (cancelled(AuthOperation.CHAT, uniqueId, Map.of())) {
            return AuthAccessService.AccessDecision.DENY;
        }
        return access.chat(uniqueId);
    }

    public AuthAccessService.ServerAccessDecision server(UUID uniqueId, String serverName) {
        String resolvedName = serverName != null ? serverName : "";
        if (cancelled(AuthOperation.SERVER_ACCESS, uniqueId, Map.of("server", resolvedName))) {
            return AuthAccessService.ServerAccessDecision.REDIRECT_TO_AUTH;
        }
        return access.server(uniqueId, resolvedName);
    }

    public String authServerName() {
        return access.authServerName();
    }

    public List<String> authServerNames() {
        return access.authServerNames();
    }

    public boolean isAuthServer(String serverName) {
        return access.isAuthServer(serverName);
    }

    public String blockedMessage() {
        return access.blockedMessage();
    }

    public String authServerMissingMessage() {
        return access.authServerMissingMessage();
    }

    public String message(String key) {
        return access.message(key);
    }

    private boolean cancelled(AuthOperation operation, UUID uniqueId, Map<String, String> attributes) {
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

    private static String denialKey(AdmissionDecision.Reason reason) {
        return switch (reason) {
            case BANNED -> "access.banned";
            case ONLINE_IP_LIMIT -> "access.ip_online_limit";
            case POLICY_DENIED -> "access.blocked";
            default -> "access.ip_registered_limit";
        };
    }

    private static String commandRoot(String commandLine) {
        String value = commandLine != null ? commandLine.trim() : "";
        if (value.startsWith("/")) {
            value = value.substring(1);
        }
        int separator = value.indexOf(' ');
        return (separator < 0 ? value : value.substring(0, separator)).toLowerCase(Locale.ROOT);
    }
}
