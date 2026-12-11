package ru.privatenull.pnauth.verification.bot;

import com.fasterxml.jackson.databind.JsonNode;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.limbo.process.Downloads;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * «Город, Страна» по IP для сообщений ботов. Выключено по умолчанию: адрес игрока уходит стороннему сервису.
 * Ответы запоминаются, чтобы один IP не спрашивали при каждом входе.
 */
public final class GeoPlace {
    private record Cached(String place, long until) {
    }

    private static final Map<String, Cached> CACHE = new ConcurrentHashMap<>();
    private static final int CACHE_LIMIT = 2_000;

    /** Как получить JSON по адресу; в тестах подменяется. */
    static volatile Function<String, JsonNode> fetch = url -> {
        try {
            return Downloads.json(url);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException(failure.getMessage(), failure);
        }
    };

    private GeoPlace() {
    }

    /** Место для IP или пустая строка: выключено, адрес не публичный, сервис не ответил. Никогда не падает. */
    public static CompletableFuture<String> describe(String ip) {
        MessengersFile.Geo settings = Config.MESSENGERS.GEO;
        if (settings == null || !settings.ENABLED || !publicAddress(ip)) {
            return CompletableFuture.completedFuture("");
        }
        long now = System.currentTimeMillis();
        Cached cached = CACHE.get(ip);
        if (cached != null && cached.until() > now) {
            return CompletableFuture.completedFuture(cached.place());
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                String place = format(fetch.apply(settings.URL.replace("{ip}", ip)), settings.CITY, settings.COUNTRY);
                if (CACHE.size() >= CACHE_LIMIT) {
                    CACHE.clear();
                }
                CACHE.put(ip, new Cached(place, System.currentTimeMillis() + settings.CACHE.toMillis()));
                return place;
            } catch (RuntimeException failure) {
                return "";
            }
        });
    }

    /** «Город, Страна», только то, что есть; пусто, если нет ничего. */
    static String format(JsonNode answer, String cityField, String countryField) {
        String city = answer == null ? "" : answer.path(cityField).asText("").trim();
        String country = answer == null ? "" : answer.path(countryField).asText("").trim();
        return String.join(", ", List.of(city, country).stream().filter(part -> !part.isEmpty()).toList());
    }

    /** Домашние, локальные и служебные адреса не спрашиваем: места у них нет. */
    static boolean publicAddress(String ip) {
        if (ip == null || ip.isBlank() || !ip.matches("[0-9a-fA-F:.]+")) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(ip);
            return !(address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress());
        } catch (java.net.UnknownHostException failure) {
            return false;
        }
    }

    /**
     * Подставляет {@code {place}}; если места нет, строки с ним выпадают целиком, а не остаются пустыми.
     * Значение экранирует вызывающий.
     */
    static String applyPlace(String template, String place) {
        if (!place.isEmpty()) {
            return template.replace("{place}", place);
        }
        // Закрывающие теги пропавшей строки остаются: иначе цитата в Telegram не закроется и сообщение не уйдёт.
        java.util.List<String> kept = new java.util.ArrayList<>();
        java.util.regex.Pattern closing = java.util.regex.Pattern.compile("</[a-zA-Z]+>");
        for (String line : template.split("\n", -1)) {
            if (!line.contains("{place}")) {
                kept.add(line);
                continue;
            }
            StringBuilder tags = new StringBuilder();
            java.util.regex.Matcher found = closing.matcher(line);
            while (found.find()) {
                tags.append(found.group());
            }
            if (tags.length() > 0 && !kept.isEmpty()) {
                kept.set(kept.size() - 1, kept.get(kept.size() - 1) + tags);
            }
        }
        return String.join("\n", kept);
    }

    static void clearCache() {
        CACHE.clear();
    }
}
