package ru.privatenull.pnauth.verification.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.verification.bot.Banners;
import ru.privatenull.pnauth.verification.bot.ChannelGate;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;
import ru.privatenull.pnauth.verification.bot.Markup;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;

/** Telegram-бот pnAuth: long polling Bot API, кнопки под сообщениями. Логика привязки и меню — в {@link ChatBot}. */
public final class TelegramBot extends ChatBot implements ChannelGate {
    public static final String ID = "telegram";
    /** Обратный индекс: владелец — чат Telegram, ключ — UUID игрока, значение — ник. */
    public static final String CHATS_NAMESPACE = "pnauth-tg-chat";

    private final TelegramApi telegram;
    private final TelegramConfig settings;
    private volatile MiniApp miniApp;
    private final ObjectMapper json = new ObjectMapper();
    private final String widget;
    /** После отказа Telegram в виджетах не спрашиваем снова до этого времени. */
    private volatile long widgetsBlockedUntil;
    private volatile long offset;
    private volatile boolean polling;
    private volatile boolean warned;

    public TelegramBot(
        TelegramConfig config,
        AuthApi api,
        AddonStorage chats,
        GamePlayers players,
        AuthMessages messages,
        PnLogger logger,
        Executor executor
    ) {
        super(ID, "Telegram", config.limits(), config.texts, config.buttons, Markup.HTML,
            api, chats, players, messages, logger, executor);
        this.telegram = new TelegramApi(config.apiUrl, config.token, executor);
        this.settings = config;
        this.widget = config.widget ? page() : "";
        this.telegram.appUrl(config.appUrl);
    }

    public static boolean usable(TelegramConfig config) {
        return config != null && config.enabled && config.token != null && !config.token.isBlank();
    }

    /** Статус участника канала: создатель, админ и участник подходят; «ограничен» — если всё ещё в канале. */
    @Override
    public CompletableFuture<Boolean> subscribed(String chat, String channel) {
        ObjectNode body = telegram.body();
        body.put("chat_id", channel);
        body.put("user_id", Long.parseLong(chat));
        return telegram.call("getChatMember", body).thenApply(member -> switch (member.path("status").asText()) {
            case "creator", "administrator", "member" -> true;
            case "restricted" -> member.path("is_member").asBoolean();
            default -> false;
        });
    }

    @Override
    protected CompletableFuture<String> connect() {
        return telegram.call("getMe", telegram.body()).thenApply(me -> {
            polling = true;
            commands();
            openApp();
            poll();
            return me.path("username").asText("");
        });
    }

    @Override
    protected void disconnect() {
        polling = false;
        MiniApp running = miniApp;
        if (running != null) {
            miniApp = null;
            running.close();
        }
    }

    @Override
    protected String appUrl() {
        return miniApp == null ? "" : settings.appUrl;
    }

    /** Поднимает мини-приложение, если оно включено, и ставит кнопку рядом с полем ввода. */
    private void openApp() {
        if (settings.appUrl.isBlank()) {
            return;
        }
        if (!settings.appUrl.startsWith("https://")) {
            logger.warning("Telegram: telegram-mini-app.public-url должен начинаться с https://, приложение не запущено.");
            return;
        }
        try {
            miniApp = new MiniApp(settings.appHost, settings.appPort, settings.token, logger, this::app);
        } catch (IOException | RuntimeException failure) {
            logger.warning("Telegram: мини-приложение не запустилось на " + settings.appHost + ":" + settings.appPort
                + ": " + cause(failure));
            return;
        }
        ObjectNode body = telegram.body();
        body.putObject("menu_button").put("type", "web_app").put("text", "pnAuth")
            .putObject("web_app").put("url", settings.appUrl);
        telegram.call("setChatMenuButton", body).exceptionally(error -> {
            logger.warning("Telegram: не удалось поставить кнопку приложения: " + cause(error));
            return null;
        });
        logger.info("Telegram: мини-приложение слушает " + settings.appHost + ":" + miniApp.port() + " → " + settings.appUrl);
    }

    @Override
    public String openUrl(String code) {
        return "https://t.me/" + botName() + "?start=" + code;
    }

    @Override
    protected CompletableFuture<String> send(String chat, String text, List<List<Button>> rows) {
        return telegram.send(chat, text, rows, keyboard()).thenApply(message -> message.path("message_id").asText());
    }

