package ru.privatenull.pnauth.config.files;

import java.time.Duration;
import ru.privatenull.pnauth.routing.ServerBalancerMode;
import ru.privatenull.pnauth.config.settings.ServerTargetType;
import java.util.Comparator;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.Locale;
import java.util.HashSet;
import java.util.ArrayList;
import java.io.IOException;
import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Файл {@code config.yml → servers}: куда игрок попадает до входа и после. */
@ConfigComment({
    "pnAuth: серверы.",
    "auth — где игрок входит, backend — куда идёт после входа. online — сколько игроков вмещает сервер.",
    "Связано: встроенный сервер входа — config.yml → limbo (server-name).",
    "Изменили файл — выполните /auth reload.",
})
public class ServersFile {
    @ConfigComment("Серверы входа. Имя из config.yml → limbo (server-name) — встроенный Limbo.")
    public List<Target> AUTH = List.of(new Target("auth", 100));

    @ConfigComment("Серверы после входа.")
    public List<Target> BACKEND = List.of(new Target("hub", 200));

    @ConfigComment({
        "Как выбрать сервер из списка. Типы:",
        "LEAST_PLAYERS — где меньше всего игроков.",
        "LOWEST_LOAD_PERCENT — где меньше занято в процентах от online.",
        "FIRST_AVAILABLE — первый по списку, который есть на прокси (online не учитывает).",
        "ROUND_ROBIN — по очереди.",
        "RANDOM — случайный.",
        "FILLING — заполняет первый до online, потом следующий; заполнены все — последний.",
    })
    public String BALANCER = "LEAST_PLAYERS";

    @ConfigComment({
        "Сколько держать на сервере входа игрока, который вошёл сам (сессия или лицензия).",
        "0s — сразу на игровой сервер. Меньше секунды считается за секунду. На Paper без прокси не действует.",
    })
    public Duration INSTANT_LOGIN_DELAY = Duration.ZERO;

    @ConfigComment("Не выпускать с серверов входа, пока игрок не вошёл.")
    public boolean REQUIRE_AUTH_BEFORE_SERVER = true;

    @ConfigComment({
        "Что видит игрок, если сервер после входа его не пустил:",
        "SERVER — сообщение самого сервера (бан, белый список, версия); нет сообщения — своё по причине.",
        "PNAUTH — всегда свои карточки: клиент старее или новее, сервер заполнен, выключен, отказал (access.backend-* в texts/).",
    })
    public String REFUSAL_MESSAGE = "SERVER";

    @ConfigComment({
        "Свой сервер после входа для домена, по которому зашёл игрок. Пример:",
        "forced-hosts:",
        "  survival.example.com: survival",
        "  mini.example.com: minigames",
        "Слева домен без порта, целиком, регистр не важен; можно маску: *.example.com. Точное имя важнее маски, длинная маска важнее короткой.",
        "Справа один сервер, как он назван в настройках прокси. Он заменяет весь список backend, balancer не нужен.",
        "Домена нет в списке — сервер выбирается из backend. Вход всё равно идёт через auth.",
        "Это не [forced-hosts] из velocity.toml: тот список прокси, после входа pnAuth смотрит сюда.",
        "Пусто: {}",
    })
    public Map<String, String> FORCED_HOSTS = new LinkedHashMap<>();

    @ConfigComment({
        "Свой сервер входа для домена. Сервер справа должен быть и в списке auth. Пример:",
        "auth-forced-hosts:",
        "  ru.example.com: auth-ru",
    })
    public Map<String, String> AUTH_FORCED_HOSTS = new LinkedHashMap<>();

    @ConfigComment("Как часто проверять, отвечают ли серверы: не отвечающие не выбираются. 0s — не проверять.")
    public Duration HEALTH_CHECK_EVERY = Duration.ofSeconds(10);

    @ConfigComment("Если не отвечает ни один: true — всё равно отправить, false — отказать игроку.")
    public boolean SEND_TO_DEAD_IF_NO_CHOICE = true;

    /** Проверяет файл целиком вместе с настройками встроенного Limbo. */
    public void check(LimboFile limbo) throws IOException {
        Set<String> auth = names(AUTH, "config.yml → servers.auth", true, true, limbo);
        for (String name : names(BACKEND, "config.yml → servers.backend", false, false, limbo)) {
            if (auth.contains(name)) {
                throw new IOException("Сервер '" + name + "' указан и в auth, и в backend (config.yml → servers). Оставьте его только в одном списке.");
            }
        }
        Map<String, Integer> limits = new LinkedHashMap<>();
        for (Target target : targets()) {
            Integer existing = limits.putIfAbsent(target.SERVER.trim(), target.ONLINE);
            if (existing != null && existing != target.ONLINE) {
                throw new IOException("Для сервера '" + target.SERVER.trim() + "' заданы разные online (" + existing + " и "
                    + target.ONLINE + "). Укажите одно значение.");
            }
        }
        forcedHosts().forEach((host, server) -> {
            if (host.isBlank() || server == null || server.isBlank()) {
                throw new IllegalArgumentException("servers.forced-hosts must not contain blank hostnames or server names");
            }
        });
        for (String server : authForcedHosts().values()) {
            if (!isAuthServer(server)) {
                throw new IOException("config.yml → servers.auth-forced-hosts: сервера '" + server + "' нет в списке auth.");
            }
        }
        balancer();
    }

