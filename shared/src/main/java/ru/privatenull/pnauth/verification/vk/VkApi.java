package ru.privatenull.pnauth.verification.vk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import ru.privatenull.pnauth.verification.bot.ChatBot.Button;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.io.IOException;
import ru.privatenull.pnauth.config.settings.HttpSettings;

/** Несколько методов VK API и Bots Long Poll поверх HttpClient, без сторонних библиотек. */
final class VkApi {
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client;
    private final String base;
    private final String token;
    private final String version;

    VkApi(String apiUrl, String token, String version, Executor executor) {
        this.base = apiUrl.replaceAll("/+$", "") + "/";
        this.token = token;
        this.version = version;
        this.client = HttpSettings.active().client(HttpSettings.VK, executor).build();
    }

    ObjectMapper json() {
        return json;
    }

    CompletableFuture<JsonNode> call(String method, Map<String, String> params) {
        Map<String, String> all = new LinkedHashMap<>(params);
        all.put("access_token", token);
        all.put("v", version);
        Duration connect = client.connectTimeout().orElse(Duration.ofSeconds(10));
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + method))
            .timeout(Duration.ofSeconds(Math.max(15L, connect.toSeconds() + 5L)))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form(all)))
            .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            JsonNode node = read(response.body(), method);
            if (node.has("error")) {
                JsonNode error = node.path("error");
                throw new IllegalStateException("VK " + method + ": " + error.path("error_code").asInt() + " "
                    + error.path("error_msg").asText());
            }
            return node.path("response");
        });
    }

    /** Один запрос к серверу Long Poll: ждёт событий до {@code wait} секунд. */
    CompletableFuture<JsonNode> check(String server, String key, String ts, int wait) {
        String url = server + (server.contains("?") ? "&" : "?") + form(Map.of(
            "act", "a_check", "key", key, "ts", ts, "wait", String.valueOf(wait)));
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(wait + 15L)).GET().build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> read(response.body(), "a_check"));
    }

    /** Отправляет сообщение и возвращает его conversation_message_id. */
    CompletableFuture<String> send(String peer, String text, List<List<Button>> rows, long randomId) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("peer_ids", peer);
        params.put("random_id", String.valueOf(randomId));
        params.put("message", text);
        params.put("dont_parse_links", "1");
        params.put("keyboard", keyboard(rows));
        return call("messages.send", params).thenApply(result -> {
            JsonNode first = result.isArray() ? result.path(0) : result;
            return first.path("conversation_message_id").asText();
        });
    }

    CompletableFuture<JsonNode> edit(String peer, String conversationMessageId, String text, List<List<Button>> rows) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("peer_id", peer);
        params.put("conversation_message_id", conversationMessageId);
        params.put("message", text);
        params.put("dont_parse_links", "1");
        params.put("keyboard", keyboard(rows));
        return call("messages.edit", params);
    }

    /** Убирает «часики» на нажатой callback-кнопке. */
    CompletableFuture<JsonNode> answer(String eventId, String userId, String peerId) {
        return call("messages.sendMessageEventAnswer", Map.of("event_id", eventId, "user_id", userId, "peer_id", peerId));
    }

    private String keyboard(List<List<Button>> rows) {
        ObjectNode keyboard = json.createObjectNode().put("inline", true);
        ArrayNode lines = keyboard.putArray("buttons");
        if (rows != null) {
            for (List<Button> row : rows) {
                ArrayNode line = lines.addArray();
                for (Button button : row) {
                    ObjectNode action = line.addObject().putObject("action").put("type", "callback");
                    action.put("label", button.text().length() > 40 ? button.text().substring(0, 40) : button.text());
                    action.put("payload", json.createObjectNode().put("d", button.data()).toString());
                }
            }
        }
        return keyboard.toString();
    }

    private JsonNode read(String body, String method) {
        try {
            return json.readTree(body);
        } catch (IOException error) {
            throw new IllegalStateException("VK " + method + ": bad response", error);
        }
    }

    private static String form(Map<String, String> params) {
        StringJoiner joiner = new StringJoiner("&");
        params.forEach((key, value) -> joiner.add(URLEncoder.encode(key, StandardCharsets.UTF_8) + "="
            + URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8)));
        return joiner.toString();
    }
}
