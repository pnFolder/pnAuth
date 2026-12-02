package ru.privatenull.pnauth.config

import org.pnfolder.pnlibrary.api.config.ConfigComment
import org.pnfolder.pnlibrary.api.config.ConfigSecret
import ru.privatenull.pnauth.config.settings.LimboSettings
import ru.privatenull.pnauth.message.MessageFormat

class PnAuthYamlConfig {

    @ConfigComment("Версия схемы pnAuth. Старые маршруты мигрирует pnLibrary с резервной копией файла.")
    @JvmField
    var configVersion: Int = AuthConfig.CURRENT_SCHEMA_VERSION

    @ConfigComment(
        "Язык сообщений, создаваемых для игроков.",
        "Поддерживаемые значения: ru, en.",
    )
    @JvmField
    var locale: String = "ru"

    @JvmField
    var messages: Messages = Messages()

    @JvmField
    var database: Database = Database()

    @JvmField
    var servers: Servers = Servers()

    @JvmField
    var security: Security = Security()

    @JvmField
    var validation: Validation = Validation()

    @JvmField
    var access: Access = Access()

    @JvmField
    var limits: Limits = Limits()

    @JvmField
    var features: Features = Features()

    @JvmField
    var ui: Ui = Ui()

    @JvmField
    var limbo: Limbo = Limbo()

    @JvmField
    var paper: Paper = Paper()

    @JvmField
    var externalVerification: ExternalVerification = ExternalVerification()

    @JvmField
    var cluster: Cluster = Cluster()

    class Messages {
        @ConfigComment(
            "Формат сообщений: LEGACY, MINI_MESSAGE, JSON или PLAIN.",
            "Он применяется к встроенному переводу и файлу messages_<locale>.yml.",
            "MINI_MESSAGE поддерживает стандартные теги и действия pnAuth, например <auth:open_dialog>...</auth>.",
        )
        @JvmField
        var format: MessageFormat = MessageFormat.MINI_MESSAGE
    }

    class Database {
        @ConfigComment(
            "Тип хранилища: SQLITE, H2, MYSQL, MARIADB, POSTGRESQL или JDBC.",
            "Для сети серверов используйте MYSQL, MARIADB или POSTGRESQL.",
        )
        @JvmField
        var type: String = "SQLITE"

        @ConfigComment("Имя файла локальной SQLite/H2-базы относительно папки pnAuth.")
        @JvmField
        var file: String = "auth.db"

        @ConfigComment("Полный JDBC URL. Если заполнен, имеет приоритет над готовыми настройками ниже.")
        @JvmField
        var url: String = ""

        @ConfigComment("Пользователь для JDBC URL; для SQLite обычно оставляется пустым.")
        @JvmField
        var username: String = ""

        @ConfigComment("Пароль для JDBC URL. Не публикуйте конфигурацию с этим значением.")
        @field:ConfigSecret
        @JvmField
        var password: String = ""

        @JvmField
        var mysql: Connection = Connection(3306)

        @JvmField
        var postgresql: Connection = Connection(5432)
    }

    class Connection @JvmOverloads constructor(
        @ConfigComment("Порт SQL-сервера.")
        @JvmField var port: Int = 3306,
    ) {
        @ConfigComment("Адрес SQL-сервера.")
        @JvmField
        var host: String = "127.0.0.1"

        @ConfigComment("Имя базы данных.")
        @JvmField
        var database: String = "minecraft_auth"

        @ConfigComment("Пользователь SQL-базы.")
        @JvmField
        var username: String = ""

        @ConfigComment("Пароль пользователя SQL-базы.")
        @field:ConfigSecret
        @JvmField
        var password: String = ""

        @ConfigComment("Включает и проверяет TLS для удалённой SQL-базы. Отключайте только для локальной доверенной базы.")
        @JvmField
        var useSsl: Boolean = true

        @ConfigComment("Часовой пояс SQL-сервера.")
        @JvmField
        var serverTimezone: String = "UTC"
    }

    class ServerTarget @JvmOverloads constructor(
        @ConfigComment("Имя сервера из конфигурации прокси или имя встроенного Limbo из limbo.server-name.")
        @JvmField var server: String = "",
        @ConfigComment("Максимальный online этого сервера для режимов FILLING/LOWEST_LOAD_PERCENT.")
        @JvmField var online: Int = 100,
    )

