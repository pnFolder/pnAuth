package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import java.util.List;

/** Файл {@code login-methods.yml}: вход без пароля, лицензия, 2FA, капча. */
@ConfigComment("pnAuth: способы входа — без пароля по IP, лицензия, 2FA, капча.")
public class LoginMethodsFile {
    @ConfigComment({
        "Вход без пароля, если IP тот же, что в прошлый раз.",
        "Выключено: за общим NAT и VPN один IP у многих.",
    })
    public Session session = new Session();

    @ConfigComment("Лицензия входит без пароля.")
    public Premium premium = new Premium();

    @ConfigComment("2FA: код из приложения (Google Authenticator и т.п.), команда /totp.")
    public Totp totp = new Totp();

    @ConfigComment("Капча до пароля: проверить, что зашёл человек.")
    public Captcha captcha = new Captcha();

    public static class Session {
        public boolean enabled = false;

        @ConfigComment("Сколько действует после входа.")
        public Duration lifetime = Duration.ofMinutes(60);

        @ConfigComment("IP и подсети, где всегда нужен пароль. 127.0.0.0/8 — прокси без передачи IP, там у всех один адрес.")
        public List<String> ignoreIps = List.of("127.0.0.0/8");

        @ConfigComment({
            "Ещё проверить, что это тот же клиент. Сравниваются: version — версия игры, brand — клиент (vanilla, fabric;",
            "на Bungee нет), language, view-distance, main-hand, skin-parts, address — адрес подключения (на Paper без прокси нет).",
            "Не защитит от того, кто нарочно копирует чужие настройки.",
        })
        public Client client = new Client();
    }

    public static class Client {
        public boolean enabled = true;

        public boolean version = true;

        public boolean brand = true;

        public boolean language = true;

        public boolean viewDistance = true;

        public boolean mainHand = true;

        public boolean skinParts = true;

        public boolean address = true;

        @ConfigComment("Сколько признаков может не совпасть. 0 — все должны совпасть.")
        public int allowedDifferences = 0;

        @ConfigComment("Сколько ждать настройки от клиента; не дождались — вход по паролю.")
        public Duration wait = Duration.ofSeconds(5);

        @ConfigComment("Сказать игроку, что он вошёл без пароля или почему пароль всё же нужен.")
        public boolean notifyPlayer = true;
    }

    public static class Premium {
        public boolean enabled = true;
    }

    public static class Totp {
        public boolean enabled = true;

        @ConfigComment("Сколько неверных кодов можно подряд.")
        public int maxAttempts = 3;

        @ConfigComment("На сколько после этого запретить ввод кода.")
        public Duration lockout = Duration.ofSeconds(60);

        @ConfigComment("Сколько времени на подтверждение при включении 2FA.")
        public Duration setupTime = Duration.ofMinutes(5);

        @ConfigComment("Название сервера в приложении.")
        public String issuer = "Minecraft Server";

        @ConfigComment("Сколько одноразовых запасных кодов давать.")
        public int recoveryCodes = 16;
    }

    public static class Captcha {
        public boolean enabled = false;

        @ConfigComment({
            "Виды, берётся случайный: map — картинка на карте в руке (боту труднее всего), chat — рисунок в чате.",
            "Клиентам старше 1.9 всегда в чате.",
        })
        public List<String> modes = List.of("map", "chat");

        @ConfigComment("Сколько времени на одно задание.")
        public Duration answerTime = Duration.ofSeconds(60);

        @ConfigComment("Блокировка IP за подбор. Снять: /auth unlock <ник или IP>, список: /auth unlock.")
        public Protection protection = new Protection();

        @ConfigComment("Капча на карте.")
        public MapCaptcha map = new MapCaptcha();

        @ConfigComment("Капча в чате.")
        public ChatCaptcha chat = new ChatCaptcha();
    }

    public static class Protection {
        public boolean enabled = true;

        @ConfigComment("Сколько ошибок за window — и блокировка.")
        public int maxFailures = 6;

        public Duration window = Duration.ofMinutes(10);

        @ConfigComment("Сроки блокировок по порядку; последний повторяется.")
        public List<String> blockTimes = List.of("1m", "5m", "30m", "2h");

        @ConfigComment("Через сколько без нарушений счёт блокировок забывается.")
        public Duration forgetAfter = Duration.ofHours(24);

        @ConfigComment("Сколько раз можно сменить задание или выйти без ответа, не получив ошибку.")
        public int freeRerolls = 3;

        @ConfigComment("IP, которые не блокируются никогда.")
        public List<String> ignoreIps = List.of();
    }

    public static class MapCaptcha {
        @ConfigComment("code — переписать код, math — решить пример.")
        public List<String> tasks = List.of("code", "math");

        @ConfigComment("Длина кода от и до, 3–7. Чем длиннее, тем мельче знаки.")
        public int minLength = 4;

        public int maxLength = 4;

        @ConfigComment("Знаки кода: 0-9 и ABCDEFHKLMNPRTXYZ (похожие убраны).")
        public String alphabet = "ACEFHKMNPRTXY3479";

        @ConfigComment("Искажения: rotate, wave, lines, dots, blobs, colors.")
        public List<String> effects = List.of("rotate", "wave", "lines", "dots", "blobs", "colors");

        @ConfigComment("true — каждый раз случайные (не меньше трёх), false — все сразу.")
        public boolean randomEffects = true;
    }

    public static class ChatCaptcha {
        @ConfigComment("math — решить пример, code — переписать 4 цифры, sequence — продолжить ряд.")
        public List<String> tasks = List.of("math", "code", "sequence");

        @ConfigComment("Как рисовать цифры: lines — чёрточки, dots — точки, blocks — блоки.")
        public List<String> styles = List.of("lines", "dots", "blocks");
    }
}
