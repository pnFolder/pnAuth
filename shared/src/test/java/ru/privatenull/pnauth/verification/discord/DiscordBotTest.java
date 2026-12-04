package ru.privatenull.pnauth.verification.discord;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Discord-бот против поддельного REST API; события gateway подаются напрямую в {@code dispatch}. */
class DiscordBotTest {
    private static final String CHANNEL = "1100000000000000001";
    private final ObjectMapper json = new ObjectMapper();
    private final List<JsonNode> sent = new CopyOnWriteArrayList<>();
    private final List<String> calls = new CopyOnWriteArrayList<>();

    @Test
    void linksByDirectMessageAndConfirmsLoginWithButton(@TempDir Path dir) throws Exception {
        HttpServer server = fakeDiscord();
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);
        List<String> inGame = new CopyOnWriteArrayList<>();
        UUID playerId = UUID.randomUUID();
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("ds.db"), "", "");
             AuthService service = new AuthService(
                 repository,
                 AuthSettings.defaults(),
                 new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                 FeatureSettings.defaults(),
                 AuthEvents.authEvents(),
                 new DefaultAuthExtensionRegistry(),
                 executor)) {
            DiscordConfig config = DiscordConfig.forLocale("ru");
            config.enabled = true;
            config.token = "test";
            config.apiUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/api";
            DiscordBot bot = new DiscordBot(config, service, service.addonStorage(DiscordBot.CHATS_NAMESPACE),
                players(inGame), AuthMessages.load("ru", MessageFormat.MINI_MESSAGE), silentLogger(), executor);
            try {
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.SUCCESS, service.register(playerId, "Alex", "secret123", "secret123").join());
                bot.start();
                waitFor(bot::ready);
                assertEquals("pnbot", bot.botName());
                assertEquals("https://discord.com/users/999", bot.openUrl("ABC123"));

                // Сообщения на сервере (не в личке) и от ботов не читаются.
                ObjectNode guild = dm("hello", "1");
                guild.put("guild_id", "5");
                bot.dispatch("MESSAGE_CREATE", guild);
                Thread.sleep(200);
                assertTrue(sent.isEmpty());

                String code = bot.issueCode(playerId).join();
                bot.dispatch("MESSAGE_CREATE", dm(code, "1"));
                waitFor(() -> inGame.stream().anyMatch(text -> text.contains("/link accept") && text.contains("Discord")));
                waitFor(() -> lastText().contains("Почти готово"));
                assertTrue(lastText().contains("**alex**"), "Markdown Discord: " + lastText());
                assertTrue(bot.accept(playerId).join());
                VerificationBinding binding = bot.binding(playerId).join().orElseThrow();
                assertEquals(CHANNEL, binding.target());
                assertEquals("@alex_ds", binding.metadata().get(ChatBot.ACCOUNT));

                service.logout(playerId).join();
                service.onJoin(playerId, "Alex", "1.2.3.4").join();
                assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(playerId, "secret123").join());
                waitFor(() -> lastText().contains("Вход в аккаунт Alex"));
                JsonNode button = sent.get(sent.size() - 1).path("components").get(0).path("components").get(0);
                String approve = button.path("custom_id").asText();
                assertTrue(approve.startsWith("ok:"), approve);
                assertEquals(3, button.path("style").asInt(), "«Это я» зелёная");

                bot.dispatch("INTERACTION_CREATE", click("2200000000000000002", approve));
                Thread.sleep(300);
                assertEquals(AuthStatus.UNAUTHENTICATED, service.status(playerId));

                bot.dispatch("INTERACTION_CREATE", click(CHANNEL, approve));
                waitFor(() -> service.status(playerId) == AuthStatus.AUTHENTICATED);
                waitFor(() -> lastText().contains("подтверждён"));
                waitFor(() -> calls.stream().anyMatch(call -> call.startsWith("POST /api/interactions/")));
                assertTrue(calls.stream().anyMatch(call -> call.startsWith("PATCH /api/channels/" + CHANNEL + "/messages/")));

                assertTrue(bot.unlink(playerId).join());
                assertFalse(bot.binding(playerId).join().isPresent());
            } finally {
                bot.close();
            }
        } finally {
            server.stop(0);
            executor.shutdownNow();
        }
    }

    private HttpServer fakeDiscord() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/api/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            calls.add(method + " " + path);
            byte[] request = exchange.getRequestBody().readAllBytes();
            ObjectNode reply = json.createObjectNode();
            if (path.equals("/api/users/@me")) {
                reply.put("id", "999").put("username", "pnbot");
            } else if (path.equals("/api/gateway/bot")) {
                // Gateway недоступен: бот тихо переподключается, а события тест подаёт сам.
                reply.put("url", "ws://127.0.0.1:1");
            } else if (path.startsWith("/api/channels/")) {
                sent.add(json.readTree(request));
                reply.put("id", String.valueOf(sent.size()));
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

    private ObjectNode dm(String content, String messageId) {
        ObjectNode message = json.createObjectNode().put("id", messageId).put("channel_id", CHANNEL).put("content", content);
        message.putObject("author").put("id", "123").put("username", "alex_ds");
        return message;
    }

    private ObjectNode click(String channel, String customId) {
        ObjectNode interaction = json.createObjectNode().put("id", "i1").put("token", "t").put("type", 3)
            .put("channel_id", channel);
        interaction.putObject("message").put("id", "1");
        interaction.putObject("data").put("custom_id", customId);
        interaction.putObject("user").put("id", "123");
        return interaction;
    }

    private String lastText() {
        return sent.isEmpty() ? "" : sent.get(sent.size() - 1).path("content").asText();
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
