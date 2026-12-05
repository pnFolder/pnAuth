package ru.privatenull.pnauth.routing;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Какие серверы сейчас не отвечают. Опрос запускается самим выбором сервера, не чаще заданного периода, и вход
 * его не ждёт: используется результат прошлого раза.
 */
public final class ServerHealth {
    private static final Set<String> DEAD = ConcurrentHashMap.newKeySet();
    private static volatile Function<String, CompletionStage<Boolean>> pinger;
    private static volatile long checkedAt;

    private ServerHealth() {
    }

    /** Как платформа проверяет, отвечает ли сервер. */
    public static void pinger(Function<String, CompletionStage<Boolean>> value) {
        pinger = value;
        checkedAt = 0;
        DEAD.clear();
    }

    /** Опрашивает серверы, если с прошлого раза прошло {@code every}; ноль выключает проверку. */
    public static void refresh(List<String> servers, Duration every, long nowMillis) {
        Function<String, CompletionStage<Boolean>> ping = pinger;
        if (ping == null || every == null || every.isZero() || every.isNegative()) {
            DEAD.clear();
            return;
        }
        if (nowMillis - checkedAt < every.toMillis()) {
            return;
        }
        checkedAt = nowMillis;
        for (String server : servers) {
            ping.apply(server).whenComplete((alive, error) -> {
                if (error == null && Boolean.TRUE.equals(alive)) {
                    DEAD.remove(server);
                } else {
                    DEAD.add(server);
                }
            });
        }
    }

    public static List<String> alive(List<String> servers) {
        return servers.stream().filter(server -> !DEAD.contains(server)).toList();
    }
}
