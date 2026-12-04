package ru.privatenull.pnauth.verification.telegram;

import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.files.SecurityFile;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.event.AuthEvents;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.Messages;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.VerificationBinding;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;

import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import ru.privatenull.pnauth.api.AdmissionDecision;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Бот против поддельного Telegram: привязка по коду с подтверждением в игре и вход по кнопке. */
class TelegramBotTest {
    private static final long CHAT = 4242L;
    private final ObjectMapper json = new ObjectMapper();
    private final BlockingQueue<ObjectNode> updates = new LinkedBlockingQueue<>();
    private final List<JsonNode> sent = new CopyOnWriteArrayList<>();
    private long nextUpdate = 1;
    private final List<JsonNode> widgets = new CopyOnWriteArrayList<>();
    private final List<JsonNode> edited = new CopyOnWriteArrayList<>();

    private void widget(long from, String data) {
        ObjectNode update = json.createObjectNode().put("update_id", nextUpdate++);
        ObjectNode query = update.putObject("widget_query").put("id", "w" + nextUpdate).put("message_id", 500)
            .put("data", data);
        query.putObject("chat").put("id", CHAT).put("type", "private");
        query.putObject("from").put("id", from);
        updates.add(update);
    }
    private final List<JsonNode> deleted = new CopyOnWriteArrayList<>();

