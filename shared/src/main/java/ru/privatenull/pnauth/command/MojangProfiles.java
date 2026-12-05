package ru.privatenull.pnauth.command;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import ru.privatenull.pnauth.config.Config;

/** Спрашивает Mojang, куплена ли игра на такой ник. */
final class MojangProfiles {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private MojangProfiles() {
    }

    static CompletableFuture<Boolean> exists(String username) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(Config.METHODS.PREMIUM.PROFILE_URL
            + URLEncoder.encode(username, StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(5)).GET().build();
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding()).thenApply(response -> {
            int status = response.statusCode();
            if (status == 200) {
                return true;
            }
            if (status == 204 || status == 404) {
                return false;
            }
            // Лимит запросов или сбой: это не «лицензии нет».
            throw new IllegalStateException("Mojang answered " + status);
        });
    }
}