    class Servers {
        @ConfigComment(
            "Серверы авторизации. Если имя совпадает с включённым limbo.server-name, pnAuth использует встроенный Limbo автоматически.",
            "Пример: {server: auth, online: 100}.",
        )
        @JvmField
        var auth: List<ServerTarget> = listOf(ServerTarget("auth", 100))

        @ConfigComment(
            "Маршруты после успешной авторизации. Роль BACKEND задаётся этой секцией.",
            "Пример: {server: lobby, online: 200}.",
        )
        @JvmField
        var backend: List<ServerTarget> = listOf(ServerTarget("hub", 200))

        @ConfigComment(
            "Режим балансировки: LEAST_PLAYERS, LOWEST_LOAD_PERCENT, FIRST_AVAILABLE, ROUND_ROBIN, RANDOM или FILLING.",
            "Поле online у каждого сервера используется режимами FILLING и LOWEST_LOAD_PERCENT.",
        )
        @JvmField
        var balancerMode: String = "LEAST_PLAYERS"

        @ConfigComment("Запрещает переход с auth-серверов до авторизации. Рекомендуется для публичной сети.")
        @JvmField
        var requireAuthBeforeServer: Boolean = true

        @ConfigComment("Соответствие домена входа и конечного backend-сервера.")
        @JvmField
        var forcedHosts: Map<String, String> = LinkedHashMap()
    }

    class Security {
        @JvmField var password: Password = Password()

        @JvmField var login: Login = Login()

        @JvmField var hashing: Hashing = Hashing()

        class Password {
            @ConfigComment("Минимальная и максимальная длина пароля включительно.")
            @JvmField
            var minLength: Int = 8

            @ConfigComment("Максимальная допустимая длина пароля.")
            @JvmField
            var maxLength: Int = 64

            @ConfigComment("Требует повторить пароль при регистрации для защиты от опечатки.")
            @JvmField
            var repeatOnRegister: Boolean = true
        }

        class Login {
            @ConfigComment("Число неверных попыток до временной блокировки.")
            @JvmField
            var maxAttempts: Int = 5

            @ConfigComment("Продолжительность блокировки после превышения попыток, в секундах.")
            @JvmField
            var lockoutSeconds: Int = 60

            @ConfigComment("Включает временный IP-бан после серии неверных паролей.")
            @JvmField
            var banOnFailedLogin: Boolean = true

            @ConfigComment("Продолжительность временного IP-бана, в секундах.")
            @JvmField
            var banSeconds: Int = 60
        }

        class Hashing {
            @ConfigComment(
                "Алгоритм хеширования: PBKDF2, BCRYPT или ARGON2.",
                "PBKDF2 — безопасный и наиболее совместимый вариант по умолчанию.",
            )
            @JvmField
            var algorithm: String = "PBKDF2"

            @ConfigComment("Число итераций PBKDF2-HMAC-SHA256; безопасное значение по умолчанию — 600000.")
            @JvmField
            var pbkdf2Iterations: Int = 600_000

            @ConfigComment("Стоимость BCRYPT. Чем больше значение, тем медленнее перебор и вход.")
            @JvmField
            var bcryptCost: Int = 12

            @ConfigComment("Число проходов ARGON2.")
            @JvmField
            var argon2Iterations: Int = 2

            @ConfigComment("Память ARGON2 на одну проверку пароля, в KiB.")
            @JvmField
            var argon2MemoryKb: Int = 65_536

            @ConfigComment("Число параллельных потоков ARGON2.")
            @JvmField
            var argon2Parallelism: Int = 1
        }
    }

    class Validation {
        @ConfigComment("Регулярное выражение для проверки ника Minecraft.")
        @JvmField
        var usernamePattern: String = "^[A-Za-z0-9_]{3,16}$"
    }

    class Access {
        @ConfigComment("Блокирует чат прокси до авторизации.")
        @JvmField
        var blockChat: Boolean = true

        @ConfigComment("Команды, разрешённые до авторизации; указываются без начального слеша.")
        @JvmField
        var unauthenticatedCommands: List<String> = listOf(
            "auth", "pnauth", "register", "reg", "login", "l", "logout",
            "changepassword", "changepass", "totp", "2fa", "status",
        )
    }

