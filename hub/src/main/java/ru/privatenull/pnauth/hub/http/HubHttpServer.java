package ru.privatenull.pnauth.hub.http;

import ru.privatenull.pnauth.hub.config.HubConfig;
import ru.privatenull.pnauth.hub.service.HubCredentialService;
import ru.privatenull.pnauth.hub.service.HubEventBroker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;
import ru.privatenull.pnauth.hub.wire.request.AddonEntriesRequest;
import ru.privatenull.pnauth.hub.wire.request.AddonKeyRequest;
import ru.privatenull.pnauth.hub.wire.request.AddonPutRequest;
import ru.privatenull.pnauth.hub.wire.request.AdminPasswordRequest;
import ru.privatenull.pnauth.hub.wire.request.AdmissionRequest;
import ru.privatenull.pnauth.hub.wire.request.BeginTotpRequest;
import ru.privatenull.pnauth.hub.wire.request.ChangePasswordRequest;
import ru.privatenull.pnauth.hub.wire.request.CredentialRequest;
import ru.privatenull.pnauth.hub.wire.request.DisableTotpRequest;
import ru.privatenull.pnauth.hub.wire.request.PlayerRequest;
import ru.privatenull.pnauth.hub.wire.request.TotpCodeRequest;
import ru.privatenull.pnauth.hub.wire.request.UnregisterRequest;
import ru.privatenull.pnauth.hub.wire.request.UsernameRequest;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import ru.privatenull.pnauth.storage.AuthBackupService;

public class HubHttpServer implements AutoCloseable {
    private static final int PER_PLAYER = 30;