    @Override
    protected CompletableFuture<?> edit(String chat, String messageId, String text, List<List<Button>> rows) {
        long id = Long.parseLong(messageId);
        return telegram.edit(chat, id, text, rows)
            .<CompletableFuture<?>>handle((done, error) -> {
                if (error == null) {
                    return CompletableFuture.completedFuture(done);
                }
                // У сообщения с картинкой меняется подпись, а не текст.
                return cause(error).contains("no text in the message")
                    ? telegram.editCaption(chat, id, text, rows)
                    : CompletableFuture.failedFuture(error);
            })
            .thenCompose(next -> next);
    }

    @Override
    protected CompletableFuture<String> sendBanner(Banners.Banner banner, String chat, String text,
                                                   List<List<Button>> rows) {
        Banners.Image image = fits(text) ? settings.banners.find(banner).orElse(null) : null;
        if (image == null) {
            return send(chat, text, rows);
        }
        return telegram.photo(chat, image, text, rows, keyboard())
            .thenApply(message -> message.path("message_id").asText())
            .<CompletableFuture<String>>handle((id, error) -> {
                if (error == null) {
                    return CompletableFuture.completedFuture(id);
                }
                // Картинка не прошла: сообщение всё равно должно дойти.
                logger.warning("Telegram: картинка " + image.fileName() + " не отправилась: " + cause(error));
                return send(chat, text, rows);
            })
            .thenCompose(next -> next);
    }

    @Override
    protected CompletableFuture<?> editBanner(Banners.Banner banner, String chat, String messageId, String text,
                                              List<List<Button>> rows) {
        Banners.Image image = fits(text) ? settings.banners.find(banner).orElse(null) : null;
        if (image == null) {
            return edit(chat, messageId, text, rows);
        }
        return telegram.editPhoto(chat, Long.parseLong(messageId), image, text, rows)
            .<CompletableFuture<?>>handle((done, error) -> {
                if (error == null || cause(error).contains("not modified")) {
                    return CompletableFuture.completedFuture(done);
                }
                logger.warning("Telegram: картинка " + image.fileName() + " не заменилась: " + cause(error));
                return edit(chat, messageId, text, rows);
            })
            .thenCompose(next -> next);
    }

    /** Подпись под фото у Telegram не длиннее 1024 знаков без разметки. */
    private static boolean fits(String text) {
        return text.replaceAll("<[^>]+>", "").length() <= 1024;
    }

    @Override
    protected boolean canErase() {
        return true;
    }

    @Override
    protected void erase(String chat, String messageId) {
        telegram.delete(chat, Long.parseLong(messageId)).exceptionally(error -> {
            logger.warning("Telegram: не удалось удалить сообщение с паролем: " + cause(error));
            return null;
        });
    }

