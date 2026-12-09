package ru.privatenull.pnauth.flow;

import java.util.stream.Stream;
import ru.privatenull.pnauth.routing.ServerHealth;
import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.config.files.ServersFile;
import ru.privatenull.pnauth.config.Config;
import org.pnfolder.pnlibrary.api.chat.style.ChatTone;
import org.pnfolder.pnlibrary.api.logging.LogLevel;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.plugin.metadata.PluginMessages;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.config.AuthConfig;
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
import ru.privatenull.pnauth.limbo.LimboDownloads;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.routing.ServerBalancerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.function.Predicate;
import ru.privatenull.pnauth.command.CommandRoots;

/**
 * Единая точка координации прокси-потока: pre-login, выбор начального сервера,
 * проверка доступа к командам/чату/переходам и перенаправление при кике.
 */
public final class ProxyAuthFlow {
    private final AuthApi auth;
    private final AuthMessages messages;
    private final NetworkProxy proxy;
    private volatile LinkRequirements links;

    /** Серверы только для игроков с привязкой (messengers/common.yml → link). */
    public void links(LinkRequirements links) {
        this.links = links;
    }

    public ProxyAuthFlow(
        AuthApi auth,
        AuthMessages messages,
        NetworkProxy proxy
    ) {
        this.auth = auth;
        this.messages = messages;
        this.proxy = proxy;
    }

    private volatile OnlinePresence presence;

    /** Защита от второго входа через другой прокси; {@code null} — прокси один. */
    public OnlinePresence presence() {
        return presence;
    }

    public void presence(OnlinePresence value) {
        this.presence = value;
    }

    public CompletionStage<Void> preLogin(PreLoginRequest request) {
        // handleAsync: проверка «ник уже играет» ждёт ответа и не должна занимать поток, который его принесёт.
        return auth.checkAdmission(request.getUsername(), request.getIp(), request.getOnlineFromIp())
            .handleAsync((decision, error) -> {
                if (error != null) {
                    request.deny(Config.TEXTS.LOGIN.ACCESS.DATABASE.text());
                } else if (!decision.allowed()) {
                    request.deny(denialText(decision, request.getUsername()));
                } else {
                    Message elsewhere = elsewhere(request.getUsername());
                    if (elsewhere != null) {
                        request.deny(messages.text(elsewhere));
                    } else {
                        request.setOnlineMode(decision.forceOnlineMode());
                    }
                }
                return null;
            });
    }

    /** Отказ, если ник уже играет через другой прокси или это нельзя проверить; {@code null} — пускать. */
    private Message elsewhere(String username) {
        OnlinePresence current = presence;
        if (current == null) {
            return null;
        }
        try {
            return current.heldElsewhere(username) ? Config.TEXTS.LOGIN.ACCESS.ALREADY_ONLINE : null;
        } catch (RuntimeException databaseDown) {
            // Не знаем, где играет ник, — не пускаем: так второй вход точно не случится.
            return Config.TEXTS.LOGIN.ACCESS.DATABASE;
        }
    }

