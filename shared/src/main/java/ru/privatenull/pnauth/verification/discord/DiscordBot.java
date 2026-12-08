package ru.privatenull.pnauth.verification.discord;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;
import ru.privatenull.pnauth.verification.bot.Markup;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.io.IOException;
import ru.privatenull.pnauth.config.settings.HttpSettings;

/**
 * Discord-бот pnAuth: свой лёгкий клиент gateway (WebSocket из JDK) и REST API, без сторонних библиотек.
 * Бот читает только личные сообщения и нажатия кнопок. Логика привязки и меню — в {@link ChatBot}.
 */
public final class DiscordBot extends ChatBot {
    public static final String ID = "discord";
    /** Обратный индекс: владелец — личный канал с игроком, ключ — UUID игрока, значение — ник. */
    public static final String CHATS_NAMESPACE = "pnauth-ds-chat";
    /** Намерение DIRECT_MESSAGES: личные сообщения боту. */
    private static final int INTENTS = 1 << 12;
    /** Сообщения на сервере и их текст: нужны только для привязки через канал (MESSAGE_CONTENT включается в панели разработчика). */
    private static final int CHANNEL_INTENTS = (1 << 9) | (1 << 15);

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client;
    private final String api;
    private final String token;
    private final String linkChannel;
    private final List<String> linkRoles;
    private final boolean deleteCode;
    private final String helpUrl;
    private final String noRoleText;
    /** Номер подключения: таймеры и слушатели старого подключения по нему понимают, что пора остановиться. */
    private final AtomicInteger generation = new AtomicInteger();
    private volatile String botId = "";
    private volatile String gatewayUrl;
    private volatile WebSocket socket;
    private volatile CompletableFuture<WebSocket> sending = CompletableFuture.completedFuture(null);
    private volatile Long sequence;
    private volatile boolean acknowledged = true;
    private volatile boolean connected;
    private volatile boolean warned;

    public DiscordBot(
        DiscordConfig config,
        AuthApi api,
        AddonStorage chats,
        GamePlayers players,
        AuthMessages messages,
        PnLogger logger,
        Executor executor
    ) {
        super(ID, "Discord", config.limits(), config.texts, config.buttons, Markup.MARKDOWN,
            api, chats, players, messages, logger, executor);
        this.api = config.apiUrl.replaceAll("/+$", "");
        this.token = config.token;
        this.linkChannel = config.linkChannel == null ? "" : config.linkChannel.trim();
        this.linkRoles = config.linkRoles == null ? List.of() : List.copyOf(config.linkRoles);
        this.deleteCode = config.deleteCodeMessage;
        this.helpUrl = config.helpUrl == null ? "" : config.helpUrl.trim();
        this.noRoleText = config.texts.linkNoRole.joined();
        this.client =HttpSettings.active().client(HttpSettings.DISCORD, executor).build();
    }

    public static boolean usable(DiscordConfig config) {
        return config != null && config.enabled && config.token != null && !config.token.isBlank();
    }

    // ---------------------------------------------------------------- REST

