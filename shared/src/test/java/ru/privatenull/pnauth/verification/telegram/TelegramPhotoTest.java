package ru.privatenull.pnauth.verification.telegram;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.verification.bot.Banners;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TelegramPhotoTest {
    @Test
    void uploadsOnceAndThenReusesTheFileId() throws Exception {
        List<String> requests = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/bottest/", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reply = "{\"ok\":true,\"result\":{\"message_id\":1,\"photo\":[{\"file_id\":\"small\"},{\"file_id\":\"big\"}]}}"
                .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });
        server.start();
        var executor = Executors.newCachedThreadPool();
        try {
            TelegramApi api = new TelegramApi("http://127.0.0.1:" + server.getAddress().getPort(), "test", executor);
            Banners.Image image = new Banners.Image("login.jpg", "picture".getBytes(StandardCharsets.UTF_8), "one");
            api.photo("42", image, "<b>Вход</b>", new ArrayList<>(), List.of()).join();
            api.photo("42", image, "Вход", new ArrayList<>(), List.of()).join();
            assertTrue(requests.get(0).contains("filename=\"login.jpg\"") && requests.get(0).contains("<b>Вход</b>")
                && requests.get(0).contains("name=\"chat_id\"\r\n\r\n42"), requests.get(0));
            assertTrue(requests.get(1).contains("\"photo\":\"big\""), requests.get(1));
        } finally {
            server.stop(0);
            executor.shutdownNow();
        }
    }
}