    class Limits {
        @ConfigComment("Максимум одновременно подключённых аккаунтов с одного IP-адреса.")
        @JvmField
        var maxOnlineAccountsPerIp: Int = 10

        @ConfigComment("Максимум зарегистрированных аккаунтов с одного IP-адреса.")
        @JvmField
        var maxRegisteredAccountsPerIp: Int = 10

        @ConfigComment("IP-адреса, для которых лимиты аккаунтов не применяются.")
        @JvmField
        var excludedIps: List<String> = listOf("127.0.0.1")
    }

    class Features {
        @JvmField var premium: Premium = Premium()

        @JvmField var session: Session = Session()

        @JvmField var totp: Totp = Totp()

        @JvmField var captcha: Captcha = Captcha()

        class Premium {
            @ConfigComment("Разрешает доверенный автоматический вход для premium-аккаунтов.")
            @JvmField
            var enabled: Boolean = true
        }

        class Session {
            @ConfigComment(
                "Восстанавливает сессию без пароля при совпадении IP с прошлым входом.",
                "По умолчанию выключено: общий NAT и VPN делают доверие только по IP небезопасным.",
            )
            @JvmField
            var restoreOnSameIp: Boolean = false

            @ConfigComment("Срок действия восстановленной сессии после успешной авторизации, в минутах.")
            @JvmField
            var lifetimeMinutes: Int = 60

            @ConfigComment("Через сколько секунд отключить игрока, если он не авторизовался.")
            @JvmField
            var timeoutSeconds: Int = 60

            @ConfigComment(
                "Интервал напоминаний об авторизации в секундах.",
                "Первое напоминание приходит через этот интервал; 0 отключает напоминания.",
            )
            @JvmField
            var reminderSeconds: Int = 10
        }

        class Totp {
            @ConfigComment("Включает двухфакторную авторизацию TOTP и команды /totp.")
            @JvmField
            var enabled: Boolean = true

            @ConfigComment("Число неверных TOTP-кодов до блокировки.")
            @JvmField
            var maxAttempts: Int = 3

            @ConfigComment("Продолжительность блокировки TOTP после превышения попыток, в секундах.")
            @JvmField
            var lockoutSeconds: Int = 60

            @ConfigComment("Сколько секунд даётся на подтверждение новой настройки 2FA.")
            @JvmField
            var setupLifetimeSeconds: Int = 300

            @ConfigComment("Название сервера в приложении-аутентификаторе.")
            @JvmField
            var issuer: String = "Minecraft Server"

            @ConfigComment("Сколько одноразовых резервных кодов создавать игроку.")
            @JvmField
            var recoveryCodes: Int = 16
        }

        class Captcha {
            @ConfigComment("Требует одноразовую кликабельную проверку перед показом формы пароля.")
            @JvmField
            var enabled: Boolean = false

            @ConfigComment("Срок действия captcha-проверки, в секундах.")
            @JvmField
            var lifetimeSeconds: Int = 30

            @ConfigComment("Число неверных кликов до создания новой captcha.")
            @JvmField
            var maxAttempts: Int = 3
        }
    }

    class Ui {
        @JvmField var dialogs: Dialogs = Dialogs()

        @JvmField var processingTitle: ProcessingTitle = ProcessingTitle()

        @ConfigComment("Включает обычные title-подсказки авторизации.")
        @JvmField
        var title: Boolean = false

        @ConfigComment("Включает подсказки авторизации в actionbar.")
        @JvmField
        var actionbar: Boolean = false

        class Dialogs {
            @ConfigComment("Включает нативные диалоговые окна новых клиентов Minecraft.")
            @JvmField
            var enabled: Boolean = true

            @ConfigComment("Разрешает команды как запасной способ входа, если диалоги недоступны.")
            @JvmField
            var fallbackToCommands: Boolean = true

            @ConfigComment("Разрешает игроку самостоятельно отключить диалоги.")
            @JvmField
            var allowPlayerPreference: Boolean = true

            @ConfigComment("Минимальный protocol ID клиента, которому можно отправлять native dialog.")
            @JvmField
            var minClientProtocol: Int = 771