    private CompletableFuture<JsonNode> rest(String method, String path, ObjectNode body) {
        Duration connect = client.connectTimeout().orElse(Duration.ofSeconds(10));
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(api + path))
            .timeout(Duration.ofSeconds(Math.max(15L, connect.toSeconds() + 5L)))
            .header("Authorization", "Bot " + token)
            .header("User-Agent", "DiscordBot (https://github.com/pnFolder/pnAuth, 1.0)");
        if (body != null) {
            request.header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body.toString()));
        } else {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return client.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            String text = response.body();
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Discord " + method + " " + path.replaceAll("/[^/]{20,}", "/…")
                    + ": " + response.statusCode() + " " + text);
            }
            try {
                return text == null || text.isBlank() ? json.createObjectNode() : json.readTree(text);
            } catch (IOException error) {
                throw new IllegalStateException("Discord: bad response", error);
            }
        });
    }

    @Override
    protected CompletableFuture<String> send(String chat, String text, List<List<Button>> rows) {
        return rest("POST", "/channels/" + chat + "/messages", message(text, rows)).thenApply(node -> node.path("id").asText());
    }

    @Override
    protected CompletableFuture<?> edit(String chat, String messageId, String text, List<List<Button>> rows) {
        return rest("PATCH", "/channels/" + chat + "/messages/" + messageId, message(text, rows));
    }

    private ObjectNode message(String text, List<List<Button>> rows) {
        ObjectNode body = json.createObjectNode().put("content", text);
        body.putObject("allowed_mentions").putArray("parse");
        ArrayNode components = body.putArray("components");
        if (rows != null) {
            for (List<Button> row : rows.subList(0, Math.min(5, rows.size()))) {
                ArrayNode line = components.addObject().put("type", 1).putArray("components");
                for (Button button : row.subList(0, Math.min(5, row.size()))) {
                    String label = button.text().length() > 80 ? button.text().substring(0, 80) : button.text();
                    // Кнопка помощи ведёт по ссылке из настроек (стиль 5), если она задана.
                    if ("h".equals(button.data()) && !helpUrl.isEmpty()) {
                        line.addObject().put("type", 2).put("style", 5).put("label", label).put("url", helpUrl);
                        continue;
                    }
                    line.addObject()
                        .put("type", 2)
                        .put("style", style(button.data()))
                        .put("label", label)
                        .put("custom_id", button.data());
                }
            }
        }
        return body;
    }

    /** Зелёная «Это я», красные «Не я» и «Да, отвязать», остальные серые. */
    private static int style(String data) {
        if (data.startsWith("ok:")) {
            return 3;
        }
        if (data.startsWith("no:") || data.startsWith("U:")) {
            return 4;
        }
        return 2;
    }

    @Override
    public String openUrl(String code) {
        return "https://discord.com/users/" + botId;
    }

    // ---------------------------------------------------------------- gateway

    @Override
    protected CompletableFuture<String> connect() {
        return rest("GET", "/users/@me", null).thenCompose(me -> {
            botId = me.path("id").asText();
            String name = me.path("username").asText("");
            return rest("GET", "/gateway/bot", null).thenApply(gateway -> {
                gatewayUrl = gateway.path("url").asText("wss://gateway.discord.gg");
                connected = true;
                open();
                return name;
            });
        });
    }

    @Override
    protected void disconnect() {
        connected = false;
        generation.incrementAndGet();
        WebSocket current = socket;
        socket = null;
        if (current != null) {
            current.sendClose(WebSocket.NORMAL_CLOSURE, "bye").exceptionally(error -> null);
        }
    }

    private void open() {
        if (!connected) {
            return;
        }
        int current = generation.incrementAndGet();
        sequence = null;
        acknowledged = true;
        client.newWebSocketBuilder()
            .connectTimeout(client.connectTimeout().orElse(Duration.ofSeconds(10)))
            .buildAsync(URI.create(gatewayUrl + "/?v=10&encoding=json"), new Listener(current))
            .whenComplete((webSocket, error) -> {
                if (error != null) {
                    reconnect(current, cause(error));
                } else if (generation.get() == current) {
                    socket = webSocket;
                    sending = CompletableFuture.completedFuture(webSocket);
                } else {
                    webSocket.abort();
                }
            });
    }

    private void reconnect(int from, String reason) {
        if (!connected || generation.get() != from) {
            return;
        }
        generation.incrementAndGet();
        WebSocket old = socket;
        socket = null;
        if (old != null) {
            old.abort();
        }
        if (!warned) {
            warned = true;
            logger.warning("Discord: соединение потеряно (" + reason + "), переподключаюсь.");
        }
        CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS, executor).execute(this::open);
    }

    /** Отправки в WebSocket идут строго по очереди, иначе JDK бросает исключение. */
    private synchronized void push(WebSocket webSocket, ObjectNode payload) {
        String text = payload.toString();
        sending = sending
            .handle((ignored, error) -> webSocket)
            .thenCompose(target -> target.sendText(text, true));
    }

    private void heartbeat(int current, long interval) {
        CompletableFuture.delayedExecutor(interval, TimeUnit.MILLISECONDS, executor).execute(() -> {
            WebSocket webSocket = socket;
            if (generation.get() != current || webSocket == null) {
                return;
            }
            if (!acknowledged) {
                reconnect(current, "нет ответа на heartbeat");
                return;
            }
            acknowledged = false;
            ObjectNode beat = json.createObjectNode().put("op", 1);
            if (sequence != null) {
                beat.put("d", sequence);
            } else {
                beat.putNull("d");
            }
            push(webSocket, beat);
            heartbeat(current, interval);
        });
    }

    private void frame(int current, WebSocket webSocket, JsonNode frame) {
        if (frame.hasNonNull("s")) {
            sequence = frame.path("s").asLong();
        }
        switch (frame.path("op").asInt(-1)) {
            case 10 -> {
                long interval = frame.path("d").path("heartbeat_interval").asLong(41_250);
                ObjectNode identify = json.createObjectNode().put("op", 2);
                ObjectNode data = identify.putObject("d").put("token", token).put("intents", linkChannel.isBlank() ? INTENTS : INTENTS | CHANNEL_INTENTS);
                data.putObject("properties").put("os", "java").put("browser", "pnAuth").put("device", "pnAuth");
                push(webSocket, identify);
                heartbeat(current, interval);
            }
            case 11 -> acknowledged = true;
            case 1 -> push(webSocket, json.createObjectNode().put("op", 1).put("d", sequence == null ? 0 : sequence));
            case 7, 9 -> reconnect(current, "сервер попросил переподключиться");
            case 0 -> {
                warned = false;
                dispatch(frame.path("t").asText(), frame.path("d"));
            }
            default -> {
            }
        }
    }

    /** Событие gateway. Открыто для тестов. */
    void dispatch(String type, JsonNode data) {
        switch (type) {
            case "MESSAGE_CREATE" -> {
                if (!leads()) {
                    return;
                }
                JsonNode author = data.path("author");
                if (data.hasNonNull("guild_id")) {
                    linkFromChannel(data);
                    return;
                }
                if (author.path("bot").asBoolean(false) || author.path("id").asText().equals(botId)) {
                    return;
                }
                onText(data.path("channel_id").asText(), "@" + author.path("username").asText("discord"),
                    data.path("content").asText(""));
            }
            case "INTERACTION_CREATE" -> {
                if (!leads()) {
                    return;
                }
                if (data.path("type").asInt() != 3) {
                    return;
                }
                ObjectNode deferred = json.createObjectNode().put("type", 6);
                rest("POST", "/interactions/" + data.path("id").asText() + "/" + data.path("token").asText() + "/callback", deferred)
                    .exceptionally(error -> null);
                onButton(data.path("channel_id").asText(), data.path("message").path("id").asText(),
                    data.path("data").path("custom_id").asText(""));
            }
            default -> {
            }
        }
    }

    /**
     * Код привязки, присланный в канал привязки на сервере: личные сообщения боту для этого не нужны.
     * Сообщение с кодом удаляется (если разрешено), дальше всё идёт как с личным сообщением: бот открывает личный
     * канал с игроком и отвечает там.
     */
    private void linkFromChannel(JsonNode message) {
        DiscordChannelLink.Result result = DiscordChannelLink.read(message, linkChannel, linkRoles, botId);
        if (result.verdict() == DiscordChannelLink.Verdict.IGNORE) {
            return;
        }
        String channel = message.path("channel_id").asText();
        if (deleteCode) {
            rest("DELETE", "/channels/" + channel + "/messages/" + message.path("id").asText(), null)
                .exceptionally(error -> null);
        }
        if (result.verdict() == DiscordChannelLink.Verdict.NO_ROLE) {
            send(channel, "<@" + result.userId() + "> " + noRoleText, List.of()).exceptionally(this::failed);
            return;
        }
        rest("POST", "/users/@me/channels", json.createObjectNode().put("recipient_id", result.userId()))
            .thenAccept(dm -> onText(dm.path("id").asText(), "@" + result.username(), result.code()))
            .exceptionally(this::failed);
    }

    private final class Listener implements WebSocket.Listener {
        private final int current;
        private final StringBuilder buffer = new StringBuilder();

        private Listener(int current) {
            this.current = current;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String text = buffer.toString();
                buffer.setLength(0);
                if (generation.get() == current) {
                    try {
                        frame(current, webSocket, json.readTree(text));
                    } catch (Exception failure) {
                        logger.warning("Discord: не удалось обработать событие: " + cause(failure));
                    }
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            if (statusCode == 4004 || statusCode == 4013 || statusCode == 4014) {
                connected = false;
                logger.error("Discord отклонил бота (" + statusCode + " " + reason + "). "
                    + (statusCode == 4004 ? "Проверьте token в messengers/common.yml → discord." : "Проверьте права бота."));
                return null;
            }
            reconnect(current, statusCode + " " + reason);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            reconnect(current, cause(error));
        }
    }
}
