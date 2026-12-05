package ru.privatenull.pnauth.verification.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.pnfolder.pnlibrary.api.logging.PnLogger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.concurrent.CompletableFuture;

/**
 * Мини-приложение Telegram: одна страница и один адрес {@code /api}. Само HTTPS не делает: перед ним ставят
 * обратный прокси или туннель, а адрес пишут в {@code messengers/common.yml → telegram-mini-app.public-url}.
 *
 * <p>Кто открыл страницу, берётся только из {@code initData}, подписанной Telegram ключом бота; всё, что игрок
 * может, проверяет сам бот.
 */
final class MiniApp implements AutoCloseable {
    /** Сколько живёт подпись Telegram: дольше — попросим открыть заново. */
    private static final long MAX_AGE_SECONDS = 3600;
    private static final int MAX_BODY = 8192;

    private final ObjectMapper json = new ObjectMapper();
    private final HttpServer server;
    private final ExecutorService workers = Executors.newFixedThreadPool(4, task -> {
        Thread thread = new Thread(task, "pnauth-miniapp");
        thread.setDaemon(true);
        return thread;
    });

    MiniApp(String host, int port, String token, PnLogger logger,
            BiFunction<String, Map<String, String>, CompletableFuture<Map<String, Object>>> api)
        throws IOException {
        byte[] page;
        try (InputStream stream = MiniApp.class.getResourceAsStream("/pnauth-miniapp.html")) {
            if (stream == null) {
                throw new IOException("pnauth-miniapp.html is missing");
            }
            page = stream.readAllBytes();
        }
        server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.setExecutor(workers);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            try {
                if (path.endsWith("/api") && "POST".equals(exchange.getRequestMethod())) {
                    String chat = user(exchange.getRequestHeaders().getFirst("X-Init-Data"), token, Instant.now());
                    if (chat == null) {
                        answer(exchange, 401, Map.of("error", "auth"));
                        return;
                    }
                    byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY + 1);
                    if (body.length > MAX_BODY) {
                        answer(exchange, 413, Map.of("error", "size"));
                        return;
                    }
                    Map<String, String> args = new LinkedHashMap<>();
                    json.readTree(body).fields().forEachRemaining(field -> args.put(field.getKey(), field.getValue().asText()));
                    answer(exchange, 200, api.apply(chat, args).get(20, TimeUnit.SECONDS));
                } else if ("GET".equals(exchange.getRequestMethod())) {
                    exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                    exchange.getResponseHeaders().set("Cache-Control", "no-store");
                    exchange.sendResponseHeaders(200, page.length);
                    try (OutputStream out = exchange.getResponseBody()) {
                        out.write(page);
                    }
                } else {
                    answer(exchange, 404, Map.of("error", "not found"));
                }
            } catch (Exception failure) {
                logger.warning("Telegram mini app: " + failure.getMessage());
                answer(exchange, 500, Map.of("error", "failed"));
            } finally {
                exchange.close();
            }
        });
        server.start();
    }

    int port() {
        return server.getAddress().getPort();
    }

    private void answer(HttpExchange exchange, int status, Map<String, ?> body) throws IOException {
        byte[] bytes = json.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    /**
     * ID пользователя из {@code initData}, если подпись верна и не устарела, иначе {@code null}.
     * Проверка — по описанию Telegram: ключ HMAC("WebAppData", token), подписаны остальные поля по алфавиту.
     */
    static String user(String initData, String token, Instant now) {
        if (initData == null || initData.isBlank() || initData.length() > 4096) {
            return null;
        }
        try {
            Map<String, String> fields = new TreeMap<>();
            for (String pair : initData.split("&")) {
                int split = pair.indexOf('=');
                if (split > 0) {
                    fields.put(pair.substring(0, split),
                        URLDecoder.decode(pair.substring(split + 1), StandardCharsets.UTF_8));
                }
            }
            String hash = fields.remove("hash");
            if (hash == null) {
                return null;
            }
            StringBuilder check = new StringBuilder();
            fields.forEach((key, value) -> check.append(check.length() == 0 ? "" : "\n").append(key).append('=').append(value));
            byte[] secret = hmac("WebAppData".getBytes(StandardCharsets.UTF_8), token);
            byte[] expected = hmac(secret, check.toString());
            if (!MessageDigest.isEqual(expected, hex(hash))) {
                return null;
            }
            long signed = Long.parseLong(fields.getOrDefault("auth_date", "0"));
            if (Math.abs(now.getEpochSecond() - signed) > MAX_AGE_SECONDS) {
                return null;
            }
            JsonNode user = new ObjectMapper().readTree(fields.getOrDefault("user", "{}"));
            return user.hasNonNull("id") ? user.get("id").asText() : null;
        } catch (RuntimeException | IOException | GeneralSecurityException invalid) {
            return null;
        }
    }

    static byte[] hmac(byte[] key, String value) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] hex(String value) {
        byte[] result = new byte[value.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) Integer.parseInt(value.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }

    @Override
    public void close() {
        server.stop(0);
        workers.shutdownNow();
    }
}
