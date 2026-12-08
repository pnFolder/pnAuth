package ru.privatenull.pnauth.config.files;

import ru.privatenull.pnauth.config.SecretResolver;
import ru.privatenull.pnauth.cluster.ClusterMode;
import java.util.regex.Pattern;
import java.util.Locale;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Файл {@code config.yml → network}: исходящий прокси и сеть из нескольких прокси. */
@ConfigComment({
    "pnAuth: сеть — исходящий прокси для ботов и сервисов, сеть из нескольких прокси.",
    "Связано: общая база для нескольких прокси — config.yml → database; боты — messengers/common.yml.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class NetworkFile {
    private static final Pattern NODE_ID_PATTERN = Pattern.compile("[A-Za-z0-9._-]{1,64}");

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
            "Свои заголовки для HTTP-прокси: слева имя заголовка, справа значение.",
            "Логин и пароль сюда не нужны — пишите их в address.",
            "Пример:",
            "headers:",
            "  Proxy-Authorization: 'Bearer ваш-токен'",
            "  X-Client-Id: 'pnauth'",
            "Пусто: {}",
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

        @ConfigComment({
            "Через сколько ник упавшего прокси освобождается для входа с другого. От 15s до 10m.",
            "Не меньше таймаута самого прокси (read-timeout в velocity.toml) плюс 15s: оборванных игроков он отключает не раньше.",
            "Если указано меньше или больше, действует допустимое значение, в консоли будет строка об этом.",
        })
        public Duration SESSION_TIMEOUT = Duration.ofSeconds(30);

        @ConfigComment({
            "Что делать с игроками этого прокси, если он не может достучаться до общей базы дольше половины срока session-timeout:",
            "KICK — выгнать сразу, раньше, чем ник освободится для другого прокси: двойного входа не будет. Игроки зайдут снова,",
            "когда связь вернётся. Если упала сама база, выгонят всех, но войти в этот момент всё равно никто не смог бы;",
            "KEEP — оставить до возврата связи: общий сбой базы никого не выбрасывает, но пока связи нет, возможен двойной вход.",
            "Когда связь вернётся, двойные входы разбираются сами в любом режиме: остаётся давний игрок.",
        })
        public LostAction ON_LOST_CONNECTION = LostAction.KICK;

        public enum LostAction {
            KEEP, KICK
        }

        @ConfigComment("Сообщать администраторам бота (messengers/common.yml → admins) о потере связи с базой и двойном входе.")
        public boolean ALERT_ADMINS = true;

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

        /** {@link #MODE} как вариант; опечатка — ошибка настроек. */
        public ClusterMode mode() {
            try {
                return ClusterMode.valueOf(MODE.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException(
                    "config.yml → network.cluster.mode: неизвестный режим '" + MODE + "'. Можно: STANDALONE, SHARED_DATABASE, REDIS, HUB.", error);
            }
        }

        /** Имя этого прокси без пробелов по краям. */
        public String nodeId() {
            return NODE_ID.trim();
        }

        /** Проверяет раздел целиком: ошибка видна при загрузке, а не при подключении. */
        public void check() {
            if (!NODE_ID_PATTERN.matcher(nodeId()).matches()) {
                throw new IllegalArgumentException("cluster.node-id has invalid characters");
            }
            if (mode() == ClusterMode.REDIS) {
                String uri = REDIS.uri();
                if (!uri.startsWith("redis://") && !uri.startsWith("rediss://")) {
                    throw new IllegalArgumentException("cluster.redis.uri must use redis:// or rediss://");
                }
                if (REDIS.stream().isBlank()) {
                    throw new IllegalArgumentException("Redis stream is required");
                }
            }
            if (mode() == ClusterMode.HUB) {
                HUB.address().check();
            }
        }
    }

    public static class Redis {
        @ConfigComment("Адрес Redis. Удалённый — через rediss:// (TLS). Можно ${ENV:PNAUTH_REDIS_URI}.")
        @ConfigSecret
        public String URI = "redis://127.0.0.1:6379";

        @ConfigComment("Имя потока событий; у разных сетей на одном Redis должно различаться.")
        public String STREAM = "pnauth:events";

        /** Адрес с подставленной переменной окружения. */
        public String uri() {
            return SecretResolver.resolve(URI);
        }

        /** Имя потока без пробелов по краям. */
        public String stream() {
            return STREAM.trim();
        }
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

        /** Куда и с чем подключаться: адрес без косой черты в конце, секрет из переменной окружения. */
        public HubAddress address() {
            long timeout = TIMEOUT == null ? 0 : TIMEOUT.toMillis();
            if (timeout < 0) {
                throw new IllegalArgumentException("config.yml → network.cluster.hub.timeout не может быть отрицательным");
            }
            return new HubAddress(URL == null ? "" : URL.replaceAll("/+$", ""), CLIENT_ID.trim(),
                SecretResolver.resolve(CLIENT_SECRET), (int) Math.min(Integer.MAX_VALUE, timeout));
        }
    }

    /** Подключение к Hub. */
    public record HubAddress(String url, String clientId, String clientSecret, int connectTimeoutMillis) {
        /** Без шифрования — только когда Hub на этой же машине. */
        public void check() {
            if (url == null || !(url.startsWith("https://")
                || url.matches("http://(127[.]0[.]0[.]1|localhost)(:[0-9]+)?(/.*)?"))) {
                throw new IllegalArgumentException("cluster.hub.url must use HTTPS");
            }
            if (clientId == null || clientId.isBlank() || clientSecret == null || clientSecret.length() < 32) {
                throw new IllegalArgumentException("Hub client-id and a client-secret of at least 32 characters are required");
            }
        }
    }
}