    private final HubConfig.Runtime config;
    private final HubCredentialService credentials;
    private final ObjectMapper json = new ObjectMapper();
    private final HubRequestAuthenticator authenticator;
    private final ConcurrentHashMap<String, Window> limits = new ConcurrentHashMap<>();
    private final HubEventBroker events;
    private final ExecutorService executor = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "pnauth-hub-http");
        thread.setDaemon(true);
        return thread;
    });
    private final HttpServer server;

    public HubHttpServer(HubConfig.Runtime config, HubCredentialService credentials) throws IOException {
        this(config, credentials, new HubEventBroker(
                config.databaseUrl(),
                config.databaseUsername(),
                config.databasePassword()
        ));
    }

    public HubHttpServer(
            HubConfig.Runtime config,
            HubCredentialService credentials,
            HubEventBroker events
    ) throws IOException {
        this.config = config;
        this.credentials = credentials;
        this.events = events;
        this.authenticator = new HubRequestAuthenticator(config.clients(), config.timestampToleranceSeconds());
        this.server = HttpServer.create(new InetSocketAddress(config.host(), config.port()), 0);
        this.server.createContext("/api/v1/health", this::health);
        this.server.createContext("/api/v1/auth/lookup", exchange -> secured(exchange, PlayerRequest.class, credentials::lookup));
        this.server.createContext("/api/v1/auth/register", exchange -> secured(exchange, CredentialRequest.class, credentials::register));
        this.server.createContext("/api/v1/auth/verify", exchange -> secured(exchange, CredentialRequest.class, credentials::verify));
        this.server.createContext("/api/v1/auth/change-password", exchange -> secured(exchange, ChangePasswordRequest.class, credentials::changePassword));
        this.server.createContext("/api/v1/totp/begin", exchange -> secured(exchange, BeginTotpRequest.class, credentials::beginTotp));
        this.server.createContext("/api/v1/totp/confirm", exchange -> secured(exchange, TotpCodeRequest.class, credentials::confirmTotp));
        this.server.createContext("/api/v1/totp/verify", exchange -> secured(exchange, TotpCodeRequest.class, credentials::verifyTotp));
        this.server.createContext("/api/v1/totp/disable", exchange -> secured(exchange, DisableTotpRequest.class, credentials::disableTotp));
        this.server.createContext("/api/v1/admin/accounts", exchange -> secured(exchange, Map.class, credentials::accounts));
        this.server.createContext("/api/v1/account/record-login", exchange -> secured(exchange, CredentialRequest.class, credentials::recordLogin));
        this.server.createContext("/api/v1/account/reassign", exchange -> secured(exchange, PlayerRequest.class, credentials::reassign));
        this.server.createContext("/api/v1/account/forget-session", exchange -> secured(exchange, PlayerRequest.class, credentials::forgetSession));
        this.server.createContext("/api/v1/account/unregister", exchange -> secured(exchange, UnregisterRequest.class, credentials::unregister));
        this.server.createContext("/api/v1/admin/unregister", exchange -> secured(exchange, UsernameRequest.class, credentials::adminUnregister));
        this.server.createContext("/api/v1/admin/change-password", exchange -> secured(exchange, AdminPasswordRequest.class, credentials::adminChangePassword));
        this.server.createContext("/api/v1/admin/register", exchange -> secured(exchange, AdminPasswordRequest.class, credentials::forceRegister));
        this.server.createContext("/api/v1/admin/toggle-premium", exchange -> secured(exchange, UsernameRequest.class, credentials::togglePremium));
        this.server.createContext("/api/v1/account/premium", exchange -> secured(exchange, UsernameRequest.class, credentials::premium));
        this.server.createContext("/api/v1/account/premium-trial", exchange -> secured(exchange, Map.class, credentials::premiumTrial));
        this.server.createContext("/api/v1/admission/check", exchange -> secured(exchange, AdmissionRequest.class, credentials::admission));
        this.server.createContext("/api/v1/addon/claim", exchange -> secured(exchange, Map.class, credentials::addonClaim));
        this.server.createContext("/api/v1/addon/release", exchange -> secured(exchange, Map.class, credentials::addonRelease));
        this.server.createContext("/api/v1/addon/get", exchange -> secured(exchange, AddonKeyRequest.class, credentials::addonGet));
        this.server.createContext("/api/v1/addon/entries", exchange -> secured(exchange, AddonEntriesRequest.class, credentials::addonEntries));
        this.server.createContext("/api/v1/addon/put", exchange -> secured(exchange, AddonPutRequest.class, credentials::addonPut));
        this.server.createContext("/api/v1/addon/delete", exchange -> secured(exchange, AddonKeyRequest.class, credentials::addonDelete));
        this.server.createContext("/api/v1/events/publish", exchange -> secured(exchange, HubEventWire.class, event -> Map.of("sequence", events.publish(event))));
        this.server.createContext("/api/v1/events/poll", this::pollEvents);
        this.server.setExecutor(this.executor);
    }

    /** {@code /pnauth backup} с прокси. */
    public void serveBackups(AuthBackupService backups) {
        server.createContext("/api/v1/admin/backup", exchange -> secured(exchange, Map.class, request -> {
            String action = String.valueOf(request.get("action"));
            return switch (action) {
                case "create" -> Map.of("backup", describe(backups.create().join()));
                case "list" -> Map.of("backups", backups.list().join().stream().map(HubHttpServer::describe).toList());
                case "restore" -> restore(backups, String.valueOf(request.get("file")));
                default -> throw new IllegalArgumentException(action);
            };
        }));
    }

    private static Map<String, Object> describe(AuthBackupService.Backup backup) {
        return Map.of("name", backup.name(), "createdAt", backup.createdAt().toEpochMilli(), "size", backup.size(),
            "accounts", backup.accounts());
    }

    private static Map<String, Object> restore(AuthBackupService backups, String file) {
        try {
            var restored = backups.restore(file).join();
            return Map.of("status", "SUCCESS", "accounts", restored.accounts(), "skipped", restored.skipped(),
                "addonRows", restored.addonRows());
        } catch (CompletionException failure) {
            if (failure.getCause() instanceof IllegalArgumentException) {
                return Map.of("status", "NOT_FOUND");
            }
            throw failure;
        }
    }

    /** Раздаёт прокси настройки: по имени клиента — набор файлов. */
    public void serveConfig(Function<String, ?> files) {
        server.createContext("/api/v1/config",
            exchange -> securedFor(exchange, Map.class, (client, request) -> files.apply(client)));
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public HubEventBroker events() {
        return events;
    }

    public void registerAddonRoute(String path, HttpHandler handler) {
        if (path == null || !path.startsWith("/addons/")) {
            throw new IllegalArgumentException("Addon HTTP routes must begin with /addons/");
        }
        server.createContext(path, handler);
    }

    private void health(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            respond(exchange, 405, Map.of("error", "method_not_allowed"));
            return;
        }
        respond(exchange, 200, Map.of("status", "ok", "service", "pnauth-hub"));
    }

    private void pollEvents(HttpExchange exchange) {
        try {
            if (!"GET".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, Map.of("error", "method_not_allowed"));
                return;
            }
            byte[] body = new byte[0];
            String clientId = authenticator.authenticate("GET", exchange.getRequestURI().getPath(), exchange.getRequestHeaders(), body);
            if (clientId == null) {
                respond(exchange, 401, Map.of("error", "unauthorized"));
                return;
            }
            long after = parseAfterQuery(exchange.getRequestURI().getRawQuery());
            String node = parseQueryParam(exchange.getRequestURI().getRawQuery(), "node");
            respond(exchange, 200, events.poll(clientId, node, after));
        } catch (Exception ignored) {
            respondQuietly(exchange, 400, Map.of("error", "invalid_request"));
        } finally {
            exchange.close();
        }
    }

    private static boolean guessable(String path) {
        return path.equals("/api/v1/auth/verify") || path.equals("/api/v1/auth/register")
                || path.equals("/api/v1/auth/change-password") || path.startsWith("/api/v1/totp/")
                || path.equals("/api/v1/account/unregister");
    }

    private <T, R> void secured(HttpExchange exchange, Class<T> type, Function<T, R> action) {
        securedFor(exchange, type, (client, request) -> action.apply(request));
    }

    private <T, R> void securedFor(HttpExchange exchange, Class<T> type,
                                   BiFunction<String, T, R> action) {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, Map.of("error", "method_not_allowed"));
                return;
            }
            byte[] body = readBounded(exchange);
            String clientId = authenticator.authenticate(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders(),
                    body
            );
            if (clientId == null) {
                respond(exchange, 401, Map.of("error", "unauthorized"));
                return;
            }
            // Лимит только на запросы с паролем или кодом. Остальное идёт на каждый вход и не должно его съедать.
            if (guessable(exchange.getRequestURI().getPath()) && !allow(clientId, body)) {
                respond(exchange, 429, Map.of("error", "rate_limited"));
                return;
            }
            T request = json.readValue(body, type);
            respond(exchange, 200, action.apply(clientId, request));
        } catch (RequestTooLargeException ignored) {
            respondQuietly(exchange, 413, Map.of("error", "request_too_large"));
        } catch (Exception failure) {
            // Без записи в журнале сбой базы Hub выглядел бы как «неверный запрос» без причины.
            System.getLogger("pnAuthHub").log(System.Logger.Level.WARNING,
                    "Запрос " + exchange.getRequestURI().getPath() + " не выполнен", failure);
            respondQuietly(exchange, 400, Map.of("error", "invalid_request"));
        } finally {
            exchange.close();
        }
    }

    private byte[] readBounded(HttpExchange exchange) throws IOException {
        String contentLength = exchange.getRequestHeaders().getFirst("Content-Length");
        if (contentLength != null) {
            try {
                if (Long.parseLong(contentLength) > config.maxRequestBytes()) {
                    throw new RequestTooLargeException();
                }
            } catch (NumberFormatException ignored) {
            }
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        try (InputStream input = exchange.getRequestBody()) {
            while (true) {
                int count = input.read(buffer);
                if (count < 0) {
                    break;
                }
                if (output.size() + count > config.maxRequestBytes()) {
                    throw new RequestTooLargeException();
                }
                output.write(buffer, 0, count);
            }
        }
        return output.toByteArray();
    }

    /** Сначала лимит самого игрока: один подбирающий не должен закрыть вход остальным на этом прокси. */
    private boolean allow(String clientId, byte[] body) {
        String player = "";
        try {
            player = json.readTree(body).path("uniqueId").asText("");
        } catch (IOException ignored) {
            // Тело разберётся дальше и будет отклонено там.
        }
        if (!player.isEmpty() && !within(clientId + ":" + player, PER_PLAYER)) {
            return false;
        }
        return within(clientId, config.requestsPerMinute());
    }

    private boolean within(String key, int limit) {
        long minute = System.currentTimeMillis() / 60_000L;
        if (limits.size() > 10_000) {
            limits.values().removeIf(old -> old.minute() != minute);
        }
        Window window = limits.compute(key, (ignored, current) ->
                (current == null || current.minute() != minute) ? new Window(minute, new AtomicInteger()) : current
        );
        return window.count().incrementAndGet() <= limit;
    }

    private void respond(HttpExchange exchange, int status, Object value) throws IOException {
        byte[] bytes = json.writeValueAsBytes(value);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void respondQuietly(HttpExchange exchange, int status, Object value) {
        try {
            respond(exchange, status, value);
        } catch (IOException ignored) {
        }
    }

    private static long parseAfterQuery(String rawQuery) {
        String value = parseQueryParam(rawQuery, "after");
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static String parseQueryParam(String rawQuery, String name) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }
        for (String param : rawQuery.split("&")) {
            String[] pair = param.split("=", 2);
            if (pair.length == 2 && name.equals(pair[0])) {
                return URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    @Override
    public void close() {
        events.close();
        server.stop(1);
        executor.shutdownNow();
        try {
            // Начатый запрос не должен писать в базу, которую уже закрывают.
            executor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private record Window(long minute, AtomicInteger count) {
    }

    private static class RequestTooLargeException extends RuntimeException {
    }
}