    private void poll() {
        if (!polling) {
            return;
        }
        if (!leads()) {
            // Сообщения принимает другой прокси; этот только отправляет и ждёт своей очереди.
            CompletableFuture.delayedExecutor(2, TimeUnit.SECONDS, executor).execute(this::poll);
            return;
        }
        ObjectNode body = telegram.body().put("offset", offset).put("timeout", 25);
        body.putArray("allowed_updates").add("message").add("callback_query").add("widget_query");
        telegram.call("getUpdates", body, Duration.ofSeconds(40)).whenComplete((updates, error) -> {
            if (error != null) {
                if (polling && !warned) {
                    warned = true;
                    logger.warning("Telegram недоступен, повторяю: " + cause(error));
                }
                CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS, executor).execute(this::poll);
                return;
            }
            warned = false;
            try {
                if (updates != null) {
                    for (JsonNode update : updates) {
                        offset = update.path("update_id").asLong() + 1;
                        try {
                            handle(update);
                        } catch (RuntimeException failure) {
                            logger.warning("Telegram: не удалось обработать сообщение: " + cause(failure));
                        }
                    }
                }
            } finally {
                // Опрос не должен умирать: иначе кнопки в боте зависают, хотя сообщения уходят.
                poll();
            }
        });
    }

    /** Меню команд рядом с полем ввода. */
    private void commands() {
        ObjectNode body = telegram.body();
        ArrayNode list = body.putArray("commands");
        list.addObject().put("command", "menu").put("description", "👤");
        list.addObject().put("command", "help").put("description", "❓");
        list.addObject().put("command", "admin").put("description", "🛠");
        list.addObject().put("command", "id").put("description", "🆔");
        telegram.call("setMyCommands", body).exceptionally(error -> null);
    }

    private static String page() {
        try (InputStream stream = TelegramBot.class.getResourceAsStream("/pnauth-widget.html")) {
            return stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            return "";
        }
    }

    private String data(Map<String, Object> state) {
        try {
            return json.writeValueAsString(state);
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @Override
    protected CompletableFuture<Boolean> sendCard(String chat, Map<String, Object> state, List<List<Button>> rows) {
        if (widget.isEmpty() || System.currentTimeMillis() < widgetsBlockedUntil) {
            return CompletableFuture.completedFuture(false);
        }
        return telegram.widget(chat, widget, data(state), "👤 " + state.get("name"), rows)
            .thenApply(message -> true)
            .exceptionally(error -> {
                if (!cause(error).contains("WIDGET_NOT_ALLOWED")) {
                    throw new CompletionException(error);
                }
                widgetsBlockedUntil = System.currentTimeMillis() + Duration.ofHours(1).toMillis();
                logger.warning("Telegram пока не разрешает этому боту HTML-виджеты, показываю карточку с таблицей. "
                    + "Проверю снова через час.");
                return false;
            });
    }

    @Override
    protected CompletableFuture<Boolean> showTable(String chat, String messageId, String html, List<List<Button>> rows) {
        if (!settings.rich) {
            return CompletableFuture.completedFuture(false);
        }
        Long id = messageId == null ? null : Long.valueOf(messageId);
        return telegram.rich(chat, id, html, rows)
            .<CompletableFuture<?>>handle((done, error) -> {
                if (error == null) {
                    return CompletableFuture.completedFuture(done);
                }
                // Сообщение с картинкой в таблицу не переделать: шлём новое и убираем старое.
                return id != null && cause(error).contains("no text in the message")
                    ? telegram.rich(chat, null, html, rows).thenCompose(sent -> telegram.delete(chat, id)
                        .exceptionally(ignored -> null))
                    : CompletableFuture.failedFuture(error);
            })
            .thenCompose(next -> next)
            .thenApply(message -> true)
            .exceptionally(error -> {
                // Ничего не изменилось: сообщение уже такое, обычный текст поверх не нужен.
                if (cause(error).contains("not modified")) {
                    return true;
                }
                throw new CompletionException(error);
            });
    }

    /** Нажатие внутри виджета: «действие:UUID». Отвечаем всегда, потом обновляем карточку. */
    private void widgetQuery(JsonNode query) {
        String queryId = query.path("id").asText();
        String chat = query.path("chat").path("id").asText();
        long messageId = query.path("message_id").asLong();
        String[] parts = query.path("type").path("data").asText(query.path("data").asText("")).split(":", 2);
        UUID player;
        try {
            // Только личный чат: нажавший и есть владелец чата.
            if (parts.length != 2 || !chat.equals(query.path("from").path("id").asText())) {
                throw new IllegalArgumentException();
            }
            player = UUID.fromString(parts[1]);
        } catch (IllegalArgumentException foreign) {
            telegram.answerWidget(queryId, null).exceptionally(error -> null);
            return;
        }
        CompletableFuture<Map<String, Object>> action = switch (parts[0]) {
            case "kick", "confirm", "reset", "unlink" -> app(chat, Map.of("action", parts[0], "player", parts[1]));
            default -> CompletableFuture.completedFuture(Map.of());
        };
        action.thenCompose(result -> {
            Object password = result.get("password");
            String answer = password != null ? "🔑 " + password : String.valueOf(result.getOrDefault("message", ""));
            return telegram.answerWidget(queryId, answer)
                .thenCompose(done -> card(chat, player))
                .thenCompose(state -> state.isEmpty()
                    ? CompletableFuture.completedFuture(null)
                    : telegram.widgetData(chat, messageId, data(state)));
        }).exceptionally(error -> {
            if (!cause(error).contains("not modified")) {
                logger.warning("Telegram: виджет: " + cause(error));
            }
            return null;
        });
    }

    private void handle(JsonNode update) {
        if (update.has("widget_query")) {
            widgetQuery(update.path("widget_query"));
            return;
        }
        if (update.has("callback_query")) {
            JsonNode query = update.path("callback_query");
            telegram.answer(query.path("id").asText(), null).exceptionally(error -> null);
            JsonNode message = query.path("message");
            onButton(message.path("chat").path("id").asText(), message.path("message_id").asText(), query.path("data").asText(""));
            return;
        }
        JsonNode message = update.path("message");
        if (!"private".equals(message.path("chat").path("type").asText())) {
            return;
        }
        onText(message.path("chat").path("id").asText(), account(message.path("from")), message.path("text").asText(""),
            message.path("message_id").asText());
    }

    private static String account(JsonNode from) {
        String username = from.path("username").asText("");
        return username.isBlank() ? from.path("first_name").asText("Telegram") : "@" + username;
    }
}