    @Test
    void linksByCodeAndConfirmsLoginWithButton(@TempDir Path dir) throws Exception {
        // Игровые карточки берут действующие тексты: тест не должен ждать, что их загрузил кто-то до него.
        Messages.use(AuthMessages.load("ru"));
        HttpServer server = fakeTelegram();
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        List<String> inGame = new CopyOnWriteArrayList<>();
        UUID playerId = UUID.randomUUID();
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("tg.db"), "", "");
             AuthService service = new AuthService(
                 repository,
                 SecurityFile.plain(),
                 new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                 PnAuthYamlConfig.plain(),
                 AuthEvents.authEvents(),
                 new DefaultAuthExtensionRegistry(),
                 executor)) {
            TelegramConfig config = TelegramConfig.forLocale("ru");
            config.enabled = true;
            config.token = "test";
            config.widget(true);
            config.rich(true);
            config.apiUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            GamePlayers players = new GamePlayers() {
                @Override
                public boolean online(UUID id) {
                    return true;
                }

                @Override
                public boolean send(UUID id, String message) {
                    inGame.add(message);
                    return true;
                }

                @Override
                public boolean kick(UUID id, String message) {
                    return true;
                }
            };
            TelegramBot bot = new TelegramBot(config, service, service.addonStorage(TelegramBot.CHATS_NAMESPACE),
                players, AuthMessages.load("ru", MessageFormat.MINI_MESSAGE), silentLogger(), executor);
            bot.protection(service.protection());
            try {
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS, service.register(playerId, "Alex", "secret123", "secret123").join());
                bot.start();
                waitFor(() -> "testbot".equals(bot.botName()));

                // Код из /link telegram приходит боту через /start, привязку игрок подтверждает в игре.
                // Чужой код: владелец отклоняет в игре, или приславший отменяет кнопкой.
                message("/start " + bot.issueCode(playerId).join());
                waitFor(() -> bot.hasPending(playerId));
                assertTrue(bot.deny(playerId));
                assertFalse(bot.accept(playerId).join());
                assertFalse(bot.deny(playerId));
                message("/start " + bot.issueCode(playerId).join());
                waitFor(() -> bot.hasPending(playerId));
                button(CHAT, "xl:" + playerId);
                waitFor(() -> !bot.hasPending(playerId));
                inGame.clear();

                String code = bot.issueCode(playerId).join();
                assertEquals(code, bot.issueCode(playerId).join(), "пока код действует, он тот же");
                message("/start " + code);
                waitFor(() -> inGame.stream().anyMatch(text -> text.contains("/link accept")));
                assertTrue(lastText().contains("Почти готово"), lastText());
                assertTrue(bot.accept(playerId).join());
                VerificationBinding binding = bot.binding(playerId).join().orElseThrow();
                assertEquals(String.valueOf(CHAT), binding.target());
                assertEquals("@alex_tg", binding.metadata().get(ChatBot.ACCOUNT));
                assertFalse(bot.accept(playerId).join());

                // Вход ждёт кнопки «Это я» в боте.
                service.logout(playerId).join();
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(playerId, "secret123").join());
                waitFor(() -> lastText().contains("Вход в аккаунт Alex"));
                JsonNode request = sent.get(sent.size() - 1);
                String approve = request.path("reply_markup").path("inline_keyboard").get(0).get(0).path("callback_data").asText();
                assertTrue(approve.startsWith("ok:"), approve);
                assertEquals("success", request.path("reply_markup").path("inline_keyboard").get(0).get(0).path("style").asText());

                // Чужой чат не может подтвердить вход.
                button(CHAT + 1, approve);
                Thread.sleep(300);
                assertEquals(AuthStatus.UNAUTHENTICATED, service.status(playerId));

                button(CHAT, approve);
                waitFor(() -> service.status(playerId) == AuthStatus.AUTHENTICATED);
                waitFor(() -> lastText().contains("подтверждён"));

                // «Запомнить место»: с этого IP вход больше не подтверждается.
                waitFor(() -> lastMarkup().contains("rm:"));
                button(CHAT, sent.get(sent.size() - 1).path("reply_markup").path("inline_keyboard").get(0).get(0)
                    .path("callback_data").asText());
                waitFor(() -> lastText().contains("Место запомнено"));
                service.logout(playerId).join();
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS, service.login(playerId, "secret123").join());

                // Заморозка: на сервер не пускает, пока не разморозят из бота.
                button(CHAT, "FZ:" + playerId);
                waitFor(() -> lastText().contains("заморожен"));
                assertTrue(service.protection().places(playerId).isEmpty());
                assertEquals(AdmissionDecision.Reason.FROZEN,
                    service.checkAdmission("Alex", "1.2.3.4", 0).join().reason());
                button(CHAT + 1, "uf:" + playerId);
                Thread.sleep(300);
                assertTrue(service.protection().frozen(playerId), "someone else cannot unfreeze");
                button(CHAT, "uf:" + playerId);
                waitFor(() -> !service.protection().frozen(playerId));

                // Подтверждение можно выключить из меню бота.
                button(CHAT, "c:" + playerId);
                waitFor(() -> bot.binding(playerId).join().orElseThrow().metadata().get("confirm-login").equals("false"));
                service.logout(playerId).join();
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS, service.login(playerId, "secret123").join());

                // Свой пароль из бота: сообщение с ним удаляется.
                button(CHAT, "w:" + playerId);
                waitFor(() -> lastText().contains("Новый пароль для"));
                message("Zx9-kettle-planet");
                waitFor(() -> lastText().contains("изменён"));
                assertEquals(1, deleted.size());
                service.logout(playerId).join();
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS, service.login(playerId, "Zx9-kettle-planet").join());

                // Кик и случайный пароль сначала переспрашивают.
                button(CHAT, "k:" + playerId);
                waitFor(() -> lastText().contains("Отключить"));

                // «Мой аккаунт» присылает карточку-виджет, кнопка внутри неё работает.
                message("/menu");
                waitFor(() -> !widgets.isEmpty());
                assertTrue(widgets.get(0).path("chat_data").asText().toLowerCase().contains("alex"), widgets.get(0).toString());
                widget(CHAT + 1, "confirm:" + playerId);
                widget(CHAT, "confirm:" + playerId);
                waitFor(() -> !edited.isEmpty());
                assertTrue(edited.get(0).path("chat_data").asText().contains("\"confirm\":true"));

                // Обновление меню — карточка с таблицей на месте старого сообщения.
                button(CHAT, "m:" + playerId);
                waitFor(() -> sent.stream().anyMatch(body -> body.path("rich_message").path("html").asText().contains("<table")));

                assertTrue(bot.unlink(playerId).join());
                assertTrue(bot.binding(playerId).join().isEmpty());
            } finally {
                bot.close();
            }
        } finally {
            server.stop(0);
            executor.shutdownNow();
        }
    }

    private HttpServer fakeTelegram() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/bottest/", exchange -> {
            String method = exchange.getRequestURI().getPath().substring("/bottest/".length());
            JsonNode body = json.readTree(exchange.getRequestBody().readAllBytes());
            ObjectNode reply = json.createObjectNode().put("ok", true);
            switch (method) {
                case "getMe" -> reply.putObject("result").put("username", "testbot");
                case "getUpdates" -> {
                    ArrayNode result = reply.putArray("result");
                    try {
                        ObjectNode update = updates.poll(1, TimeUnit.SECONDS);
                        if (update != null) {
                            result.add(update);
                        }
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
                case "sendMessage", "editMessageText" -> {
                    sent.add(body);
                    reply.putObject("result").put("message_id", sent.size());
                }
                case "sendWidget" -> {
                    widgets.add(body);
                    reply.putObject("result").put("message_id", 500);
                }
                case "editMessageWidgetData" -> {
                    edited.add(body);
                    reply.put("result", true);
                }
                case "deleteMessage" -> {
                    deleted.add(body);
                    reply.put("result", true);
                }
                default -> reply.put("result", true);
            }
            byte[] bytes = reply.toString().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        return server;
    }

    private void message(String text) {
        ObjectNode update = json.createObjectNode().put("update_id", nextUpdate++);
        ObjectNode message = update.putObject("message").put("text", text).put("message_id", 77);
        message.putObject("chat").put("id", CHAT).put("type", "private");
        message.putObject("from").put("username", "alex_tg").put("first_name", "Alex");
        updates.add(update);
    }

    private void button(long chat, String data) {
        ObjectNode update = json.createObjectNode().put("update_id", nextUpdate++);
        ObjectNode query = update.putObject("callback_query").put("id", "q" + nextUpdate).put("data", data);
        ObjectNode message = query.putObject("message").put("message_id", 1);
        message.putObject("chat").put("id", chat).put("type", "private");
        updates.add(update);
    }

    private String lastText() {
        return sent.isEmpty() ? "" : sent.get(sent.size() - 1).path("text").asText();
    }

    private String lastMarkup() {
        return sent.isEmpty() ? "" : sent.get(sent.size() - 1).path("reply_markup").toString();
    }

    private static void waitFor(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            try {
                if (condition.getAsBoolean()) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // значение ещё не готово
            }
            Thread.sleep(50);
        }
        throw new AssertionError("condition not met in 5 seconds");
    }

    private static PnLogger silentLogger() {
        return (PnLogger) Proxy.newProxyInstance(PnLogger.class.getClassLoader(), new Class<?>[] {PnLogger.class},
            (proxy, method, args) -> PnLogger.class.equals(method.getReturnType()) ? proxy
                : method.getReturnType() == boolean.class ? false : null);
    }

}
