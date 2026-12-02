package ru.privatenull.pnauth.verification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.config.settings.ExternalVerificationSettings;
import ru.privatenull.pnauth.extension.AuthChallenge;
import ru.privatenull.pnauth.extension.AuthExtensionRegistration;
import ru.privatenull.pnauth.extension.AuthExtensionRegistry;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Встроенный транспорт внешнего подтверждения без платформенной auth-логики. */
public class ExternalVerificationService implements AutoCloseable {
    private static final String CALLBACK_PREFIX = "/pnauth/verification/";

    private final ExternalVerificationSettings settings;
    private final AuthExtensionRegistry registry;
    private final PnLogger logger;
    private final ObjectMapper json = new ObjectMapper();
    private final ExecutorService executor;
    private final byte[] secret = new byte[32];
    private final List<AuthExtensionRegistration> registrations = new ArrayList<>();
    private final ConcurrentHashMap<String, AuthChallenge> pendingChallenges = new ConcurrentHashMap<>();
    private volatile HttpClient client;
    private HttpServer server;

    public ExternalVerificationService(
        ExternalVerificationSettings settings,
        AuthExtensionRegistry registry,
        PnLogger logger
    ) {
        this(settings, registry, logger, null);
    }

    public ExternalVerificationService(
        ExternalVerificationSettings settings,
        AuthExtensionRegistry registry,
        PnLogger logger,
        ExecutorService providedExecutor
    ) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.executor = providedExecutor != null ? providedExecutor : Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "pnauth-verification");
            thread.setDaemon(true);
            return thread;
        });
        new SecureRandom().nextBytes(this.secret);
    }

    private HttpClient client() {
        HttpClient current = client;
        if (current == null) {
            synchronized (this) {
                current = client;
                if (current == null) {
                    current = HttpClient.newBuilder()
                        .executor(executor)
                        .connectTimeout(Duration.ofSeconds(5))
                        .build();
                    client = current;
                }
            }
        }
        return current;
    }

    public void start() {
        if (!settings.enabled()) {
            return;
        }
        ExternalVerificationSettings.Callback callback = settings.callback();
        try {
            HttpServer created = HttpServer.create(new InetSocketAddress(callback.host(), callback.port()), 0);
            created.createContext("/pnauth/verification", this::handleCallback);
            created.setExecutor(this.executor);
            created.start();
            this.server = created;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        registrations.add(registry.register("pnauth:external-verification", 10_000, context -> {
            if (!settings.operations().contains(context.operation())) {
                return CompletableFuture.completedFuture(AuthPolicyDecision.allow());
            }
            return CompletableFuture.completedFuture(
                AuthPolicyDecision.challenge(
                    "Подтвердите действие во внешнем мессенджере",
                    settings.lifetime(),
                    challenge -> {
                        pendingChallenges.entrySet().removeIf(entry -> !entry.getValue().isPending());
                        String id = UUID.randomUUID().toString();
                        pendingChallenges.put(id, challenge);
                        executor.execute(() -> send(id, challenge));
                    }
                )
            );
        }));
        logger.info("Внешнее подтверждение включено; callback слушает " + callback.host() + ":" + callback.port() + ".");
    }

    private void send(String challengeId, AuthChallenge challenge) {
        String approve = link(challengeId, "approve");
        String deny = link(challengeId, "deny");
        String text = new StringBuilder()
            .append("pnAuth: запрос подтверждения\n")
            .append("Игрок: ").append(challenge.username() != null ? challenge.username() : "неизвестен").append('\n')
            .append("Действие: ").append(challenge.operation().name()).append('\n')
            .append("Разрешить: ").append(approve).append('\n')
            .append("Отклонить: ").append(deny)
            .toString();
        int splitIndex = text.indexOf("Разрешить:");
        String summary = splitIndex >= 0 ? text.substring(0, splitIndex) : text;
        if (settings.discord().enabled()) {
            postJson(
                "Discord",
                settings.discord().webhookUrl(),
                Map.of(
                    "content", summary,
                    "components", List.of(
                        Map.of(
                            "type", 1,
                            "components", List.of(
                                Map.of("type", 2, "style", 5, "label", "Разрешить", "url", approve),
                                Map.of("type", 2, "style", 5, "label", "Отклонить", "url", deny)
                            )
                        )
                    )
                )
            );
        }
        if (settings.telegram().enabled()) {
            Map<String, String> form = new LinkedHashMap<>();
            form.put("chat_id", settings.telegram().chatId());
            form.put("text", summary);
            form.put("disable_web_page_preview", "true");
            form.put(
                "reply_markup",
                toJson(
                    Map.of(
                        "inline_keyboard", List.of(
                            List.of(
                                Map.of("text", "✅ Разрешить", "url", approve),
                                Map.of("text", "⛔ Отклонить", "url", deny)
                            )
                        )
                    )
                )
            );
            postForm(
                "Telegram",
                "https://api.telegram.org/bot" + settings.telegram().botToken() + "/sendMessage",
                form
            );
        }
        if (settings.vk().enabled()) {
            Map<String, String> form = new LinkedHashMap<>();
            form.put("access_token", settings.vk().accessToken());
            form.put("v", settings.vk().apiVersion());
            form.put("peer_id", settings.vk().peerId());
            form.put("random_id", Integer.toString(new SecureRandom().nextInt()));
            form.put("message", summary);
            form.put(
                "keyboard",
                toJson(
                    Map.of(
                        "inline", true,
                        "buttons", List.of(
                            List.of(
                                Map.of(
                                    "action", Map.of("type", "open_link", "link", approve, "label", "Разрешить"),
                                    "color", "positive"
                                ),
                                Map.of(
                                    "action", Map.of("type", "open_link", "link", deny, "label", "Отклонить"),
                                    "color", "negative"
                                )
                            )
                        )
                    )
                )
            );
            postForm("VK", "https://api.vk.com/method/messages.send", form);
        }
        if (settings.custom().enabled()) {
            sendCustom(challengeId, challenge, approve, deny);
        }
    }

    private void sendCustom(String challengeId, AuthChallenge challenge, String approve, String deny) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", "pnauth.verification.v1");
        payload.put("event", "verification.requested");
        payload.put("challengeId", challengeId);
        payload.put("playerId", challenge.uniqueId() != null ? challenge.uniqueId().toString() : null);
        payload.put("username", challenge.username());
        payload.put("operation", challenge.operation().name());
        payload.put("message", challenge.prompt());
        payload.put("expiresAt", challenge.expiresAt().toString());
        payload.put("approveUrl", approve);
        payload.put("denyUrl", deny);
        String body = toJson(payload);
        String timestamp = Long.toString(Instant.now().getEpochSecond());
        byte[] nonceBytes = new byte[24];
        new SecureRandom().nextBytes(nonceBytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes);
        String digest;
        String signature;
        try {
            digest = hex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
            String canonical = "POST\n" + URI.create(settings.custom().url()).getPath() + "\n" + timestamp + "\n" + nonce + "\n" + digest;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(settings.custom().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            signature = hex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Failed to sign custom verification request", error);
        }
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-PnAuth-Schema", "pnauth.verification.v1");
        headers.put("X-PnAuth-Timestamp", timestamp);
        headers.put("X-PnAuth-Nonce", nonce);
        headers.put("X-PnAuth-Signature", signature);
        post("Custom HTTP", settings.custom().url(), "application/json", body, headers);
    }

    private void postJson(String provider, String url, Object body) {
        post(provider, url, "application/json", toJson(body), Map.of());
    }

    private void postForm(String provider, String url, Map<String, String> values) {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));
        }
        post(provider, url, "application/x-www-form-urlencoded", body.toString(), Map.of());
    }

    private void post(String provider, String url, String contentType, String body, Map<String, String> headers) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", contentType);
            headers.forEach(builder::header);
            HttpRequest request = builder.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            client().sendAsync(request, HttpResponse.BodyHandlers.discarding()).whenComplete((response, error) -> {
                if (error != null) {
                    logger.warning("Не удалось отправить запрос подтверждения через " + provider + ".", error);
                } else if (response.statusCode() < 200 || response.statusCode() > 299) {
                    logger.warning(provider + " вернул HTTP " + response.statusCode() + " при отправке подтверждения.");
                }
            });
        } catch (RuntimeException error) {
            logger.warning("Некорректная конфигурация транспорта " + provider + ".", error);
        }
    }

    private void handleCallback(HttpExchange exchange) throws IOException {
        try {
            String rawPath = exchange.getRequestURI().getPath();
            String path = rawPath != null && rawPath.startsWith(CALLBACK_PREFIX)
                ? rawPath.substring(CALLBACK_PREFIX.length())
                : (rawPath != null ? rawPath : "");
            if (path.isBlank() || path.indexOf('/') >= 0) {
                respond(exchange, 404, "Запрос не найден.");
                return;
            }
            Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
            String decision = query.get("decision");
            if (decision == null) {
                respond(exchange, 400, "Не указано решение.");
                return;
            }
            String token = query.get("token");
            if (token == null) {
                respond(exchange, 400, "Не указан защитный токен.");
                return;
            }
            if (!"approve".equals(decision) && !"deny".equals(decision)) {
                respond(exchange, 400, "Неизвестное решение.");
                return;
            }
            if (!MessageDigest.isEqual(
                sign(path, decision).getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8)
            )) {
                respond(exchange, 403, "Ссылка недействительна.");
                return;
            }
            if ("GET".equals(exchange.getRequestMethod())) {
                String action = exchange.getRequestURI().getRawPath()
                    + "?decision=" + encode(decision) + "&token=" + encode(token);
                String label = "approve".equals(decision) ? "Подтвердить действие" : "Отклонить действие";
                respondHtml(exchange, 200, confirmationPage(action, label));
                return;
            }
            if (!"POST".equals(exchange.getRequestMethod())) {
                respond(exchange, 405, "Разрешены только GET и POST.");
                return;
            }
            AuthChallenge challenge = pendingChallenges.remove(path);
            boolean updated = challenge != null && ("approve".equals(decision)
                ? challenge.approve()
                : challenge.deny("Отклонено во внешнем мессенджере"));
            if (!updated) {
                respond(exchange, 410, "Запрос уже обработан или срок ссылки истёк.");
                return;
            }
            String result = "approve".equals(decision)
                ? "Действие подтверждено. Можно закрыть эту страницу."
                : "Действие отклонено. Можно закрыть эту страницу.";
            respond(exchange, 200, result);
        } catch (RuntimeException error) {
            logger.warning("Ошибка обработки внешнего подтверждения.", error);
            respond(exchange, 500, "Внутренняя ошибка pnAuth.");
        } finally {
            exchange.close();
        }
    }

    private String link(String ticketId, String decision) {
        return settings.callback().publicUrl()
            + "/pnauth/verification/" + ticketId
            + "?decision=" + decision
            + "&token=" + encode(sign(ticketId, decision));
    }

    private String sign(String ticketId, String decision) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal((ticketId + ":" + decision).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Failed to sign verification callback token", error);
        }
    }

    private static Map<String, String> query(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (String entry : raw.split("&")) {
            String[] parts = entry.split("=", 2);
            if (parts.length == 2) {
                result.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        return result;
    }

    private void respond(HttpExchange exchange, int status, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        writeResponse(exchange, status, bytes);
    }

    private void respondHtml(HttpExchange exchange, int status, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        writeResponse(exchange, status, bytes);
    }

    private void writeResponse(HttpExchange exchange, int status, byte[] bytes) throws IOException {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static String confirmationPage(String action, String label) {
        return """
            <!doctype html><html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
            <title>pnAuth — подтверждение</title><style>
            body{font:16px system-ui;background:#111827;color:#f9fafb;display:grid;place-items:center;min-height:100vh;margin:0}
            main{max-width:34rem;padding:2rem;border:1px solid #374151;border-radius:1rem;background:#1f2937;text-align:center}
            button{font:inherit;font-weight:700;padding:.8rem 1.2rem;border:0;border-radius:.6rem;cursor:pointer}
            </style></head><body><main><h1>pnAuth</h1><p>Проверьте данные запроса в мессенджере.</p>
            <form method="post" action="%s"><button type="submit">%s</button></form></main></body></html>
            """.formatted(action, label);
    }

    @Override
    public void close() {
        for (int index = registrations.size() - 1; index >= 0; index--) {
            registrations.get(index).close();
        }
        registrations.clear();
        pendingChallenges.clear();
        if (server != null) {
            server.stop(0);
            server = null;
        }
        executor.shutdownNow();
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize JSON payload", error);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(String.format("%02x", value));
        }
        return result.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