    /** Значение для домена игрока: точное имя, иначе самая длинная подходящая маска со {@code *}; или {@code null}. */
    public static String forHost(Map<String, String> hosts, String host) {
        if (host == null) {
            return null;
        }
        String name = host.toLowerCase(Locale.ROOT);
        String exact = hosts.get(name);
        if (exact != null) {
            return exact;
        }
        return hosts.entrySet().stream()
            .filter(entry -> entry.getKey().indexOf('*') >= 0)
            .filter(entry -> name.matches(Pattern.quote(entry.getKey()).replace("*", "\\E.*\\Q")))
            .max(Comparator.comparingInt(entry -> entry.getKey().length()))
            .map(Map.Entry::getValue)
            .orElse(null);
    }

    /** {@link #AUTH_FORCED_HOSTS} с доменами в нижнем регистре. */
    public Map<String, String> authForcedHosts() {
        Map<String, String> result = new LinkedHashMap<>();
        if (AUTH_FORCED_HOSTS != null) {
            AUTH_FORCED_HOSTS.forEach((host, server) -> result.put(host.toLowerCase(Locale.ROOT), server));
        }
        return result;
    }

    /** Имена серверов входа по порядку. */
    public List<String> authServers() {
        return AUTH.stream().map(target -> target.SERVER.trim()).toList();
    }

    /** Имена серверов после входа; пусто — после входа никуда не переносить. */
    public List<String> backendServers() {
        return BACKEND == null ? List.of() : BACKEND.stream().map(target -> target.SERVER.trim()).toList();
    }

    public boolean isAuthServer(String name) {
        return name != null && authServers().stream().anyMatch(server -> server.equalsIgnoreCase(name));
    }

    public boolean isBackendServer(String name) {
        return name != null && backendServers().stream().anyMatch(server -> server.equalsIgnoreCase(name));
    }

    /** Встроенный Limbo или обычный сервер. Limbo бывает только среди серверов входа. */
    public ServerTargetType serverType(String name, LimboFile limbo) {
        return isAuthServer(name) && isLimboName(name, limbo) ? ServerTargetType.LIMBO : ServerTargetType.SERVER;
    }

    /** Имя основного или дополнительного встроенного Limbo, который включён. */
    private static boolean isLimboName(String name, LimboFile limbo) {
        return name != null && limbo.enabledServers().keySet().stream().anyMatch(name::equalsIgnoreCase);
    }

    /** {@link #FORCED_HOSTS} с доменами в нижнем регистре. */
    public Map<String, String> forcedHosts() {
        Map<String, String> result = new LinkedHashMap<>();
        if (FORCED_HOSTS != null) {
            FORCED_HOSTS.forEach((host, server) -> result.put(host.toLowerCase(Locale.ROOT), server));
        }
        return result;
    }

    /** {@link #BALANCER} как вариант; опечатка — ошибка настроек. */
    public ServerBalancerMode balancer() {
        if (BALANCER == null) {
            return ServerBalancerMode.LEAST_PLAYERS;
        }
        try {
            return ServerBalancerMode.valueOf(BALANCER.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Недопустимое значение '" + BALANCER
                + "' в настройках pnAuth. Проверьте допустимые варианты в комментарии.", error);
        }
    }

    /** Сколько игроков вмещает каждый сервер. */
    public Map<String, Integer> limits() {
        Map<String, Integer> result = new LinkedHashMap<>();
        targets().forEach(target -> result.put(target.SERVER.trim(), target.ONLINE));
        return result;
    }

    /** Предел для сервера без своей записи: самый большой из заданных. */
    public int defaultLimit() {
        return targets().stream().mapToInt(target -> target.ONLINE).max().orElse(100);
    }

    /** {@code true} — вместо сообщения сервера всегда свои карточки ({@link #REFUSAL_MESSAGE}). */
    public boolean ownRefusal() {
        return "PNAUTH".equalsIgnoreCase(String.valueOf(REFUSAL_MESSAGE).trim());
    }

    private List<Target> targets() {
        List<Target> all = new ArrayList<>(AUTH);
        if (BACKEND != null) {
            all.addAll(BACKEND);
        }
        return all;
    }

    private static Set<String> names(
        List<Target> source,
        String path,
        boolean required,
        boolean allowLimbo,
        LimboFile limbo
    ) throws IOException {
        List<Target> values = source != null ? source : List.of();
        if (required && values.isEmpty()) {
            throw new IOException(
                "Раздел " + path + " должен содержать хотя бы один сервер. "
                    + "Добавьте хотя бы одну запись (- server: auth, online: 100)."
            );
        }
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < values.size(); index++) {
            Target target = values.get(index);
            String name = target.SERVER.trim();
            if (name.isEmpty()) {
                throw new IOException(
                    "Поле " + path + " [" + (index + 1) + "] server не может быть пустым. "
                        + "Укажите имя сервера или маршрута."
                );
            }
            if (target.ONLINE < 1) {
                throw new IOException(
                    "Поле " + path + " [" + (index + 1) + "] online для сервера '" + name + "' равен " + target.ONLINE + ". "
                        + "Укажите значение больше 0."
                );
            }
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException(
                    "Раздел " + path + " содержит дубликат сервера '" + name + "'. "
                        + "Удалите повторяющуюся запись."
                );
            }

            if (!allowLimbo && isLimboName(name, limbo)) {
                throw new IOException(
                    "Сервер '" + name + "' в " + path + " совпадает с именем Limbo (config.yml → limbo). "
                        + "Переименуйте сервер или Limbo."
                );
            }

        }
        return seen;
    }

    public static class Target {
        @ConfigComment("Имя сервера, как в настройках прокси.")
        public String SERVER = "";

        @ConfigComment("Сколько игроков вмещает сервер.")
        public int ONLINE = 100;

        public Target() {
        }

        public Target(String server, int online) {
            this.SERVER = server;
            this.ONLINE = online;
        }
    }
}
