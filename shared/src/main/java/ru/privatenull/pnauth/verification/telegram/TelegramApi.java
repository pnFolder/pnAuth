package ru.privatenull.pnauth.verification.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import ru.privatenull.pnauth.verification.bot.Banners;
import ru.privatenull.pnauth.verification.bot.ChatBot.Button;
import java.io.IOException;
import ru.privatenull.pnauth.config.settings.HttpSettings;

/** Несколько методов Telegram Bot API поверх HttpClient, без сторонних библиотек. */
final class TelegramApi {
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client;
    private final String base;
    private volatile String appUrl = "";
    /** file_id уже загруженных картинок. */
    private final Map<String, String> uploaded = new ConcurrentHashMap<>();

    void appUrl(String url) {
        this.appUrl = url;
    }

    TelegramApi(String apiUrl, String token, Executor executor) {
        this.base = apiUrl.replaceAll("/+$", "") + "/bot" + token + "/";
        this.client = HttpSettings.active().client(HttpSettings.TELEGRAM, executor).build();
    }

    ObjectNode body() {
        return json.createObjectNode();
    }

    CompletableFuture<JsonNode> call(String method, ObjectNode body, Duration timeout) {
        return exchange(method, HttpRequest.newBuilder(URI.create(base + method))
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build());
    }

