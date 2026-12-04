package ru.privatenull.pnauth.verification.vk;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.event.AuthEvents;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.message.AuthMessages;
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
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** VK-бот против поддельного VK API и Long Poll: привязка по коду, вход по callback-кнопке. */
class VkBotTest {
    private static final long PEER = 777L;
    private final ObjectMapper json = new ObjectMapper();
    private final BlockingQueue<ObjectNode> updates = new LinkedBlockingQueue<>();
    private final List<Map<String, String>> sent = new CopyOnWriteArrayList<>();
    private final List<String> methods = new CopyOnWriteArrayList<>();

    @Test
    void linksByCodeAndConfirmsLoginWithCallbackButton(@TempDir Path dir) throws Exception {
        HttpServer server = fakeVk();
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        List<String> inGame = new CopyOnWriteArrayList<>();
        UUID playerId = UUID.randomUUID();
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("vk.db"), "", "");
             AuthService service = new AuthService(
                 repository,
                 AuthSettings.defaults(),
                 new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                 FeatureSettings.defaults(),
                 AuthEvents.authEvents(),
                 new DefaultAuthExtensionRegistry(),
                 executor)) {
            VkConfig config = VkConfig.forLocale("ru");
            config.enabled = true;
            config.token = "test";
            config.apiUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/method";
            VkBot bot = new VkBot(config, service, service.addonStorage(VkBot.CHATS_NAMESPACE),
                players(inGame), AuthMessages.load("ru", MessageFormat.MINI_MESSAGE), silentLogger(), executor);
            try {
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS, service.register(playerId, "Alex", "secret123", "secret123").join());
                bot.start();
                waitFor(bot::ready);
                assertEquals("pnserver", bot.botName());
                assertEquals("https://vk.me/pnserver", bot.openUrl("ABC123"));
                assertTrue(methods.contains("groups.setLongPollSettings"));

                // Код из /link vk игрок пишет в личку сообществу, привязку подтверждает в игре.
                String code = bot.issueCode(playerId).join();
                message(PEER, code);
                waitFor(() -> inGame.stream().anyMatch(text -> text.contains("/link accept") && text.contains("VK")));
                waitFor(() -> lastText().contains("Почти готово"));
                assertFalse(lastText().contains("<b>"), "VK без разметки: " + lastText());
                assertTrue(bot.hasPending(playerId));
                assertTrue(bot.accept(playerId).join());
                VerificationBinding binding = bot.binding(playerId).join().orElseThrow();
                assertEquals(String.valueOf(PEER), binding.target());
                assertEquals("@alex_vk", binding.metadata().get(ChatBot.ACCOUNT));

                // Сообщения из бесед бот не читает.
                message(2_000_000_001L, "привет");

                // Вход ждёт кнопки «Это я».
                service.logout(playerId).join();
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(playerId, "secret123").join());
                waitFor(() -> lastText().contains("Вход в аккаунт Alex"));
                String approve = firstButton(sent.get(sent.size() - 1));
                assertTrue(approve.startsWith("ok:"), approve);

                button(PEER + 1, approve);
                Thread.sleep(300);
                assertEquals(AuthStatus.UNAUTHENTICATED, service.status(playerId));

                button(PEER, approve);
                waitFor(() -> service.status(playerId) == AuthStatus.AUTHENTICATED);
                waitFor(() -> lastText().contains("подтверждён"));
                assertTrue(methods.contains("messages.sendMessageEventAnswer"));
                assertTrue(methods.contains("messages.edit"));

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

    private HttpServer fakeVk() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        String lp = "http://127.0.0.1:%d/lp";
        server.createContext("/method/", exchange -> {
            String method = exchange.getRequestURI().getPath().substring("/method/".length());
            methods.add(method);
            Map<String, String> params = form(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            ObjectNode reply = json.createObjectNode();
            switch (method) {
                case "groups.getById" -> reply.putObject("response").putArray("groups").addObject()
                    .put("id", 42).put("screen_name", "pnserver");
                case "groups.getLongPollServer" -> reply.putObject("response")
                    .put("server", String.format(lp, server.getAddress().getPort())).put("key", "k").put("ts", "1");
                case "users.get" -> reply.putArray("response").addObject()
                    .put("first_name", "Alex").put("last_name", "VK").put("screen_name", "alex_vk");
                case "messages.send", "messages.edit" -> {
                    sent.add(params);
                    if ("messages.send".equals(method)) {
                        reply.putArray("response").addObject().put("peer_id", params.get("peer_ids"))
                            .put("conversation_message_id", sent.size());
                    } else {
                        reply.put("response", 1);
                    }
                }
                default -> reply.put("response", 1);
            }
            respond(exchange, reply);
        });
        server.createContext("/lp", exchange -> {
            ObjectNode reply = json.createObjectNode().put("ts", "2");
            ArrayNode result = reply.putArray("updates");
            try {
                ObjectNode update = updates.poll(1, TimeUnit.SECONDS);
                if (update != null) {
                    result.add(update);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            respond(exchange, reply);
        });
        server.start();
        return server;
    }

    private void respond(HttpExchange exchange, ObjectNode reply) throws IOException {
        byte[] bytes = reply.toString().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static Map<String, String> form(String body) {
        Map<String, String> params = new HashMap<>();
        for (String pair : body.split("&")) {
            int split = pair.indexOf('=');
            if (split > 0) {
                params.put(URLDecoder.decode(pair.substring(0, split), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(split + 1), StandardCharsets.UTF_8));
            }
        }
        return params;
    }

    private void message(long peer, String text) {
        ObjectNode update = json.createObjectNode().put("type", "message_new");
        update.putObject("object").putObject("message").put("peer_id", peer).put("from_id", peer).put("text", text);
        updates.add(update);
    }

    private void button(long peer, String data) {
        ObjectNode update = json.createObjectNode().put("type", "message_event");
        ObjectNode object = update.putObject("object")
            .put("peer_id", peer).put("user_id", peer).put("event_id", "e1").put("conversation_message_id", 1);
        object.putObject("payload").put("d", data);
        updates.add(update);
    }

    private String firstButton(Map<String, String> message) throws Exception {
        String payload = json.readTree(message.get("keyboard")).path("buttons").get(0).get(0).path("action").path("payload").asText();
        return json.readTree(payload).path("d").asText();
    }

    private String lastText() {
        return sent.isEmpty() ? "" : sent.get(sent.size() - 1).getOrDefault("message", "");
    }

    private static GamePlayers players(List<String> inGame) {
        return new GamePlayers() {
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