            @ConfigComment(
                "Что делать после неверного пароля:",
                "true — сразу снова открыть форму с ошибкой; false — отправить единое интерактивное сообщение dialog.error.",
            )
            @JvmField
            var reopenOnFailure: Boolean = false
        }

        class ProcessingTitle {
            @ConfigComment("Показывает анимированный title только во время фактической обработки пароля.")
            @JvmField
            var enabled: Boolean = true

            @JvmField var animation: Animation = Animation()

            @JvmField var timings: Timings = Timings()

            class Animation {
                @ConfigComment("Тип анимации: NONE, GRADIENT или FRAMES.")
                @JvmField
                var type: String = "GRADIENT"

                @ConfigComment("Цвета градиента в формате #RRGGBB; можно указать два и более цвета.")
                @JvmField
                var colors: List<String> = listOf(
                    "#7c3aed",
                    "#a855f7",
                    "#6366f1",
                    "#38bdf8",
                    "#7c3aed",
                )

                @ConfigComment("Количество кадров в одном бесшовном цикле градиента.")
                @JvmField
                var frameCount: Int = 48

                @ConfigComment(
                    "Пользовательские кадры для типа FRAMES; каждый элемент — отдельный MiniMessage-текст.",
                    "Плейсхолдер {text} подставляет локализованное сообщение title.processing.",
                )
                @JvmField
                var frames: List<String> = listOf(
                    "<gradient:#d8b4fe:#f0abfc><bold>{text}</bold></gradient>",
                    "<gradient:#f0abfc:#c4b5fd><bold>{text}</bold></gradient>",
                    "<gradient:#c4b5fd:#d8b4fe><bold>{text}</bold></gradient>",
                )
            }

            class Timings {
                @ConfigComment("Пауза между кадрами анимации, в игровых тиках; 20 тиков = 1 секунда.")
                @JvmField
                var frameIntervalTicks: Int = 2

                @ConfigComment("Минимальное время показа индикатора; завершение авторизации при этом не задерживается.")
                @JvmField
                var minimumDisplayMillis: Int = 2500

                @ConfigComment("Время появления title с результатом, в миллисекундах.")
                @JvmField
                var resultFadeInMillis: Int = 0

                @ConfigComment("Сколько держать результат успеха или ошибки перед исчезновением.")
                @JvmField
                var resultDisplayMillis: Int = 1000

                @ConfigComment("Время исчезновения title с результатом, в миллисекундах.")
                @JvmField
                var resultFadeOutMillis: Int = 500

                @ConfigComment("Время появления обычного title, в миллисекундах.")
                @JvmField
                var fadeInMillis: Int = 0

                @ConfigComment("Время показа обычного title, в миллисекундах.")
                @JvmField
                var stayMillis: Int = 5000

                @ConfigComment("Время исчезновения обычного title, в миллисекундах.")
                @JvmField
                var fadeOutMillis: Int = 0
            }
        }
    }

    class Limbo {
        @ConfigComment(
            "Провайдер встроенного limbo-сервера.",
            "Встроенный провайдер: pico.",
        )
        @JvmField
        var provider: String = "pico"

        @ConfigComment("Запускает встроенный limbo-сервер вместе с pnAuth.")
        @JvmField
        var enabled: Boolean = false

        @ConfigComment(
            "Имя маршрута встроенного limbo в конфигурации прокси.",
            "Чтобы использовать Limbo для авторизации, добавьте это имя в servers.auth; обычные auth-серверы также поддерживаются.",
        )
        @JvmField
        var serverName: String = "auth"

        @ConfigComment("Адрес, на котором встроенный limbo принимает подключения.")
        @JvmField
        var host: String = "127.0.0.1"

        @ConfigComment("Порт встроенного limbo-сервера.")
        @JvmField
        var port: Int = 25_566

        @ConfigComment("Автоматически скачивает совместимую библиотеку PicoLimbo при отсутствии.")
        @JvmField
        var autoDownload: Boolean = true

        @ConfigComment("Базовый URL загрузки PicoLimbo. Изменяйте только при использовании доверенного зеркала.")
        @JvmField
        var downloadBaseUrl: String = LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL

