package ru.privatenull.pnauth.config.files;

import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;
import ru.privatenull.pnauth.config.FieldCompare;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.security.CaptchaImage;
import ru.privatenull.pnauth.security.IpRanges;
import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import java.util.List;

/** Файл {@code папке login}: вход без пароля, лицензия, 2FA, капча. */
@ConfigComment({
    "pnAuth: способы входа — без пароля по IP, лицензия, 2FA, капча.",
    "Связано: пароль и его попытки — папке protection; подтверждение в мессенджере — messengers/common.yml.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class LoginMethodsFile {
    @ConfigComment({
        "Вход без пароля, если IP тот же, что в прошлый раз.",
        "Выключено: за общим NAT и VPN один IP у многих.",
    })
    public Session SESSION = new Session();

    @ConfigComment("Лицензия входит без пароля.")
    public Premium PREMIUM = new Premium();

    @ConfigComment("2FA: код из приложения (Google Authenticator и т.п.), команда /totp.")
    public Totp TOTP = new Totp();

    @ConfigComment("Капча до пароля: проверить, что зашёл человек.")
    public Captcha CAPTCHA = new Captcha();

    /** Приводит значения к допустимым и отклоняет то, с чем работать нельзя. */
    public void check() {
        SESSION = SESSION == null ? new Session() : SESSION;
        PREMIUM = PREMIUM == null ? new Premium() : PREMIUM;
        TOTP = TOTP == null ? new Totp() : TOTP;
        CAPTCHA = CAPTCHA == null ? new Captcha() : CAPTCHA;
        SESSION.check();
        TOTP.check();
        CAPTCHA.check();
    }

    public boolean sameAs(LoginMethodsFile other) {
        return other != null && FieldCompare.same(this, other);
    }

    private static Duration time(Duration value, String key) {
        if (value == null) {
            return Duration.ZERO;
        }
        if (value.isNegative()) {
            throw new IllegalArgumentException("папке login → " + key + " не может быть отрицательным");
        }
        return value;
    }

    private static List<String> words(List<String> values) {
        return values == null ? List.of() : values.stream().map(value -> value.trim().toLowerCase(Locale.ROOT)).distinct().toList();
    }

    private static List<String> known(String key, List<String> values, List<String> allowed) {
        List<String> result = words(values);
        if (result.isEmpty() || !allowed.containsAll(result)) {
            throw new IllegalArgumentException("папке login → captcha." + key + ": " + result + ", можно " + allowed);
        }
        return result;
    }

    public static class Session {
        public void check() {
            LIFETIME = time(LIFETIME, "session.lifetime");
            IGNORE_IPS = IGNORE_IPS == null ? List.of() : List.copyOf(IGNORE_IPS);
            CLIENT = CLIENT == null ? new Client() : CLIENT;
            CLIENT.ALLOWED_DIFFERENCES = Math.max(0, CLIENT.ALLOWED_DIFFERENCES);
            if (CLIENT.WAIT == null || CLIENT.WAIT.compareTo(Duration.ofSeconds(1)) < 0) {
                CLIENT.WAIT = Duration.ofSeconds(1);
            }
        }

        /** Можно ли восстановить сессию для входа с этого IP (не из списка ignore-ips). */
        public boolean allowedFrom(String ip) {
            return !IpRanges.matches(IGNORE_IPS, ip);
        }

        @ConfigComment("Включить вход без пароля по IP.")
        public boolean ENABLED = false;

        @ConfigComment("Игрок сам включает и выключает вход без пароля: /auth session on|off.")
        public boolean PLAYER_CHOICE = true;

        @ConfigComment("Вход без пароля у тех, кто ещё не выбирал сам. false — каждому нужно включить /auth session on.")
        public boolean DEFAULT_ON = true;

        @ConfigComment("Сколько действует после входа.")
        public Duration LIFETIME = Duration.ofMinutes(60);

        @ConfigComment({
            "IP и подсети, где всегда нужен пароль. 127.0.0.0/8 — прокси без передачи IP, там у всех один адрес.",
            "Пример:",
            "ignore-ips:",
            "  - 203.0.113.7",
            "  - 10.0.0.0/8",
            "Пусто: []",
        })
        public List<String> IGNORE_IPS = List.of("127.0.0.0/8");

        @ConfigComment({
            "Ещё проверить, что это тот же клиент. Сравниваются: version — версия игры, brand — клиент (vanilla, fabric;",
            "на Bungee нет), language, view-distance, main-hand, skin-parts, address — адрес подключения (на Paper без прокси нет).",
            "Не защитит от того, кто нарочно копирует чужие настройки.",
        })
        public Client CLIENT = new Client();
    }

    public static class Client {
        /** Какие признаки сравнивать; пусто — проверка выключена. */
        public Set<String> traits() {
            Set<String> traits = new LinkedHashSet<>();
            if (!ENABLED) {
                return traits;
            }
            if (VERSION) traits.add("version");
            if (BRAND) traits.add("brand");
            if (LANGUAGE) traits.add("language");
            if (VIEW_DISTANCE) traits.add("view-distance");
            if (MAIN_HAND) traits.add("main-hand");
            if (SKIN_PARTS) traits.add("skin-parts");
            if (ADDRESS) traits.add("address");
            return traits;
        }

        public boolean active() {
            return !traits().isEmpty();
        }

        @ConfigComment("Сравнивать клиента.")
        public boolean ENABLED = true;

        @ConfigComment("Версия игры.")
        public boolean VERSION = true;

        @ConfigComment("Название клиента: vanilla, fabric и так далее.")
        public boolean BRAND = true;

        @ConfigComment("Язык игры.")
        public boolean LANGUAGE = true;

        @ConfigComment("Дальность прорисовки.")
        public boolean VIEW_DISTANCE = true;

        @ConfigComment("Ведущая рука.")
        public boolean MAIN_HAND = true;

        @ConfigComment("Включённые слои скина.")
        public boolean SKIN_PARTS = true;

        @ConfigComment("Адрес, по которому игрок подключался.")
        public boolean ADDRESS = true;

        @ConfigComment("Сколько признаков может не совпасть. 0 — все должны совпасть.")
        public int ALLOWED_DIFFERENCES = 0;

        @ConfigComment("Сколько ждать настройки от клиента; не дождались — вход по паролю.")
        public Duration WAIT = Duration.ofSeconds(5);

        @ConfigComment("Сказать игроку, что он вошёл без пароля или почему пароль всё же нужен.")
        public boolean NOTIFY_PLAYER = true;
    }

    public static class Premium {
        @ConfigComment("Пускать лицензионные аккаунты без пароля.")
        public boolean ENABLED = true;

        @ConfigComment("Игрок сам включает командой /premium.")
        public boolean SELF_SERVICE = true;

        @ConfigComment("Включить можно только с привязанным мессенджером.")
        public boolean REQUIRE_LINK = false;

        @ConfigComment("Не вошёл с лицензией за это время — режим выключится сам, и аккаунт не потеряется.")
        public Duration FIRST_LOGIN_WITHIN = Duration.ofMinutes(10);

        @ConfigComment("Оставить прежний UUID, чтобы не пропали вещи и права. Только Velocity, BungeeCord так не умеет.")
        public boolean KEEP_UUID = true;

        @ConfigComment("Где проверяется, есть ли лицензия на ник.")
        public String PROFILE_URL = "https://api.mojang.com/users/profiles/minecraft/";
    }

    public static class Totp {
        public void check() {
            LOCKOUT = time(LOCKOUT, "totp.lockout");
            SETUP_TIME = time(SETUP_TIME, "totp.setup-time");
            OFFER = OFFER == null ? new Offer() : OFFER;
            OFFER.check();
            if (MAX_ATTEMPTS < 1 || RECOVERY_CODES < 1 || SETUP_TIME.isZero() || ISSUER == null || ISSUER.isBlank()) {
                throw new IllegalArgumentException(
                    "папке login → totp: max-attempts, recovery-codes и setup-time больше 0, issuer не пуст");
            }
        }

        @ConfigComment("Разрешить 2FA.")
        public boolean ENABLED = true;

        @ConfigComment("Сколько неверных кодов можно подряд.")
        public int MAX_ATTEMPTS = 3;

        @ConfigComment("На сколько после этого запретить ввод кода.")
        public Duration LOCKOUT = Duration.ofSeconds(60);

        @ConfigComment("Сколько времени на подтверждение при включении 2FA.")
        public Duration SETUP_TIME = Duration.ofMinutes(5);

        @ConfigComment("Название сервера в приложении.")
        public String ISSUER = "Minecraft Server";

        @ConfigComment("Сколько одноразовых запасных кодов давать.")
        public int RECOVERY_CODES = 16;

        @ConfigComment("Предложить защиту аккаунта (2FA или привязку мессенджера).")
        public Offer OFFER = new Offer();
    }

    /** Необязательный шаг регистрации: подключить защиту аккаунта, пока игрок на экране регистрации. */
    public static class Offer {
        public static final List<String> MODES = List.of("off", "register");

        public void check() {
            MODE = MODE == null ? "off" : MODE.trim().toLowerCase(Locale.ROOT);
            if (!MODES.contains(MODE)) {
                throw new IllegalArgumentException("папке login → totp.offer.mode: " + MODE + ", можно " + MODES);
            }
            WAIT = time(WAIT, "totp.offer.wait");
            if (WAIT.compareTo(Duration.ofSeconds(5)) < 0) {
                WAIT = Duration.ofSeconds(5);
            }
            LINK_WAIT = time(LINK_WAIT, "totp.offer.link-wait");
            if (LINK_WAIT.compareTo(WAIT) < 0) {
                LINK_WAIT = WAIT;
            }
            METHODS = words(METHODS);
            for (String color : List.of(BAR_COLOR, BAR_LINK_COLOR)) {
                try {
                    BossBarColor.valueOf(color.trim().toUpperCase(Locale.ROOT));
                    BossBarOverlay.valueOf(BAR_OVERLAY.trim().toUpperCase(Locale.ROOT));
                } catch (RuntimeException broken) {
                    throw new IllegalArgumentException("папке login → totp.offer: цвет или деления полосы не подходят");
                }
            }
        }

        public BossBarColor barColor(boolean linking) {
            return BossBarColor.valueOf((linking ? BAR_LINK_COLOR : BAR_COLOR).trim().toUpperCase(Locale.ROOT));
        }

        public BossBarOverlay barOverlay() {
            return BossBarOverlay.valueOf(BAR_OVERLAY.trim().toUpperCase(Locale.ROOT));
        }

        @ConfigComment("off — не предлагать, register — спросить сразу после регистрации и подержать игрока на экране регистрации.")
        public String MODE = "off";

        @ConfigComment("Сколько ждать решения игрока. Потом он идёт дальше сам (не меньше 5s).")
        public Duration WAIT = Duration.ofSeconds(60);

        @ConfigComment("Сколько ждать, если игрок уже начал подключать (нажал Telegram или /2fa). Не меньше wait. Потом идёт дальше сам.")
        public Duration LINK_WAIT = Duration.ofMinutes(5);

        @ConfigComment("Полоса над хотбаром с оставшимся временем: не уезжает вверх, как чат.")
        public boolean BOSSBAR = true;

        @ConfigComment({
            "Цвет полосы:",
            "PINK — розовый.",
            "BLUE — синий.",
            "RED — красный.",
            "GREEN — зелёный.",
            "YELLOW — жёлтый.",
            "PURPLE — фиолетовый.",
            "WHITE — белый.",
        })
        public String BAR_COLOR = "GREEN";

        @ConfigComment("Цвет полосы, когда игрок уже подключает защиту.")
        public String BAR_LINK_COLOR = "YELLOW";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String BAR_OVERLAY = "PROGRESS";

        @ConfigComment({
            "Что предлагать (только то, что включено на сервере):",
            "telegram — привязать Telegram.",
            "discord — привязать Discord.",
            "vk — привязать VK.",
            "totp — код из приложения.",
        })
        public List<String> METHODS = List.of("telegram", "discord", "vk", "totp");
    }

    public static class Captcha {
        public static final List<String> ALL_MODES = List.of("map", "chat");

        public void check() {
            ANSWER_TIME = time(ANSWER_TIME, "captcha.answer-time");
            if (ANSWER_TIME.isZero()) {
                throw new IllegalArgumentException("папке login → captcha.answer-time должен быть больше 0");
            }
            MODES = known("modes", MODES, ALL_MODES);
            NOTICE = words(NOTICE);
            if (!List.of("screen", "chat").containsAll(NOTICE)) {
                throw new IllegalArgumentException("папке login → captcha.notice: " + NOTICE + ", можно screen, chat");
            }
            NOTICE_WRONG_TIME = time(NOTICE_WRONG_TIME, "captcha.notice-wrong-time");
            NOTICE_NEW_TIME = time(NOTICE_NEW_TIME, "captcha.notice-new-time");
            NOTICE_FADE_IN = time(NOTICE_FADE_IN, "captcha.notice-fade-in");
            NOTICE_FADE_OUT = time(NOTICE_FADE_OUT, "captcha.notice-fade-out");
            TITLE_TIME = time(TITLE_TIME, "captcha.title-time");
            TITLE_FADE_IN = time(TITLE_FADE_IN, "captcha.title-fade-in");
            TITLE_FADE_OUT = time(TITLE_FADE_OUT, "captcha.title-fade-out");
            MAP_REFRESH = time(MAP_REFRESH, "captcha.map-refresh");
            PROTECTION = PROTECTION == null ? new Protection() : PROTECTION;
            MAP = MAP == null ? new MapCaptcha() : MAP;
            CHAT = CHAT == null ? new ChatCaptcha() : CHAT;
            PROTECTION.check();
            MAP.check();
            CHAT.check();
        }

        @ConfigComment("Показывать капчу.")
        public boolean ENABLED = false;

        @ConfigComment({
            "Виды, берётся случайный: map — картинка на карте в руке (боту труднее всего), chat — рисунок в чате.",
            "Только map — всё на карте; чат тогда запасной: он включается сам, если карту показать не вышло",
            "(клиентам старше 1.9, нет окна карты). Оба вида — случайно то одно, то другое.",
        })
        public List<String> MODES = List.of("map");

        @ConfigComment("Сколько времени на одно задание.")
        public Duration ANSWER_TIME = Duration.ofSeconds(60);

        @ConfigComment("Как сообщать «неверно» и «новое задание»: screen — надпись на экране, chat — строка в чате. Пусто — никак.")
        public List<String> NOTICE = List.of("screen", "chat");

        @ConfigComment("Сколько висит «Неверный ответ»: надпись на экране и красный заголовок карточки (500ms, 1s, 2s).")
        public Duration NOTICE_WRONG_TIME = Duration.ofMillis(900);

        @ConfigComment("Сколько висит «Новое задание» после кнопки «Другое задание». Можно короче, чем для ошибки.")
        public Duration NOTICE_NEW_TIME = Duration.ofMillis(700);

        @ConfigComment("За сколько надпись «Неверный ответ» и «Новое задание» проявляется. 0 — сразу.")
        public Duration NOTICE_FADE_IN = Duration.ofMillis(100);

        @ConfigComment("За сколько эта надпись гаснет.")
        public Duration NOTICE_FADE_OUT = Duration.ofMillis(250);

        @ConfigComment("Сколько висит крупная надпись «Проверка» при каждом новом задании.")
        public Duration TITLE_TIME = Duration.ofSeconds(3);

        @ConfigComment("За сколько надпись «Проверка» проявляется.")
        public Duration TITLE_FADE_IN = Duration.ofMillis(200);

        @ConfigComment("За сколько надпись «Проверка» гаснет.")
        public Duration TITLE_FADE_OUT = Duration.ofMillis(400);

        @ConfigComment("Через сколько карта показывается второй раз: лимбо может прислать свой инвентарь позже нас и убрать её.")
        public Duration MAP_REFRESH = Duration.ofSeconds(1);

        @ConfigComment("Блокировка IP за подбор. Снять: /auth unlock <ник или IP>, список: /auth unlock.")
        public Protection PROTECTION = new Protection();

        @ConfigComment("Капча на карте.")
        public MapCaptcha MAP = new MapCaptcha();

        @ConfigComment("Капча в чате.")
        public ChatCaptcha CHAT = new ChatCaptcha();
    }

    public static class Protection {
        public void check() {
            BLOCK_TIMES = BLOCK_TIMES == null ? List.of() : List.copyOf(BLOCK_TIMES);
            IGNORE_IPS = IGNORE_IPS == null ? List.of() : List.copyOf(IGNORE_IPS);
            WINDOW = time(WINDOW, "captcha.protection.window");
            FORGET_AFTER = time(FORGET_AFTER, "captcha.protection.forget-after");
            if (MAX_FAILURES < 1 || FREE_REROLLS < 0 || BLOCK_TIMES.isEmpty() || WINDOW.isZero()
                || blockTimes().stream().anyMatch(block -> block.isNegative() || block.isZero())) {
                throw new IllegalArgumentException("папке login → captcha.protection: неверные значения");
            }
        }

        public List<Duration> blockTimes() {
            return BLOCK_TIMES.stream().map(value -> {
                try {
                    return AuthConfig.parseDuration(value);
                } catch (RuntimeException error) {
                    throw new IllegalArgumentException("папке login → captcha.protection.block-times: не понял время '"
                        + value + "'. Пишите так: 30s, 5m, 2h.", error);
                }
            }).toList();
        }

        @ConfigComment("Блокировать за ошибки в капче.")
        public boolean ENABLED = true;

        @ConfigComment("Сколько ошибок за window — и блокировка.")
        public int MAX_FAILURES = 6;

        @ConfigComment("За какое время считаются ошибки.")
        public Duration WINDOW = Duration.ofMinutes(10);

        @ConfigComment("Сроки блокировок по порядку; последний повторяется.")
        public List<String> BLOCK_TIMES = List.of("1m", "5m", "30m", "2h");

        @ConfigComment("Через сколько без нарушений счёт блокировок забывается.")
        public Duration FORGET_AFTER = Duration.ofHours(24);

        @ConfigComment("Сколько раз можно сменить задание или выйти без ответа, не получив ошибку.")
        public int FREE_REROLLS = 3;

        @ConfigComment({
            "IP, которые не блокируются никогда.",
            "Пример:",
            "ignore-ips:",
            "  - 203.0.113.7",
            "  - 10.0.0.0/8",
            "Пусто: []",
        })
        public List<String> IGNORE_IPS = List.of();
    }

    public static class MapCaptcha {
        public static final List<String> ALL_TASKS = List.of("code", "math", "sequence", "largest", "smallest", "reverse",
            "digit_sum", "double");

        public void check() {
            TASKS = known("map.tasks", TASKS, ALL_TASKS);
            EFFECTS = words(EFFECTS);
            ALPHABET = ALPHABET == null ? "" : ALPHABET.trim().toUpperCase(Locale.ROOT);
            if (!CaptchaImage.EFFECTS.containsAll(EFFECTS)) {
                throw new IllegalArgumentException("папке login → captcha.map.effects: " + EFFECTS
                    + ", можно " + CaptchaImage.EFFECTS);
            }
            if (MIN_LENGTH < 3 || MAX_LENGTH > 7 || MIN_LENGTH > MAX_LENGTH) {
                throw new IllegalArgumentException("папке login → captcha.map: длина от 3 до 7");
            }
            if (ALPHABET.chars().distinct().count() < 6
                || !ALPHABET.chars().allMatch(symbol -> Character.isLetterOrDigit(symbol) && CaptchaImage.supports((char) symbol))) {
                throw new IllegalArgumentException(
                    "папке login → captcha.map.alphabet: минимум 6 разных знаков из 0-9 и ABCDEFHKLMNPRTXYZ");
            }
        }

        @ConfigComment("code — код, math — пример, sequence — ряд, largest/smallest — макс/мин, reverse — наоборот, digit_sum — сумма цифр, double — ×2")
        public List<String> TASKS = List.of("code", "math", "sequence", "largest", "smallest", "reverse",
            "digit_sum", "double");

        @ConfigComment("Длина кода от и до, 3–7. Чем длиннее, тем мельче знаки.")
        public int MIN_LENGTH = 4;

        @ConfigComment("Самый длинный код.")
        public int MAX_LENGTH = 4;

        @ConfigComment("Знаки кода: 0-9 и ABCDEFHKLMNPRTXYZ (похожие убраны).")
        public String ALPHABET = "ACEFHKMNPRTXY3479";

        @ConfigComment("Искажения: rotate, wave, lines, dots, blobs, colors.")
        public List<String> EFFECTS = List.of("rotate", "wave", "lines", "dots", "blobs", "colors");

        @ConfigComment("true — каждый раз случайные (не меньше трёх), false — все сразу.")
        public boolean RANDOM_EFFECTS = true;
    }

    public static class ChatCaptcha {
        public static final List<String> ALL_TASKS = List.of("math", "code", "sequence");
        public static final List<String> ALL_STYLES = List.of("lines", "dots", "blocks");

        public void check() {
            // Убранные виды, если остались в файле, пропускаются.
            TASKS = known("chat.tasks", without(TASKS, "largest|smallest", ALL_TASKS), ALL_TASKS);
            STYLES = known("chat.styles", without(STYLES, "slant|round|hologram", ALL_STYLES), ALL_STYLES);
        }

        private static List<String> without(List<String> values, String removed, List<String> fallback) {
            if (values == null) {
                return null;
            }
            List<String> left = values.stream().filter(value -> !value.trim().toLowerCase(Locale.ROOT).matches(removed)).toList();
            return left.isEmpty() ? fallback : left;
        }

        @ConfigComment("math — решить пример, code — переписать 4 цифры, sequence — продолжить ряд.")
        public List<String> TASKS = List.of("math", "code", "sequence");

        @ConfigComment("Как рисовать цифры: lines — чёрточки, dots — точки, blocks — блоки.")
        public List<String> STYLES = List.of("lines", "dots", "blocks");
    }
}
