package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PnAuthYamlConfig {

    @ConfigComment("Версия схемы pnAuth. Старые маршруты мигрирует pnLibrary с резервной копией файла.")
    public int configVersion = AuthConfig.CURRENT_SCHEMA_VERSION;

    @ConfigComment({
        "Язык сообщений, создаваемых для игроков.",
        "Поддерживаемые значения: ru, en.",
    })
    public String locale = "ru";

    public Messages messages = new Messages();

    public Database database = new Database();

    public Servers servers = new Servers();

    public Security security = new Security();

    public Validation validation = new Validation();

    public Access access = new Access();

    public Limits limits = new Limits();

    public Features features = new Features();

    public Ui ui = new Ui();

    public Limbo limbo = new Limbo();

    public Paper paper = new Paper();

    public ExternalVerification externalVerification = new ExternalVerification();

    public Cluster cluster = new Cluster();

    public static class Messages {
        @ConfigComment({
            "Формат сообщений: LEGACY, MINI_MESSAGE, JSON или PLAIN.",
            "Он применяется к встроенному переводу и файлу messages_<locale>.yml.",
            "MINI_MESSAGE поддерживает стандартные теги и действия pnAuth, например <auth:open_dialog>...</auth>.",
        })
        public MessageFormat format = MessageFormat.MINI_MESSAGE;
    }

    public static class Database {
        @ConfigComment({
            "Тип хранилища: SQLITE, H2, MYSQL, MARIADB, POSTGRESQL или JDBC.",
            "Для сети серверов используйте MYSQL, MARIADB или POSTGRESQL.",
        })
        public String type = "SQLITE";

        @ConfigComment("Имя файла локальной SQLite/H2-базы относительно папки pnAuth.")
        public String file = "auth.db";

        @ConfigComment("Полный JDBC URL. Если заполнен, имеет приоритет над готовыми настройками ниже.")
        public String url = "";

        @ConfigComment("Пользователь для JDBC URL; для SQLite обычно оставляется пустым.")
        public String username = "";

        @ConfigComment("Пароль для JDBC URL. Не публикуйте конфигурацию с этим значением.")
        @ConfigSecret
        public String password = "";

        public Connection mysql = new Connection(3306);

        public Connection postgresql = new Connection(5432);
    }

    public static class Connection {
        @ConfigComment("Порт SQL-сервера.")
        public int port = 3306;

        @ConfigComment("Адрес SQL-сервера.")
        public String host = "127.0.0.1";

        @ConfigComment("Имя базы данных.")
        public String database = "minecraft_auth";

        @ConfigComment("Пользователь SQL-базы.")
        public String username = "";

        @ConfigComment("Пароль пользователя SQL-базы.")
        @ConfigSecret
        public String password = "";

        @ConfigComment("Включает и проверяет TLS для удалённой SQL-базы. Отключайте только для локальной доверенной базы.")
        public boolean useSsl = true;

        @ConfigComment("Часовой пояс SQL-сервера.")
        public String serverTimezone = "UTC";

        public Connection() {
        }

        public Connection(int port) {
            this.port = port;
        }
    }

    public static class ServerTarget {
        @ConfigComment("Имя сервера из конфигурации прокси или имя встроенного Limbo из limbo.server-name.")
        public String server = "";

        @ConfigComment("Максимальный online этого сервера для режимов FILLING/LOWEST_LOAD_PERCENT.")
        public int online = 100;

        public ServerTarget() {
        }

        public ServerTarget(String server) {
            this.server = server;
        }

        public ServerTarget(String server, int online) {
            this.server = server;
            this.online = online;
        }
    }

    public static class Servers {
        @ConfigComment({
            "Серверы авторизации. Если имя совпадает с включённым limbo.server-name, pnAuth использует встроенный Limbo автоматически.",
            "Пример: {server: auth, online: 100}.",
        })
        public List<ServerTarget> auth = List.of(new ServerTarget("auth", 100));

        @ConfigComment({
            "Маршруты после успешной авторизации. Роль BACKEND задаётся этой секцией.",
            "Пример: {server: lobby, online: 200}.",
        })
        public List<ServerTarget> backend = List.of(new ServerTarget("hub", 200));

        @ConfigComment({
            "Режим балансировки: LEAST_PLAYERS, LOWEST_LOAD_PERCENT, FIRST_AVAILABLE, ROUND_ROBIN, RANDOM или FILLING.",
            "Поле online у каждого сервера используется режимами FILLING и LOWEST_LOAD_PERCENT.",
        })
        public String balancerMode = "LEAST_PLAYERS";

        @ConfigComment("Запрещает переход с auth-серверов до авторизации. Рекомендуется для публичной сети.")
        public boolean requireAuthBeforeServer = true;

        @ConfigComment("Соответствие домена входа и конечного backend-сервера.")
        public Map<String, String> forcedHosts = new LinkedHashMap<>();
    }

    public static class Security {
        public Password password = new Password();

        public Login login = new Login();

        public Hashing hashing = new Hashing();

        public static class Password {
            @ConfigComment("Минимальная и максимальная длина пароля включительно.")
            public int minLength = 8;

            @ConfigComment("Максимальная допустимая длина пароля.")
            public int maxLength = 64;

            @ConfigComment("Требует повторить пароль при регистрации для защиты от опечатки.")
            public boolean repeatOnRegister = true;
        }

        public static class Login {
            @ConfigComment("Число неверных попыток до временной блокировки.")
            public int maxAttempts = 5;

            @ConfigComment("Продолжительность блокировки после превышения попыток, в секундах.")
            public int lockoutSeconds = 60;

            @ConfigComment("Включает временный IP-бан после серии неверных паролей.")
            public boolean banOnFailedLogin = true;

            @ConfigComment("Продолжительность временного IP-бана, в секундах.")
            public int banSeconds = 60;
        }

        public static class Hashing {
            @ConfigComment({
                "Алгоритм хеширования: PBKDF2, BCRYPT или ARGON2.",
                "PBKDF2 — безопасный и наиболее совместимый вариант по умолчанию.",
            })
            public String algorithm = "PBKDF2";

            @ConfigComment("Число итераций PBKDF2-HMAC-SHA256; безопасное значение по умолчанию — 600000.")
            public int pbkdf2Iterations = 600_000;

            @ConfigComment("Стоимость BCRYPT. Чем больше значение, тем медленнее перебор и вход.")
            public int bcryptCost = 12;

            @ConfigComment("Число проходов ARGON2.")
            public int argon2Iterations = 2;

            @ConfigComment("Память ARGON2 на одну проверку пароля, в KiB.")
            public int argon2MemoryKb = 65_536;

            @ConfigComment("Число параллельных потоков ARGON2.")
            public int argon2Parallelism = 1;
        }
    }

    public static class Validation {
        @ConfigComment("Регулярное выражение для проверки ника Minecraft.")
        public String usernamePattern = "^[A-Za-z0-9_]{3,16}$";
    }

    public static class Access {
        @ConfigComment("Блокирует чат прокси до авторизации.")
        public boolean blockChat = true;

        @ConfigComment("Команды, разрешённые до авторизации; указываются без начального слеша.")
        public List<String> unauthenticatedCommands = List.of(
            "auth", "pnauth", "register", "reg", "login", "l", "logout",
            "changepassword", "changepass", "totp", "2fa", "status"
        );
    }

    public static class Limits {
        @ConfigComment("Максимум одновременно подключённых аккаунтов с одного IP-адреса.")
        public int maxOnlineAccountsPerIp = 10;

        @ConfigComment("Максимум зарегистрированных аккаунтов с одного IP-адреса.")
        public int maxRegisteredAccountsPerIp = 10;

        @ConfigComment("IP-адреса, для которых лимиты аккаунтов не применяются.")
        public List<String> excludedIps = List.of("127.0.0.1");
    }

    public static class Features {
        public Premium premium = new Premium();

        public Session session = new Session();

        public Totp totp = new Totp();

        public Captcha captcha = new Captcha();

        public static class Premium {
            @ConfigComment("Разрешает доверенный автоматический вход для premium-аккаунтов.")
            public boolean enabled = true;
        }

        public static class Session {
            @ConfigComment({
                "Восстанавливает сессию без пароля при совпадении IP с прошлым входом.",
                "По умолчанию выключено: общий NAT и VPN делают доверие только по IP небезопасным.",
            })
            public boolean restoreOnSameIp = false;

            @ConfigComment("Срок действия восстановленной сессии после успешной авторизации, в минутах.")
            public int lifetimeMinutes = 60;

            @ConfigComment("Через сколько секунд отключить игрока, если он не авторизовался.")
            public int timeoutSeconds = 60;

            @ConfigComment({
                "Интервал напоминаний об авторизации в секундах.",
                "Первое напоминание приходит через этот интервал; 0 отключает напоминания.",
            })
            public int reminderSeconds = 10;
        }

        public static class Totp {
            @ConfigComment("Включает двухфакторную авторизацию TOTP и команды /totp.")
            public boolean enabled = true;

            @ConfigComment("Число неверных TOTP-кодов до блокировки.")
            public int maxAttempts = 3;

            @ConfigComment("Продолжительность блокировки TOTP после превышения попыток, в секундах.")
            public int lockoutSeconds = 60;

            @ConfigComment("Сколько секунд даётся на подтверждение новой настройки 2FA.")
            public int setupLifetimeSeconds = 300;

            @ConfigComment("Название сервера в приложении-аутентификаторе.")
            public String issuer = "Minecraft Server";

            @ConfigComment("Сколько одноразовых резервных кодов создавать игроку.")
            public int recoveryCodes = 16;
        }

        public static class Captcha {
            @ConfigComment("Требует одноразовую кликабельную проверку перед показом формы пароля.")
            public boolean enabled = false;

            @ConfigComment("Срок действия captcha-проверки, в секундах.")
            public int lifetimeSeconds = 30;

            @ConfigComment("Число неверных кликов до создания новой captcha.")
            public int maxAttempts = 3;
        }
    }

    public static class Ui {
        public Dialogs dialogs = new Dialogs();

        public ProcessingTitle processingTitle = new ProcessingTitle();

        @ConfigComment("Включает обычные title-подсказки авторизации.")
        public boolean title = false;

        @ConfigComment("Включает подсказки авторизации в actionbar.")
        public boolean actionbar = false;

        public static class Dialogs {
            @ConfigComment("Включает нативные диалоговые окна новых клиентов Minecraft.")
            public boolean enabled = true;

            @ConfigComment("Разрешает команды как запасной способ входа, если диалоги недоступны.")
            public boolean fallbackToCommands = true;

            @ConfigComment("Разрешает игроку самостоятельно отключить диалоги.")
            public boolean allowPlayerPreference = true;

            @ConfigComment("Минимальный protocol ID клиента, которому можно отправлять native dialog.")
            public int minClientProtocol = 771;

            @ConfigComment({
                "Что делать после неверного пароля:",
                "true — сразу снова открыть форму с ошибкой; false — отправить единое интерактивное сообщение dialog.error.",
            })
            public boolean reopenOnFailure = false;
        }

        public static class ProcessingTitle {
            @ConfigComment("Показывает анимированный title только во время фактической обработки пароля.")
            public boolean enabled = true;

            public Animation animation = new Animation();

            public Timings timings = new Timings();

            public static class Animation {
                @ConfigComment("Тип анимации: NONE, GRADIENT или FRAMES.")
                public String type = "GRADIENT";

                @ConfigComment("Цвета градиента в формате #RRGGBB; можно указать два и более цвета.")
                public List<String> colors = List.of(
                    "#7c3aed",
                    "#a855f7",
                    "#6366f1",
                    "#38bdf8",
                    "#7c3aed"
                );

                @ConfigComment("Количество кадров в одном бесшовном цикле градиента.")
                public int frameCount = 48;

                @ConfigComment({
                    "Пользовательские кадры для типа FRAMES; каждый элемент — отдельный MiniMessage-текст.",
                    "Плейсхолдер {text} подставляет локализованное сообщение title.processing.",
                })
                public List<String> frames = List.of(
                    "<gradient:#d8b4fe:#f0abfc><bold>{text}</bold></gradient>",
                    "<gradient:#f0abfc:#c4b5fd><bold>{text}</bold></gradient>",
                    "<gradient:#c4b5fd:#d8b4fe><bold>{text}</bold></gradient>"
                );
            }

            public static class Timings {
                @ConfigComment("Пауза между кадрами анимации, в игровых тиках; 20 тиков = 1 секунда.")
                public int frameIntervalTicks = 2;

                @ConfigComment("Минимальное время показа индикатора; завершение авторизации при этом не задерживается.")
                public int minimumDisplayMillis = 2500;

                @ConfigComment("Время появления title с результатом, в миллисекундах.")
                public int resultFadeInMillis = 0;

                @ConfigComment("Сколько держать результат успеха или ошибки перед исчезновением.")
                public int resultDisplayMillis = 1000;

                @ConfigComment("Время исчезновения title с результатом, в миллисекундах.")
                public int resultFadeOutMillis = 500;

                @ConfigComment("Время появления обычного title, в миллисекундах.")
                public int fadeInMillis = 0;

                @ConfigComment("Время показа обычного title, в миллисекундах.")
                public int stayMillis = 5000;

                @ConfigComment("Время исчезновения обычного title, в миллисекундах.")
                public int fadeOutMillis = 0;
            }
        }
    }

    public static class Limbo {
        @ConfigComment({
            "Провайдер встроенного limbo-сервера.",
            "Встроенный провайдер: pico.",
        })
        public String provider = "pico";

        @ConfigComment("Запускает встроенный limbo-сервер вместе с pnAuth.")
        public boolean enabled = false;

        @ConfigComment({
            "Имя маршрута встроенного limbo в конфигурации прокси.",
            "Чтобы использовать Limbo для авторизации, добавьте это имя в servers.auth; обычные auth-серверы также поддерживаются.",
        })
        public String serverName = "auth";

        @ConfigComment("Адрес, на котором встроенный limbo принимает подключения.")
        public String host = "127.0.0.1";

        @ConfigComment("Порт встроенного limbo-сервера.")
        public int port = 25_566;

        @ConfigComment("Автоматически скачивает совместимую библиотеку PicoLimbo при отсутствии.")
        public boolean autoDownload = true;

        @ConfigComment("Базовый URL загрузки PicoLimbo. Изменяйте только при использовании доверенного зеркала.")
        public String downloadBaseUrl = LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL;

        @ConfigComment("SHA-256 ожидаемого файла PicoLimbo; защищает от подмены загрузки.")
        public String downloadSha256 = LimboSettings.OFFICIAL_DOWNLOAD_SHA256;
    }

    public static class Paper {
        @ConfigComment("Ограничения автономного Paper/Folia-сервера до авторизации.")
        public Teleport teleport = new Teleport();

        public SuccessTeleport successTeleport = new SuccessTeleport();

        public Restrictions restrictions = new Restrictions();

        public static class Teleport {
            @ConfigComment("Телепортирует неавторизованного игрока в указанную точку.")
            public boolean enabled = false;

            @ConfigComment("Название мира для точки ожидания.")
            public String world = "world";

            @ConfigComment("Координата X точки ожидания.")
            public double x = 0.5;

            @ConfigComment("Координата Y точки ожидания.")
            public double y = 100.0;

            @ConfigComment("Координата Z точки ожидания.")
            public double z = 0.5;

            @ConfigComment("Горизонтальный угол взгляда игрока.")
            public float yaw = 0.0f;

            @ConfigComment("Вертикальный угол взгляда игрока.")
            public float pitch = 0.0f;
        }

        public static class SuccessTeleport {
            @ConfigComment({
                "Куда отправить игрока после успешной авторизации:",
                "ORIGINAL — место входа; SPAWN — spawn мира; CUSTOM — координаты ниже; NONE — оставить в точке ожидания.",
            })
            public String destination = "ORIGINAL";

            @ConfigComment("Задержка после успешного входа перед телепортацией, в миллисекундах.")
            public long delayMillis = 500;

            @ConfigComment("Мир для режимов SPAWN и CUSTOM.")
            public String world = "world";

            @ConfigComment("Координаты и направление взгляда для режима CUSTOM.")
            public double x = 0.5;

            public double y = 100.0;

            public double z = 0.5;

            public float yaw = 0.0f;

            public float pitch = 0.0f;
        }

        public static class Restrictions {
            @ConfigComment("Блокирует перемещение до авторизации.")
            public boolean movement = true;

            @ConfigComment("Блокирует чат до авторизации.")
            public boolean chat = true;

            @ConfigComment("Блокирует команды, кроме разрешённых auth-команд.")
            public boolean commands = true;

            @ConfigComment("Блокирует взаимодействие с сущностями и блоками.")
            public boolean interaction = true;

            @ConfigComment("Блокирует разрушение блоков.")
            public boolean breaking = true;

            @ConfigComment("Блокирует установку блоков.")
            public boolean placing = true;

            @ConfigComment("Блокирует работу с инвентарём.")
            public boolean inventory = true;
        }
    }

    public static class ExternalVerification {
        @ConfigComment({
            "Включает дополнительное подтверждение опасных действий через внешний мессенджер.",
            "После изменения на true обязательно настройте HTTPS public-url и хотя бы одного провайдера.",
        })
        public boolean enabled = false;

        @ConfigComment({
            "Действия, которым требуется внешнее подтверждение.",
            "Допустимые значения: LOGIN, REGISTER, CHANGE_PASSWORD, UNREGISTER, TOTP_DISABLE, PREMIUM_CHANGE.",
        })
        public List<String> operations = List.of("LOGIN");

        @ConfigComment("Сколько секунд действуют кнопки подтверждения и отклонения.")
        public int lifetimeSeconds = 300;

        public Callback callback = new Callback();

        public Discord discord = new Discord();

        public Telegram telegram = new Telegram();

        public Vk vk = new Vk();

        public Custom custom = new Custom();

        public static class Callback {
            @ConfigComment("Локальный адрес HTTP-сервера. 127.0.0.1 безопасен при использовании reverse proxy.")
            public String host = "127.0.0.1";

            @ConfigComment("Локальный порт обработчика одноразовых ссылок.")
            public int port = 8765;

            @ConfigComment({
                "Публичный HTTPS-адрес, направленный reverse proxy на host:port.",
                "Пример: https://auth.example.com",
            })
            public String publicUrl = "https://auth.example.com";
        }

        public static class Discord {
            @ConfigComment("Отправляет запросы подтверждения в Discord через webhook.")
            public boolean enabled = false;

            @ConfigComment("URL входящего webhook Discord. Храните его в секрете.")
            @ConfigSecret
            public String webhookUrl = "";
        }

        public static class Telegram {
            @ConfigComment("Отправляет запросы подтверждения через Telegram-бота.")
            public boolean enabled = false;

            @ConfigComment("Токен Telegram-бота от BotFather. Храните его в секрете.")
            @ConfigSecret
            public String botToken = "";

            @ConfigComment("ID пользователя, группы или канала, куда отправлять запросы.")
            public String chatId = "";
        }

        public static class Vk {
            @ConfigComment("Отправляет запросы подтверждения от имени сообщества VK.")
            public boolean enabled = false;

            @ConfigComment("Токен сообщества VK с правом отправки сообщений. Храните его в секрете.")
            @ConfigSecret
            public String accessToken = "";

            @ConfigComment("peer_id получателя или беседы VK.")
            public String peerId = "";

            @ConfigComment("Версия VK API.")
            public String apiVersion = "5.199";
        }

        public static class Custom {
            @ConfigComment("Отправляет подписанные запросы в собственный HTTPS-сервис.")
            public boolean enabled = false;

            @ConfigComment("HTTPS endpoint, принимающий событие verification.requested версии v1.")
            public String url = "https://auth.example.com/integrations/pnauth";

            @ConfigComment({
                "Общий HMAC-секрет минимум из 32 символов.",
                "Рекомендуется: ${ENV:PNAUTH_CUSTOM_PROVIDER_SECRET}",
            })
            @ConfigSecret
            public String secret = "";
        }
    }

    public static class Cluster {
        @ConfigComment({
            "Режим сети: STANDALONE, SHARED_DATABASE, REDIS или HUB.",
            "STANDALONE подходит одному серверу; SHARED_DATABASE — небольшой сети с общей SQL-базой.",
            "Redis хранит только события синхронизации, но никогда не пароли и не их хеши.",
        })
        public String mode = "STANDALONE";

        @ConfigComment("Уникальное имя этого прокси или сервера в сети pnAuth.")
        public String nodeId = "server-1";

        public Redis redis = new Redis();

        public Hub hub = new Hub();

        public static class Redis {
            @ConfigComment({
                "Адрес Redis. Для удалённого подключения используйте rediss:// с TLS.",
                "Секрет можно взять из окружения: ${ENV:PNAUTH_REDIS_URI}.",
            })
            @ConfigSecret
            public String uri = "redis://127.0.0.1:6379";

            @ConfigComment("Имя Redis Stream для событий pnAuth.")
            public String stream = "pnauth:events";
        }

        public static class Hub {
            @ConfigComment("Публичный HTTPS-адрес центрального pnAuth Hub.")
            public String url = "https://auth.example.com";

            @ConfigComment("Идентификатор этого узла, зарегистрированный в Hub.")
            public String clientId = "";

            @ConfigComment({
                "Секрет узла. Рекомендуется только ссылка на переменную окружения:",
                "${ENV:PNAUTH_HUB_CLIENT_SECRET}",
            })
            @ConfigSecret
            public String clientSecret = "";

            @ConfigComment("Таймаут подключения к Hub, в миллисекундах.")
            public int connectTimeoutMillis = 5000;
        }
    }
}