        @ConfigComment("SHA-256 ожидаемого файла PicoLimbo; защищает от подмены загрузки.")
        @JvmField
        var downloadSha256: String = LimboSettings.OFFICIAL_DOWNLOAD_SHA256
    }

    class Paper {
        @ConfigComment("Ограничения автономного Paper/Folia-сервера до авторизации.")
        @JvmField
        var teleport: Teleport = Teleport()

        @JvmField var successTeleport: SuccessTeleport = SuccessTeleport()

        @JvmField var restrictions: Restrictions = Restrictions()

        class Teleport {
            @ConfigComment("Телепортирует неавторизованного игрока в указанную точку.")
            @JvmField
            var enabled: Boolean = false

            @ConfigComment("Название мира для точки ожидания.")
            @JvmField
            var world: String = "world"

            @ConfigComment("Координата X точки ожидания.")
            @JvmField
            var x: Double = 0.5

            @ConfigComment("Координата Y точки ожидания.")
            @JvmField
            var y: Double = 100.0

            @ConfigComment("Координата Z точки ожидания.")
            @JvmField
            var z: Double = 0.5

            @ConfigComment("Горизонтальный угол взгляда игрока.")
            @JvmField
            var yaw: Float = 0.0f

            @ConfigComment("Вертикальный угол взгляда игрока.")
            @JvmField
            var pitch: Float = 0.0f
        }

        class SuccessTeleport {
            @ConfigComment(
                "Куда отправить игрока после успешной авторизации:",
                "ORIGINAL — место входа; SPAWN — spawn мира; CUSTOM — координаты ниже; NONE — оставить в точке ожидания.",
            )
            @JvmField
            var destination: String = "ORIGINAL"

            @ConfigComment("Задержка после успешного входа перед телепортацией, в миллисекундах.")
            @JvmField
            var delayMillis: Long = 500

            @ConfigComment("Мир для режимов SPAWN и CUSTOM.")
            @JvmField
            var world: String = "world"

            @ConfigComment("Координаты и направление взгляда для режима CUSTOM.")
            @JvmField
            var x: Double = 0.5

            @JvmField var y: Double = 100.0

            @JvmField var z: Double = 0.5

            @JvmField var yaw: Float = 0.0f

            @JvmField var pitch: Float = 0.0f
        }

        class Restrictions {
            @ConfigComment("Блокирует перемещение до авторизации.")
            @JvmField
            var movement: Boolean = true

            @ConfigComment("Блокирует чат до авторизации.")
            @JvmField
            var chat: Boolean = true

            @ConfigComment("Блокирует команды, кроме разрешённых auth-команд.")
            @JvmField
            var commands: Boolean = true

            @ConfigComment("Блокирует взаимодействие с сущностями и блоками.")
            @JvmField
            var interaction: Boolean = true

            @ConfigComment("Блокирует разрушение блоков.")
            @JvmField
            var breaking: Boolean = true

            @ConfigComment("Блокирует установку блоков.")
            @JvmField
            var placing: Boolean = true

            @ConfigComment("Блокирует работу с инвентарём.")
            @JvmField
            var inventory: Boolean = true
        }
    }

    class ExternalVerification {
        @ConfigComment(
            "Включает дополнительное подтверждение опасных действий через внешний мессенджер.",
            "После изменения на true обязательно настройте HTTPS public-url и хотя бы одного провайдера.",
        )
        @JvmField
        var enabled: Boolean = false

        @ConfigComment(
            "Действия, которым требуется внешнее подтверждение.",
            "Допустимые значения: LOGIN, REGISTER, CHANGE_PASSWORD, UNREGISTER, TOTP_DISABLE, PREMIUM_CHANGE.",
        )
        @JvmField
        var operations: List<String> = listOf("LOGIN")

        @ConfigComment("Сколько секунд действуют кнопки подтверждения и отклонения.")
        @JvmField
        var lifetimeSeconds: Int = 300

        @JvmField var callback: Callback = Callback()

        @JvmField var discord: Discord = Discord()

        @JvmField var telegram: Telegram = Telegram()

        @JvmField var vk: Vk = Vk()

        @JvmField var custom: Custom = Custom()

        class Callback {
            @ConfigComment("Локальный адрес HTTP-сервера. 127.0.0.1 безопасен при использовании reverse proxy.")
            @JvmField
            var host: String = "127.0.0.1"

