package ru.privatenull.pnauth.verification.vk;

import com.fasterxml.jackson.databind.JsonNode;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;
import ru.privatenull.pnauth.verification.bot.Markup;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * VK-бот pnAuth: Bots Long Poll API сообщества и callback-кнопки. Логика привязки и меню — в {@link ChatBot}.
 */
public final class VkBot extends ChatBot {
    public static final String ID = "vk";
    /** Обратный индекс: владелец — диалог VK (peer_id), ключ — UUID игрока, значение — ник. */
    public static final String CHATS_NAMESPACE = "pnauth-vk-chat";
    /** Диалоги с id от этого числа — беседы, бот отвечает только в личных сообщениях. */
    private static final long CHAT_PEERS = 2_000_000_000L;

    private final VkConfig config;
    private final VkApi vk;
    private volatile long groupId;
    private volatile String server;
    private volatile String key;
    private volatile String ts;
    private volatile boolean polling;
    private volatile boolean waited;
    private volatile boolean warned;

    public VkBot(
        VkConfig config,
        AuthApi api,
        AddonStorage chats,
        GamePlayers players,
        AuthMessages messages,
        PnLogger logger,
        Executor executor
    ) {
        super(ID, "VK", config.limits(), config.texts, config.buttons, Markup.PLAIN,
            api, chats, players, messages, logger, executor);
        this.config = config;
        this.vk = new VkApi(config.apiUrl, config.token, config.apiVersion, executor);
    }

    public static boolean usable(VkConfig config) {
        return config != null && config.enabled && config.token != null && !config.token.isBlank();
    }

    @Override
    protected CompletableFuture<String> connect() {
        Map<String, String> params = config.groupId > 0 ? Map.of("group_id", String.valueOf(config.groupId)) : Map.of();
        return vk.call("groups.getById", params).thenCompose(response -> {
            JsonNode group = response.has("groups") ? response.path("groups").path(0) : response.path(0);
            groupId = group.path("id").asLong();
            if (groupId <= 0) {
                throw new IllegalStateException("ключ не от сообщества");
            }
            String screen = group.path("screen_name").asText("club" + groupId);
            return enableEvents()
                .thenCompose(ignored -> longPollServer())
                .thenApply(ignored -> {
                    polling = true;
                    poll();
                    return screen;
                });
        });
    }

    /** Включает Long Poll и события message_new / message_event; без права «управление» просто предупреждает. */
    private CompletableFuture<Void> enableEvents() {
        return vk.call("groups.setLongPollSettings", Map.of(
                "group_id", String.valueOf(groupId),
                "enabled", "1",
                "api_version", config.apiVersion,
                "message_new", "1",
                "message_event", "1"))
            .handle((result, error) -> {
                if (error != null) {
                    logger.warning("VK: не удалось включить Long Poll сам (" + cause(error) + "). "
                        + "Включите в сообществе Long Poll API и события «Входящее сообщение» и «Действие с сообщением».");
                }
                return null;
            });
    }

    private CompletableFuture<Void> longPollServer() {
        return vk.call("groups.getLongPollServer", Map.of("group_id", String.valueOf(groupId))).thenAccept(result -> {
            server = result.path("server").asText();
            key = result.path("key").asText();
            ts = result.path("ts").asText();
        });
    }

    @Override
    protected void disconnect() {
        polling = false;
    }

    @Override
    public String openUrl(String code) {
        return "https://vk.me/" + botName();
    }

    @Override
    protected CompletableFuture<String> send(String chat, String text, List<List<Button>> rows) {
        return vk.send(chat, text, rows, ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE));
    }

    @Override
    protected CompletableFuture<?> edit(String chat, String messageId, String text, List<List<Button>> rows) {
        return vk.edit(chat, messageId, text, rows);
    }

    private void poll() {
        if (!polling) {
            return;
        }
        if (!leads()) {
            waited = true;
            CompletableFuture.delayedExecutor(2, java.util.concurrent.TimeUnit.SECONDS).execute(this::poll);
            return;
        }
        if (waited) {
            // Пока главным был другой, позиция устарела: берём свежую, чтобы не выполнить старое.
            waited = false;
            longPollServer().whenComplete((ignored, error) -> poll());
            return;
        }
        vk.check(server, key, ts, 25).whenComplete((result, error) -> {
            if (error != null) {
                retry(error);
                return;
            }
            warned = false;
            int failed = result.path("failed").asInt(0);
            if (failed == 1) {
                ts = result.path("ts").asText(ts);
                poll();
                return;
            }
            if (failed != 0) {
                longPollServer().whenComplete((ignored, refreshError) -> {
                    if (refreshError != null) {
                        retry(refreshError);
                    } else {
                        poll();
                    }
                });
                return;
            }
            ts = result.path("ts").asText(ts);
            for (JsonNode update : result.path("updates")) {
                try {
                    handle(update);
                } catch (RuntimeException failure) {
                    logger.warning("VK: не удалось обработать сообщение: " + cause(failure));
                }
            }
            poll();
        });
    }

    private void retry(Throwable error) {
        if (polling && !warned) {
            warned = true;
            logger.warning("VK недоступен, повторяю: " + cause(error));
        }
        CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS, executor).execute(() -> {
            if (server == null) {
                longPollServer().whenComplete((ignored, again) -> poll());
            } else {
                poll();
            }
        });
    }

    private void handle(JsonNode update) {
        String type = update.path("type").asText();
        JsonNode object = update.path("object");
        if ("message_event".equals(type)) {
            String peer = object.path("peer_id").asText();
            vk.answer(object.path("event_id").asText(), object.path("user_id").asText(), peer).exceptionally(error -> null);
            JsonNode payload = object.path("payload");
            if (payload.isTextual()) {
                payload = readJson(payload.asText());
            }
            onButton(peer, object.path("conversation_message_id").asText(), payload.path("d").asText(""));
            return;
        }
        if (!"message_new".equals(type)) {
            return;
        }
        JsonNode message = object.has("message") ? object.path("message") : object;
        long peer = message.path("peer_id").asLong();
        long from = message.path("from_id").asLong();
        if (peer <= 0 || peer >= CHAT_PEERS || from <= 0) {
            return;
        }
        String text = message.path("text").asText("");
        vk.call("users.get", Map.of("user_ids", String.valueOf(from), "fields", "screen_name"))
            .handle((users, error) -> account(users, from))
            .thenAccept(account -> onText(String.valueOf(peer), account, text))
            .exceptionally(this::failed);
    }

    private JsonNode readJson(String text) {
        try {
            return vk.json().readTree(text);
        } catch (java.io.IOException ignored) {
            return vk.json().createObjectNode();
        }
    }

    private static String account(JsonNode users, long from) {
        JsonNode user = users != null ? users.path(0) : null;
        if (user == null || user.isMissingNode()) {
            return "vk.com/id" + from;
        }
        String screen = user.path("screen_name").asText("");
        if (!screen.isBlank()) {
            return "@" + screen;
        }
        return (user.path("first_name").asText("") + " " + user.path("last_name").asText("")).trim();
    }
}