    private CompletableFuture<JsonNode> exchange(String method, HttpRequest request) {
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            try {
                JsonNode node = json.readTree(response.body());
                if (!node.path("ok").asBoolean()) {
                    throw new IllegalStateException("Telegram " + method + ": " + node.path("description").asText(response.body()));
                }
                return node.path("result");
            } catch (IOException error) {
                throw new IllegalStateException("Telegram " + method + ": bad response", error);
            }
        });
    }

    CompletableFuture<JsonNode> call(String method, ObjectNode body) {
        Duration connect = client.connectTimeout().orElse(Duration.ofSeconds(10));
        return call(method, body, Duration.ofSeconds(Math.max(15L, connect.toSeconds() + 5L)));
    }

    CompletableFuture<JsonNode> send(String chat, String text, List<List<Button>> keyboard) {
        return send(chat, text, keyboard, List.of());
    }

    /** Без кнопок под сообщением заодно ставит постоянные кнопки под полем ввода. */
    CompletableFuture<JsonNode> send(String chat, String text, List<List<Button>> keyboard, List<List<String>> below) {
        ObjectNode body = message(text, keyboard);
        if ((keyboard == null || keyboard.isEmpty()) && !below.isEmpty()) {
            body.set("reply_markup", persistent(below));
        }
        putChat(body, chat);
        return call("sendMessage", body);
    }

    /** Сообщение с HTML-виджетом (Bot API 10.4): только в личном чате. */
    CompletableFuture<JsonNode> widget(String chat, String html, String data, String caption, List<List<Button>> keyboard) {
        ObjectNode body = body().put("html", html).put("chat_data", data).put("caption", caption)
            .put("allow_queries", true);
        body.set("reply_markup", message("", keyboard).get("reply_markup"));
        putChat(body, chat);
        return call("sendWidget", body);
    }

    CompletableFuture<JsonNode> widgetData(String chat, long messageId, String data) {
        ObjectNode body = body().put("message_id", messageId).put("chat_data", data);
        putChat(body, chat);
        return call("editMessageWidgetData", body);
    }

    CompletableFuture<JsonNode> answerWidget(String queryId, String data) {
        ObjectNode body = body().put("widget_query_id", queryId);
        if (data != null && !data.isEmpty()) {
            body.put("data", data);
        }
        return call("answerWidgetQuery", body);
    }

    /** Rich Message (Bot API 10.1+): заголовки и таблицы. С {@code messageId} меняет старое сообщение. */
    CompletableFuture<JsonNode> rich(String chat, Long messageId, String html, List<List<Button>> keyboard) {
        ObjectNode body = body();
        body.putObject("rich_message").put("html", html);
        body.set("reply_markup", message("", keyboard).get("reply_markup"));
        putChat(body, chat);
        if (messageId == null) {
            return call("sendRichMessage", body);
        }
        return call("editMessageText", body.put("message_id", messageId.longValue()));
    }

    CompletableFuture<JsonNode> delete(String chat, long messageId) {
        ObjectNode body = body().put("message_id", messageId);
        putChat(body, chat);
        return call("deleteMessage", body);
    }

    CompletableFuture<JsonNode> edit(String chat, long messageId, String text, List<List<Button>> keyboard) {
        ObjectNode body = message(text, keyboard);
        putChat(body, chat);
        body.put("message_id", messageId);
        return call("editMessageText", body);
    }

    /** Картинка с подписью. Загружается один раз, дальше Telegram получает её file_id. */
    CompletableFuture<JsonNode> photo(String chat, Banners.Image image, String caption, List<List<Button>> keyboard,
                                      List<List<String>> below) {
        ObjectNode body = captioned(caption, keyboard);
        if ((keyboard == null || keyboard.isEmpty()) && !below.isEmpty()) {
            body.set("reply_markup", persistent(below));
        }
        putChat(body, chat);
        String known = uploaded.get(image.stamp());
        return known != null ? call("sendPhoto", body.put("photo", known))
            : remember(image, upload("sendPhoto", body, "photo", image));
    }

    CompletableFuture<JsonNode> editPhoto(String chat, long messageId, Banners.Image image, String caption,
                                          List<List<Button>> keyboard) {
        ObjectNode body = body().put("message_id", messageId);
        body.set("reply_markup", message("", keyboard).get("reply_markup"));
        putChat(body, chat);
        String known = uploaded.get(image.stamp());
        body.putObject("media").put("type", "photo").put("parse_mode", "HTML").put("caption", caption)
            .put("media", known != null ? known : "attach://file");
        return known != null ? call("editMessageMedia", body)
            : remember(image, upload("editMessageMedia", body, "file", image));
    }

    CompletableFuture<JsonNode> editCaption(String chat, long messageId, String caption, List<List<Button>> keyboard) {
        ObjectNode body = captioned(caption, keyboard).put("message_id", messageId);
        putChat(body, chat);
        return call("editMessageCaption", body);
    }

    private ObjectNode captioned(String caption, List<List<Button>> keyboard) {
        ObjectNode body = body().put("caption", caption).put("parse_mode", "HTML");
        body.set("reply_markup", message("", keyboard).get("reply_markup"));
        return body;
    }

    private CompletableFuture<JsonNode> remember(Banners.Image image, CompletableFuture<JsonNode> sent) {
        return sent.thenApply(message -> {
            JsonNode sizes = message.path("photo");
            if (sizes.size() > 0) {
                uploaded.put(image.stamp(), sizes.get(sizes.size() - 1).path("file_id").asText());
            }
            return message;
        });
    }

    /** multipart/form-data: поля запроса и один файл. */
    private CompletableFuture<JsonNode> upload(String method, ObjectNode fields, String fileField, Banners.Image image) {
        String boundary = "pnauth" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream(image.bytes().length + 2048);
        fields.fields().forEachRemaining(field -> out.writeBytes(("--" + boundary
            + "\r\nContent-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
            + (field.getValue().isValueNode() ? field.getValue().asText() : field.getValue().toString()) + "\r\n")
            .getBytes(StandardCharsets.UTF_8)));
        out.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + fileField + "\"; filename=\""
            + image.fileName() + "\"\r\nContent-Type: " + (image.fileName().endsWith(".png") ? "image/png" : "image/jpeg")
            + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.writeBytes(image.bytes());
        out.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return exchange(method, HttpRequest.newBuilder(URI.create(base + method))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
            .build());
    }

    private ObjectNode persistent(List<List<String>> below) {
        ObjectNode markup = body().put("resize_keyboard", true).put("is_persistent", true);
        ArrayNode rows = markup.putArray("keyboard");
        for (List<String> row : below) {
            ArrayNode line = rows.addArray();
            for (String label : row) {
                ObjectNode node = line.addObject().put("text", label);
                if (rows.size() == 1) {
                    node.put("style", "primary");
                }
            }
        }
        return markup;
    }

    CompletableFuture<JsonNode> answer(String callbackId, String text) {
        ObjectNode body = body().put("callback_query_id", callbackId);
        if (text != null && !text.isEmpty()) {
            body.put("text", text);
        }
        return call("answerCallbackQuery", body);
    }

    private ObjectNode message(String text, List<List<Button>> keyboard) {
        ObjectNode body = body().put("text", text).put("parse_mode", "HTML");
        body.put("disable_web_page_preview", true);
        ArrayNode rows = body.putObject("reply_markup").putArray("inline_keyboard");
        if (keyboard != null) {
            for (List<Button> row : keyboard) {
                ArrayNode line = rows.addArray();
                for (Button button : row) {
                    ObjectNode node = line.addObject().put("text", button.text());
                    if ("app:".equals(button.data())) {
                        node.putObject("web_app").put("url", appUrl);
                        node.put("style", "primary");
                        continue;
                    }
                    node.put("callback_data", button.data());
                    String style = style(button.data());
                    if (style != null) {
                        node.put("style", style);
                    }
                }
            }
        }
        return body;
    }

    /** Цвет кнопки по смыслу действия (Bot API 9.4): зелёный — да, красный — опасное, синий — главное. */
    private static String style(String data) {
        String action = data.substring(0, Math.max(0, data.indexOf(':')));
        if (action.equals("a")) {
            String admin = data.substring(2);
            return admin.startsWith("do") || admin.startsWith("set:NONE") ? "danger"
                : admin.startsWith("set:") || admin.equals("find") || admin.equals("add") ? "primary" : null;
        }
        return switch (action) {
            case "ok", "uf" -> "success";
            case "no", "xl", "u", "U", "K", "R", "fz", "FZ" -> "danger";
            case "w", "c", "rm" -> "primary";
            default -> null;
        };
    }

    private static void putChat(ObjectNode body, String chat) {
        try {
            body.put("chat_id", Long.parseLong(chat));
        } catch (NumberFormatException ignored) {
            body.put("chat_id", chat);
        }
    }
}