            @ConfigComment("Локальный порт обработчика одноразовых ссылок.")
            @JvmField
            var port: Int = 8765

            @ConfigComment(
                "Публичный HTTPS-адрес, направленный reverse proxy на host:port.",
                "Пример: https://auth.example.com",
            )
            @JvmField
            var publicUrl: String = "https://auth.example.com"
        }

        class Discord {
            @ConfigComment("Отправляет запросы подтверждения в Discord через webhook.")
            @JvmField
            var enabled: Boolean = false

            @ConfigComment("URL входящего webhook Discord. Храните его в секрете.")
            @field:ConfigSecret
            @JvmField
            var webhookUrl: String = ""
        }

        class Telegram {
            @ConfigComment("Отправляет запросы подтверждения через Telegram-бота.")
            @JvmField
            var enabled: Boolean = false

            @ConfigComment("Токен Telegram-бота от BotFather. Храните его в секрете.")
            @field:ConfigSecret
            @JvmField
            var botToken: String = ""

            @ConfigComment("ID пользователя, группы или канала, куда отправлять запросы.")
            @JvmField
            var chatId: String = ""
        }

        class Vk {
            @ConfigComment("Отправляет запросы подтверждения от имени сообщества VK.")
            @JvmField
            var enabled: Boolean = false

            @ConfigComment("Токен сообщества VK с правом отправки сообщений. Храните его в секрете.")
            @field:ConfigSecret
            @JvmField
            var accessToken: String = ""

            @ConfigComment("peer_id получателя или беседы VK.")
            @JvmField
            var peerId: String = ""

            @ConfigComment("Версия VK API.")
            @JvmField
            var apiVersion: String = "5.199"
        }

        class Custom {
            @ConfigComment("Отправляет подписанные запросы в собственный HTTPS-сервис.")
            @JvmField
            var enabled: Boolean = false

            @ConfigComment("HTTPS endpoint, принимающий событие verification.requested версии v1.")
            @JvmField
            var url: String = "https://auth.example.com/integrations/pnauth"

            @ConfigComment(
                "Общий HMAC-секрет минимум из 32 символов.",
                "Рекомендуется: ${'$'}{ENV:PNAUTH_CUSTOM_PROVIDER_SECRET}",
            )
            @field:ConfigSecret
            @JvmField
            var secret: String = ""
        }
    }

    class Cluster {
        @ConfigComment(
            "Режим сети: STANDALONE, SHARED_DATABASE, REDIS или HUB.",
            "STANDALONE подходит одному серверу; SHARED_DATABASE — небольшой сети с общей SQL-базой.",
            "Redis хранит только события синхронизации, но никогда не пароли и не их хеши.",
        )
        @JvmField
        var mode: String = "STANDALONE"

        @ConfigComment("Уникальное имя этого прокси или сервера в сети pnAuth.")
        @JvmField
        var nodeId: String = "server-1"

        @JvmField var redis: Redis = Redis()

        @JvmField var hub: Hub = Hub()

        class Redis {
            @ConfigComment(
                "Адрес Redis. Для удалённого подключения используйте rediss:// с TLS.",
                "Секрет можно взять из окружения: ${'$'}{ENV:PNAUTH_REDIS_URI}.",
            )
            @field:ConfigSecret
            @JvmField
            var uri: String = "redis://127.0.0.1:6379"

            @ConfigComment("Имя Redis Stream для событий pnAuth.")
            @JvmField
            var stream: String = "pnauth:events"
        }

        class Hub {
            @ConfigComment("Публичный HTTPS-адрес центрального pnAuth Hub.")
            @JvmField
            var url: String = "https://auth.example.com"

            @ConfigComment("Идентификатор этого узла, зарегистрированный в Hub.")
            @JvmField
            var clientId: String = ""

            @ConfigComment(
                "Секрет узла. Рекомендуется только ссылка на переменную окружения:",
                "${'$'}{ENV:PNAUTH_HUB_CLIENT_SECRET}",
            )
            @field:ConfigSecret
            @JvmField
            var clientSecret: String = ""

            @ConfigComment("Таймаут подключения к Hub, в миллисекундах.")
            @JvmField
            var connectTimeoutMillis: Int = 5000
        }
    }
}
