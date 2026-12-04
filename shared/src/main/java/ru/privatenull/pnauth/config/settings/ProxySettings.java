package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.routing.ServerBalancerMode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Proxy routing configuration.
 *
 * The persistent YAML exposes only server groups. {@link #authServer()} and {@link #backendServer()}
 * are compatibility accessors for code paths that need the first configured target.
 */
public record ProxySettings(
    boolean requireServerAuth,
    List<String> authServers,
    List<String> backendServers,
    Map<String, String> forcedHosts,
    ServerBalancerMode balancerMode,
    int maxPlayersPerServer,
    Map<String, Integer> serverLimits,
    Map<String, ServerTargetType> serverTypes,
    boolean ownRefusal
) {
    public ProxySettings {
        authServers = authServers == null ? List.of() : List.copyOf(authServers);
        backendServers = backendServers == null ? List.of() : List.copyOf(backendServers);
        forcedHosts = forcedHosts == null ? Map.of() : Map.copyOf(forcedHosts);
        if (balancerMode == null) {
            throw new IllegalArgumentException("balancerMode must not be null");
        }
        serverLimits = serverLimits == null ? Map.of() : Map.copyOf(serverLimits);
        serverTypes = serverTypes == null ? Map.of() : Map.copyOf(serverTypes);

        validateGroup("servers.auth", authServers, true);
        validateGroup("servers.backend", backendServers, false);

        Set<String> authNames = new HashSet<>();
        for (String server : authServers) {
            authNames.add(server.toLowerCase(Locale.ROOT));
        }
        for (String backend : backendServers) {
            if (authNames.contains(backend.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException(
                    "Server '" + backend + "' is configured both as an auth server and a backend server. "
                        + "Keep authorization servers and lobby/backend servers in separate groups."
                );
            }
        }
        for (Map.Entry<String, String> entry : forcedHosts.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()
                || entry.getValue() == null || entry.getValue().isBlank()) {
                throw new IllegalArgumentException("servers.forced-hosts must not contain blank hostnames or server names");
            }
        }
        if (maxPlayersPerServer < 1) {
            throw new IllegalArgumentException("Server online limit must be greater than 0");
        }
        for (Map.Entry<String, Integer> entry : serverLimits.entrySet()) {
            String server = entry.getKey();
            Integer limit = entry.getValue();
            if (server == null || server.isBlank()) {
                throw new IllegalArgumentException("Server online limits must not contain a blank server name");
            }
            if (limit == null || limit < 1) {
                throw new IllegalArgumentException(
                    "Server '" + server + "' has invalid online limit " + limit + "; expected a value greater than 0"
                );
            }
        }
    }

    /** Отказ сервера показывается его же сообщением. */
    public ProxySettings(boolean requireServerAuth, List<String> authServers, List<String> backendServers,
                         Map<String, String> forcedHosts, ServerBalancerMode balancerMode, int maxPlayersPerServer,
                         Map<String, Integer> serverLimits, Map<String, ServerTargetType> serverTypes) {
        this(requireServerAuth, authServers, backendServers, forcedHosts, balancerMode, maxPlayersPerServer,
            serverLimits, serverTypes, false);
    }

    /** {@code true} — вместо сообщения сервера всегда свои карточки ({@code servers.yml → refusal-message}). */
    public ProxySettings withOwnRefusal(boolean own) {
        return new ProxySettings(requireServerAuth, authServers, backendServers, forcedHosts, balancerMode,
            maxPlayersPerServer, serverLimits, serverTypes, own);
    }

    public ProxySettings(boolean requireServerAuth, List<String> authServers) {
        this(requireServerAuth, authServers, List.of("hub"), Map.of(), ServerBalancerMode.LEAST_PLAYERS, 100, Map.of(), Map.of());
    }

    public ProxySettings(boolean requireServerAuth, List<String> authServers, List<String> backendServers) {
        this(requireServerAuth, authServers, backendServers, Map.of(), ServerBalancerMode.LEAST_PLAYERS, 100, Map.of(), Map.of());
    }

    public ProxySettings(
        boolean requireServerAuth,
        List<String> authServers,
        List<String> backendServers,
        Map<String, String> forcedHosts
    ) {
        this(requireServerAuth, authServers, backendServers, forcedHosts, ServerBalancerMode.LEAST_PLAYERS, 100, Map.of(), Map.of());
    }

    public ProxySettings(
        boolean requireServerAuth,
        List<String> authServers,
        List<String> backendServers,
        Map<String, String> forcedHosts,
        ServerBalancerMode balancerMode
    ) {
        this(requireServerAuth, authServers, backendServers, forcedHosts, balancerMode, 100, Map.of(), Map.of());
    }

    public ProxySettings(
        boolean requireServerAuth,
        List<String> authServers,
        List<String> backendServers,
        Map<String, String> forcedHosts,
        ServerBalancerMode balancerMode,
        int maxPlayersPerServer
    ) {
        this(requireServerAuth, authServers, backendServers, forcedHosts, balancerMode, maxPlayersPerServer, Map.of(), Map.of());
    }

    public ProxySettings(
        boolean requireServerAuth,
        List<String> authServers,
        List<String> backendServers,
        Map<String, String> forcedHosts,
        ServerBalancerMode balancerMode,
        int maxPlayersPerServer,
        Map<String, Integer> serverLimits
    ) {
        this(requireServerAuth, authServers, backendServers, forcedHosts, balancerMode, maxPlayersPerServer, serverLimits, Map.of());
    }

    /** Compatibility constructor for code written against the pre-v13 single-server model. */
    public ProxySettings(boolean requireServerAuth, String authServer) {
        this(requireServerAuth, authServer, "hub", Map.of());
    }

    /** Compatibility constructor for code written against the pre-v13 single-server model. */
    public ProxySettings(boolean requireServerAuth, String authServer, String backendServer) {
        this(requireServerAuth, authServer, backendServer, Map.of());
    }

    /** Compatibility constructor for code written against the pre-v13 single-server model. */
    public ProxySettings(
        boolean requireServerAuth,
        String authServer,
        String backendServer,
        Map<String, String> forcedHosts
    ) {
        this(
            requireServerAuth,
            authServer,
            backendServer,
            forcedHosts,
            backendServer != null && !backendServer.isBlank() ? List.of(backendServer) : List.of(),
            authServer != null && !authServer.isBlank() ? List.of(authServer) : List.of(),
            ServerBalancerMode.LEAST_PLAYERS,
            100,
            Map.of()
        );
    }

    /** Compatibility constructor for code written against the pre-v13 single-server model. */
    public ProxySettings(
        boolean requireServerAuth,
        String authServer,
        String backendServer,
        Map<String, String> forcedHosts,
        List<String> backendServers,
        List<String> authServers,
        ServerBalancerMode balancerMode,
        int maxPlayersPerServer,
        Map<String, Integer> serverLimits
    ) {
        this(
            requireServerAuth,
            authServers != null && !authServers.isEmpty()
                ? authServers
                : (authServer != null && !authServer.isBlank() ? List.of(authServer) : List.of()),
            backendServers != null && !backendServers.isEmpty()
                ? backendServers
                : (backendServer != null && !backendServer.isBlank() ? List.of(backendServer) : List.of()),
            forcedHosts,
            balancerMode,
            maxPlayersPerServer,
            serverLimits,
            Map.of()
        );
    }

    /** First configured auth target, retained for compatibility with older internal call sites. */
    public String authServer() {
        return authServers.get(0);
    }

    public String getAuthServer() {
        return authServer();
    }

    /** First configured backend target, or an empty string when post-auth transfer is disabled. */
    public String backendServer() {
        return backendServers.isEmpty() ? "" : backendServers.get(0);
    }

    public String getBackendServer() {
        return backendServer();
    }

    public List<String> getEffectiveBackendServers() {
        return backendServers;
    }

    public List<String> getEffectiveAuthServers() {
        return authServers;
    }

    public boolean hasBackendServer() {
        return !backendServers.isEmpty();
    }

    public boolean isAuthServer(String serverName) {
        if (serverName == null || serverName.isBlank()) {
            return false;
        }
        for (String server : authServers) {
            if (server.equalsIgnoreCase(serverName)) {
                return true;
            }
        }
        return false;
    }

    public boolean isBackendServer(String serverName) {
        if (serverName == null || serverName.isBlank()) {
            return false;
        }
        for (String server : backendServers) {
            if (server.equalsIgnoreCase(serverName)) {
                return true;
            }
        }
        return false;
    }

    public ServerTargetType serverType(String serverName) {
        if (serverName == null || serverName.isBlank()) {
            return ServerTargetType.SERVER;
        }
        ServerTargetType type = serverTypes.get(serverName.toLowerCase(Locale.ROOT));
        return type != null ? type : ServerTargetType.SERVER;
    }

    public ProxySettings requiringServerAuth() {
        if (requireServerAuth) {
            return this;
        }
        return new ProxySettings(
            true,
            authServers,
            backendServers,
            forcedHosts,
            balancerMode,
            maxPlayersPerServer,
            serverLimits,
            serverTypes,
            ownRefusal
        );
    }

    public static ProxySettings defaults() {
        return new ProxySettings(true, List.of("auth"), List.of("hub"), Map.of());
    }

    private static void validateGroup(String path, List<String> servers, boolean required) {
        if (required && servers.isEmpty()) {
            throw new IllegalArgumentException(
                path + " must contain at least one server. Example: - server: auth\n  online: 100"
            );
        }
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (String server : servers) {
            if (server == null || server.isBlank()) {
                throw new IllegalArgumentException(path + " contains an empty server name");
            }
            grouped.computeIfAbsent(server.toLowerCase(Locale.ROOT), ignored -> new ArrayList<>()).add(server);
        }
        List<String> duplicates = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : grouped.entrySet()) {
            if (entry.getValue().size() > 1) {
                duplicates.add(entry.getKey());
            }
        }
        if (!duplicates.isEmpty()) {
            throw new IllegalArgumentException(path + " contains duplicate servers: " + String.join(", ", duplicates));
        }
    }
}
