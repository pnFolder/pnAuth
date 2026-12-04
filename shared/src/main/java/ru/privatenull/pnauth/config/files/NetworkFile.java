package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Файл {@code network.yml}: исходящий прокси и сеть из нескольких прокси. */
@ConfigComment({
    "pnAuth: сеть — исходящий прокси для ботов и сервисов, сеть из нескольких прокси.",
    "Связано: общая база для нескольких прокси — database.yml; боты — messengers.yml.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class NetworkFile {
    @ConfigComment("Исходящий прокси. Нужен, если Telegram или Discord с сервера недоступны.")
    public Proxy PROXY = new Proxy();

    @ConfigComment("Несколько прокси с одной базой аккаунтов.")
    public Cluster CLUSTER = new Cluster();

    public static class Proxy {
        @ConfigComment({
            "Адрес прокси. Пусто — напрямую. Примеры:",
            "  http://логин:пароль@1.2.3.4:3128    HTTP (можно без http://)",
            "  https://логин:пароль@proxy.site:443 HTTPS-прокси",
            "  socks5://логин:пароль@1.2.3.4:1080  SOCKS5 (socks5h:// — DNS через прокси)",
            "  socks4://userid@1.2.3.4:1080        SOCKS4",
            "  1.2.3.4:1080:логин:пароль           как в кабинете прокси",
            "  ${ENV:PNAUTH_PROXY}                 из переменной окружения",
            "  socks5://127.0.0.1:1080             свой клиент (Xray, Clash, ssh -D)",
        })
        @ConfigSecret
        public String ADDRESS = "";

        @ConfigComment("Что пускать через прокси: true — через address, false — напрямую, или свой адрес только для этого сервиса.")
        public Services SERVICES = new Services();

        @ConfigComment("Сколько ждать подключения.")
        public Duration TIMEOUT = Duration.ofSeconds(10);

        @ConfigComment({
            "Свои заголовки для HTTP-прокси. Логин и пароль сюда не нужны — пишите их в address.",
            "Пример: Proxy-Authorization: 'Bearer токен'.",
        })
        public Map<String, String> HEADERS = new LinkedHashMap<>();
    }

    public static class Services {
        @ConfigComment("Telegram-бот (в РФ с сервера обычно нужен прокси).")
        public Object TELEGRAM = true;

        @ConfigComment("Discord-бот (в РФ с сервера обычно нужен прокси).")
        public Object DISCORD = true;

        @ConfigComment("VK-бот (напрямую быстрее).")
        public Object VK = false;

        @ConfigComment("Проверка пароля по базе утечек.")
        public Object LEAK_CHECK = true;

        @ConfigComment("pnAuth Hub (cluster.mode: HUB).")
        public Object HUB = false;

        @ConfigComment("Скачивание PicoLimbo и PacketEvents с github.com.")
        public Object DOWNLOADS = true;
    }

    public static class Cluster {
        @ConfigComment({
            "STANDALONE — один прокси; SHARED_DATABASE — несколько с общей SQL-базой;",
            "REDIS — общая база и события через Redis (паролей там нет); HUB — через центральный pnAuth Hub.",
        })
        public String MODE = "STANDALONE";

        @ConfigComment("Имя этого прокси в сети, у каждого своё.")
        public String NODE_ID = "server-1";

        @ConfigComment({
            "Аккаунт может играть только через один прокси: пока он в игре, остальные его не пускают.",
            "Работает в любом режиме, если у прокси одна база (MySQL, PostgreSQL или общий файл).",
            "Упал прокси — его игроки смогут зайти через другой через полминуты.",
        })
        public boolean SINGLE_SESSION = true;

        @ConfigComment("Через сколько ник упавшего прокси освобождается для входа с другого. Не меньше 5s.")
        public Duration SESSION_TIMEOUT = Duration.ofSeconds(30);

        @ConfigComment({
            "Сообщения бота принимает один прокси из всех. Пропал — через это время их примет другой.",
            "Не меньше 5s.",
        })
        public Duration BOT_LEASE = Duration.ofSeconds(15);

        @ConfigComment("nodeId прокси, который один может принимать сообщения бота. Пусто — любой.")
        public String BOT_NODE = "";

        @ConfigComment("Только для mode: REDIS.")
        public Redis REDIS = new Redis();

        @ConfigComment("Только для mode: HUB.")
        public Hub HUB = new Hub();
    }

    public static class Redis {
        @ConfigComment("Адрес Redis. Удалённый — через rediss:// (TLS). Можно ${ENV:PNAUTH_REDIS_URI}.")
        @ConfigSecret
        public String URI = "redis://127.0.0.1:6379";

        @ConfigComment("Имя потока событий; у разных сетей на одном Redis должно различаться.")
        public String STREAM = "pnauth:events";
    }

    public static class Hub {
        @ConfigComment("HTTPS-адрес Hub.")
        public String URL = "https://auth.example.com";

        @ConfigComment("Имя этого прокси, зарегистрированное в Hub.")
        public String CLIENT_ID = "";

        @ConfigComment("Секрет. Лучше ссылкой: ${ENV:PNAUTH_HUB_CLIENT_SECRET}.")
        @ConfigSecret
        public String CLIENT_SECRET = "";

        @ConfigComment("Сколько ждать подключения.")
        public Duration TIMEOUT = Duration.ofSeconds(5);

        @ConfigComment("Как часто проверять, не изменились ли настройки в Hub. 0s — только при /pnauth reload.")
        public Duration CHECK_EVERY = Duration.ofSeconds(30);
    }
}
