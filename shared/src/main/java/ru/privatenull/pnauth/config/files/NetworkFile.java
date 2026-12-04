package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Файл {@code network.yml}: исходящий прокси и сеть из нескольких прокси. */
@ConfigComment("pnAuth: сеть — исходящий прокси для ботов и сервисов, сеть из нескольких прокси.")
public class NetworkFile {
    @ConfigComment("Исходящий прокси. Нужен, если Telegram или Discord с сервера недоступны.")
    public Proxy proxy = new Proxy();

    @ConfigComment("Несколько прокси с одной базой аккаунтов.")
    public Cluster cluster = new Cluster();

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
        public String address = "";

        @ConfigComment("Что пускать через прокси: true — через address, false — напрямую, или свой адрес только для этого сервиса.")
        public Services services = new Services();

        @ConfigComment("Сколько ждать подключения.")
        public Duration timeout = Duration.ofSeconds(10);

        @ConfigComment({
            "Свои заголовки для HTTP-прокси. Логин и пароль сюда не нужны — пишите их в address.",
            "Пример: Proxy-Authorization: 'Bearer токен'.",
        })
        public Map<String, String> headers = new LinkedHashMap<>();
    }

    public static class Services {
        @ConfigComment("Telegram-бот (в РФ с сервера обычно нужен прокси).")
        public Object telegram = true;

        @ConfigComment("Discord-бот (в РФ с сервера обычно нужен прокси).")
        public Object discord = true;

        @ConfigComment("VK-бот (напрямую быстрее).")
        public Object vk = false;

        @ConfigComment("Проверка пароля по базе утечек.")
        public Object leakCheck = true;

        @ConfigComment("pnAuth Hub (cluster.mode: HUB).")
        public Object hub = false;

        @ConfigComment("Скачивание PicoLimbo и PacketEvents с github.com.")
        public Object downloads = true;
    }

    public static class Cluster {
        @ConfigComment({
            "STANDALONE — один прокси; SHARED_DATABASE — несколько с общей SQL-базой;",
            "REDIS — общая база и события через Redis (паролей там нет); HUB — через центральный pnAuth Hub.",
        })
        public String mode = "STANDALONE";

        @ConfigComment("Имя этого прокси в сети, у каждого своё.")
        public String nodeId = "server-1";

        @ConfigComment({
            "Аккаунт может играть только через один прокси: пока он в игре, остальные его не пускают.",
            "Работает в любом режиме, если у прокси одна база (MySQL, PostgreSQL или общий файл).",
            "Упал прокси — его игроки смогут зайти через другой через полминуты.",
        })
        public boolean singleSession = true;

        @ConfigComment("Через сколько ник упавшего прокси освобождается для входа с другого. Не меньше 5s.")
        public Duration sessionTimeout = Duration.ofSeconds(30);

        @ConfigComment({
            "Сообщения бота принимает один прокси из всех. Пропал — через это время их примет другой.",
            "Не меньше 5s.",
        })
        public Duration botLease = Duration.ofSeconds(15);

        @ConfigComment("nodeId прокси, который один может принимать сообщения бота. Пусто — любой.")
        public String botNode = "";

        public Redis redis = new Redis();

        public Hub hub = new Hub();
    }

    public static class Redis {
        @ConfigComment("Адрес Redis. Удалённый — через rediss:// (TLS). Можно ${ENV:PNAUTH_REDIS_URI}.")
        @ConfigSecret
        public String uri = "redis://127.0.0.1:6379";

        public String stream = "pnauth:events";
    }

    public static class Hub {
        @ConfigComment("HTTPS-адрес Hub.")
        public String url = "https://auth.example.com";

        @ConfigComment("Имя этого прокси, зарегистрированное в Hub.")
        public String clientId = "";

        @ConfigComment("Секрет. Лучше ссылкой: ${ENV:PNAUTH_HUB_CLIENT_SECRET}.")
        @ConfigSecret
        public String clientSecret = "";

        @ConfigComment("Сколько ждать подключения.")
        public Duration timeout = Duration.ofSeconds(5);

        @ConfigComment("Как часто проверять, не изменились ли настройки в Hub. 0s — только при /pnauth reload.")
        public Duration checkEvery = Duration.ofSeconds(30);
    }
}