    public CompletionStage<Void> chooseInitialServer(InitialServerRequest request) {
        return auth.onJoin(request.getUniqueId(), request.getUsername(), request.getIp())
            .handle((status, error) -> {
                if (error != null) {
                    request.useServer(null);
                    request.disconnect(Config.TEXTS.LOGIN.ACCESS.DATABASE.text());
                } else if (auth.isAuthenticated(request.getUniqueId())
                    && !InstantHold.holding(request.getUniqueId(), System.currentTimeMillis())) {
                    String backend = selectBackendServer(request.getVirtualHost());
                    request.useServer(backend != null ? backend : selectAuthServer(request.getVirtualHost()));
                } else {
                    String target = selectAuthServer(request.getVirtualHost());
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
            request.deny(Config.TEXTS.LOGIN.ACCESS.BLOCKED.text());
        }
    }

    public void chat(ChatRequest request) {
        boolean allowed = request.isCommand()
            ? allowCommand(request.getUniqueId(), request.getMessage())
            : allowChat(request.getUniqueId());
        if (!allowed) {
            request.deny(Config.TEXTS.LOGIN.ACCESS.BLOCKED.text());
        }
    }

    /** Для перехвата чата на уровне пакетов. */
    public boolean chatAllowed(UUID uniqueId) {
        return allowChat(uniqueId);
    }

    public void serverConnect(ServerRequest request) {
        String serverName = request.getServerName() != null ? request.getServerName() : "";
        boolean allowed = !firePreAuthEvent(AuthOperation.SERVER_ACCESS, request.getUniqueId(), Map.of("server", serverName))
            && (!Config.SERVERS.REQUIRE_AUTH_BEFORE_SERVER || auth.isAuthenticated(request.getUniqueId()) || Config.SERVERS.isAuthServer(serverName));
        if (allowed) {
            LinkRequirements requirements = links;
            if (requirements != null && !Config.SERVERS.isAuthServer(serverName)
                && !requirements.mayEnter(request.getUniqueId(), serverName)) {
                request.deny(Config.TEXTS.MESSENGERS.LINK.REQUIRED_SERVER.text(Map.of("server", serverName)));
            }
            return;
        }
        String target = selectAuthServer(null);
        if (target == null || !request.redirect(target)) {
            request.deny(authServerMissingMessage());
        }
    }

    public void kicked(KickRequest request) {
        if (!Config.SERVERS.isAuthServer(request.getServerName())) {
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
        return Config.SERVERS.isAuthServer(serverName);
    }

    public String selectBackendServer(String virtualHost) {
        return selectBackendServer(proxy, virtualHost);
    }

    public static String selectBackendServer(NetworkProxy proxy, String virtualHost) {
        List<String> targets = Config.SERVERS.backendServers();
        String forced = ServersFile.forHost(Config.SERVERS.forcedHosts(), virtualHost);
        if (forced != null && !forced.isBlank()) {
            targets = List.of(forced);
        }
        return targets.isEmpty() ? null : selectFrom(proxy, targets);
    }

    public static void warnUnregisteredServers(
        AuthConfig config,
        Predicate<String> serverRegistered,
        String proxyConfigName,
        PluginMessages messages
    ) {
        // Лобби не скачалось: одной понятной карточки достаточно, замечание о маршрутах только запутает.
        if (LimboDownloads.showNotice(messages)) {
            return;
        }
        List<String> warnings = findServerTargetWarnings(config, serverRegistered, proxyConfigName);
        if (warnings.isEmpty()) {
            return;
        }
        boolean hasAuthWarning = warnings.stream().anyMatch(warning -> warning.contains("servers.auth"));
        List<String> steps = new ArrayList<>();
        steps.add("Укажите реальные серверы из " + proxyConfigName + " в config.yml");
        if (hasAuthWarning) {
            steps.add("Или включите встроенный Limbo: limbo.enabled: true (server-name: " + config.files().limbo.SERVER_NAME + ")");
        }
        messages.card(ChatTone.FAILURE, "ПРОВЕРКА МАРШРУТИЗАЦИИ")
            .solid()
            .owner("x.x", "не все серверы найдены в " + proxyConfigName)
            .blank()
            .detail("Конфиг", "config.yml")
            .detail("Прокси", proxyConfigName)
            .blank()
            .section("Что проверить", warnings)
            .blank()
            .section("Как исправить", steps)
            .blank()
            .status("Плагин продолжает работу")
            .record(
                LogLevel.WARNING,
                "Проверьте маршрутизацию серверов в config.yml и " + proxyConfigName + ": "
                    + String.join("; ", warnings)
            )
            .send();
    }

    public static List<String> findServerTargetWarnings(
        AuthConfig config,
        Predicate<String> serverRegistered,
        String proxyConfigName
    ) {
        List<String> warnings = new ArrayList<>();
        ServersFile servers = config.files().servers;
        LimboFile limbo = config.files().limbo;

        for (String target : servers.authServers()) {
            boolean providedByEmbeddedLimbo = servers.serverType(target, limbo) == ServerTargetType.LIMBO;
            if (!providedByEmbeddedLimbo && !serverRegistered.test(target)) {
                warnings.add("Сервер авторизации '" + target + "' (servers.auth) не найден в " + proxyConfigName);
            }
        }
        for (String target : servers.backendServers()) {
            if (!serverRegistered.test(target)) {
                warnings.add("Основной сервер '" + target + "' (servers.backend) не найден в " + proxyConfigName);
            }
        }
        for (Map.Entry<String, String> entry : servers.forcedHosts().entrySet()) {
            String host = entry.getKey();
            String target = entry.getValue();
            if (!serverRegistered.test(target)) {
                warnings.add("Хост '" + host + "' (forced-hosts) указывает на неизвестный сервер '" + target + "'");
            }
        }

        return List.copyOf(warnings);
    }

    private String selectAuthServer(String virtualHost) {
        String forced = ServersFile.forHost(Config.SERVERS.authForcedHosts(), virtualHost);
        return selectFrom(proxy, forced != null ? List.of(forced) : Config.SERVERS.authServers());
    }

    private static String selectFrom(NetworkProxy proxy, List<String> targets) {
        if (targets.isEmpty()) {
            return null;
        }
        ServerHealth.refresh(Stream.concat(Config.SERVERS.authServers().stream(), Config.SERVERS.backendServers().stream()).toList(),
            Config.SERVERS.HEALTH_CHECK_EVERY, System.currentTimeMillis());
        List<String> alive = ServerHealth.alive(targets);
        if (alive.isEmpty() && !Config.SERVERS.SEND_TO_DEAD_IF_NO_CHOICE) {
            return null;
        }
        targets = alive.isEmpty() ? targets : alive;
        return ServerBalancerFactory.create(
            Config.SERVERS.balancer(),
            Config.SERVERS.defaultLimit(),
            Config.SERVERS.limits()
        ).selectServer(targets, proxy).orElse(targets.get(0));
    }

    private boolean allowCommand(UUID uniqueId, String commandLine) {
        String root = commandName(commandLine);
        if (firePreAuthEvent(AuthOperation.COMMAND, uniqueId, Map.of("command", root))) {
            return false;
        }
        return auth.isAuthenticated(uniqueId) || Config.MAIN.BEFORE_LOGIN.allowedCommands(Config.COMMANDS).contains(root)
            || CommandRoots.CAPTCHA.equals(root);
    }

    private boolean allowChat(UUID uniqueId) {
        if (firePreAuthEvent(AuthOperation.CHAT, uniqueId, Map.of())) {
            return false;
        }
        return !Config.MAIN.BEFORE_LOGIN.BLOCK_CHAT || auth.isAuthenticated(uniqueId);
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
        if (LimboDownloads.failure().isPresent()) {
            return "<color:#FFC27A>Вход временно недоступен.</color><newline>"
                + "<color:#C2CBD3>Мы уже чиним, зайдите чуть позже.</color>";
        }
        return Config.TEXTS.LOGIN.ACCESS.AUTH_SERVER_MISSING.text(Map.of("server", String.join(", ", Config.SERVERS.authServers())));
    }

    /** Отказ по лимиту регистраций называет аккаунты с этого IP, чтобы игрок зашёл в свой. */
    /** Текст отказа для игрока. */
    public String denialText(AdmissionDecision decision, String username) {
        if (decision.reason() == AdmissionDecision.Reason.INVALID_NAME) {
            return Config.TEXTS.SECURITY.ACCESS.INVALID_NAME.text(Map.of("name", username != null ? username : ""));
        }
        if (decision.reason() == AdmissionDecision.Reason.WRONG_NAME_CASE && !decision.accounts().isEmpty()) {
            return Config.TEXTS.SECURITY.ACCESS.WRONG_NAME_CASE.text(Map.of("name", username != null ? username : "", "correct_name", decision.accounts().get(0)));
        }
        return denialText(decision);
    }

    private String denialText(AdmissionDecision decision) {
        if (decision.reason() == AdmissionDecision.Reason.REGISTERED_IP_LIMIT && !decision.accounts().isEmpty()) {
            return Config.TEXTS.SECURITY.ACCESS.IP_REGISTERED_LIMIT_ACCOUNTS.text(Map.of("accounts", MultiAccountAlerts.names(decision.accounts(), messages.formats())));
        }
        if (decision.reason() == AdmissionDecision.Reason.LOCKED_OUT) {
            long seconds = Math.max(1, decision.waitSeconds());
            return Config.TEXTS.LOGIN.ACCESS.LOCKED.text(Map.of("seconds", Long.toString(seconds),
                "duration", messages.formats().duration(seconds)));
        }
        if (decision.reason() == AdmissionDecision.Reason.REJOIN_DELAY) {
            return Config.TEXTS.SECURITY.ACCESS.REJOIN_DELAY.text(Map.of("seconds", Long.toString(Math.max(1, decision.waitSeconds()))));
        }
        return messages.text(denial(decision.reason()));
    }

    private static Message denial(AdmissionDecision.Reason reason) {
        return switch (reason) {
            case BANNED -> Config.TEXTS.SECURITY.ACCESS.BANNED;
            case FROZEN -> Config.TEXTS.LOGIN.ACCESS.FROZEN;
            case ONLINE_IP_LIMIT -> Config.TEXTS.SECURITY.ACCESS.IP_ONLINE_LIMIT;
            case POLICY_DENIED -> Config.TEXTS.LOGIN.ACCESS.BLOCKED;
            default -> Config.TEXTS.SECURITY.ACCESS.IP_REGISTERED_LIMIT;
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
