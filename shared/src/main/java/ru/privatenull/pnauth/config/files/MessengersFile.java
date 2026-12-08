package ru.privatenull.pnauth.config.files;

import java.util.Collection;
import org.pnfolder.pnlibrary.api.audience.Access;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigSecret;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/** Файл {@code messengers/common.yml}: привязка аккаунта к Telegram, VK и Discord и боты. */
@ConfigComment({
    "pnAuth: привязка к мессенджерам и боты.",
    "Игрок пишет /link и привязывает аккаунт; дальше вход подтверждается в боте.",
    "На сети из нескольких прокси включайте ботов только на одном. Тексты ботов — в messengers/telegram.yml, vk.yml, discord.yml.",
    "Связано: прокси для Telegram и Discord — config.yml → network.proxy; экран ожидания — config.yml → interface.waiting.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class MessengersFile {
    @ConfigComment("Привязка в игре.")
    public Link LINK = new Link();

    @ConfigComment("Telegram: токен выдаёт @BotFather (/newbot).")
    public Bot TELEGRAM = new Bot("https://api.telegram.org");

    @ConfigComment({
        "VK: ключ сообщества (Управление → Работа с API → Ключи доступа, права «сообщения» и «управление сообществом»).",
        "В «Сообщениях» включите сообщения и «Возможности ботов». Long Poll бот включит сам.",
    })
    public Vk VK = new Vk();

    @ConfigComment({
        "Discord: discord.com/developers → Bot → Reset Token. Пригласите бота на свой Discord-сервер:",
        "писать боту в личку могут только те, кто с ним на одном сервере.",
    })
    public Discord DISCORD = new Discord();

    @ConfigComment({
        "Карточка аккаунта с кнопками прямо внутри сообщения Telegram (HTML-виджет). Домен не нужен.",
        "Старые приложения Telegram вместо неё покажут подпись и кнопки под сообщением.",
    })
    public boolean TELEGRAM_WIDGET = true;

    @ConfigComment("Карточки аккаунта таблицей (Rich Messages). false или отказ Telegram — обычный текст.")
    public boolean TELEGRAM_RICH = true;

    @ConfigComment("Мини-приложение Telegram: те же действия, что у кнопок, и админ-панель, на одной странице.")
    public MiniApp TELEGRAM_MINI_APP = new MiniApp();

    @ConfigComment({
        "Картинки над сообщениями Telegram-бота. Свои — в папке .data/banners/ (png или jpg 1280×640 с тем же именем):",
        "welcome, link, linked, account, login, denied, password, warning, admin. Замена применяется сразу.",
    })
    public Banners BANNERS = new Banners();

    @ConfigComment("Защита, которой игрок управляет из бота.")
    public Protection PROTECTION = new Protection();

    @ConfigComment("Защита ботов от слишком частых сообщений и нажатий из одного чата.")
    public Flood FLOOD = new Flood();

    @ConfigComment({
        "Город и страна в сообщениях ботов ({place}). По умолчанию выключено: IP игрока уходит стороннему сервису.",
        "Локальные и домашние адреса не отправляются. Нет ответа — строка с {place} просто не показывается.",
    })
    public Geo GEO = new Geo();

    public static class Geo {
        @ConfigComment("Определять место по IP.")
        public boolean ENABLED = false;

        @ConfigComment("Адрес сервиса, только https; {ip} заменяется адресом. Ответ — JSON.")
        public String URL = "https://ipwho.is/{ip}";

        @ConfigComment("Поле города в ответе.")
        public String CITY = "city";

        @ConfigComment("Поле страны в ответе.")
        public String COUNTRY = "country";

        @ConfigComment("Сколько помнить ответ для одного IP.")
        public Duration CACHE = Duration.ofHours(6);
    }

    /** Настройки бота по id ({@code telegram}, {@code vk}, {@code discord}); {@code null} — такого нет. */
    public Bot bot(String id) {
        return id == null ? null : switch (id) {
            case "telegram" -> TELEGRAM;
            case "vk" -> VK;
            case "discord" -> DISCORD;
            default -> null;
        };
    }

    public static class Flood {
        @ConfigComment("Включить ограничение.")
        public boolean ENABLED = true;

        @ConfigComment("Сколько сообщений и нажатий принимается за окно. Остальные пропускаются.")
        public int ACTIONS = 20;

        @ConfigComment("Длина окна.")
        public Duration WINDOW = Duration.ofSeconds(10);
    }

    public static class Protection {
        @ConfigComment("Кнопка «Заморозить»: никто не войдёт в аккаунт, даже с паролем, пока владелец не разморозит.")
        public boolean FREEZE = true;

        @ConfigComment("Писать о входе с нового IP, если вход не подтверждается в боте.")
        public boolean NEW_PLACE_NOTICE = true;

        @ConfigComment({
            "Сообщать в бот о каждом успешном входе и способе (пароль, 2FA, лицензия, сессия).",
            "Если вход и так подтверждался в боте, повторно не пишет.",
        })
        public boolean LOGIN_NOTICE = false;

        @ConfigComment({
            "Сообщения бота о новом месте и о входе у тех, кто ещё не выбирал сам. Игрок меняет: /auth notices on|off.",
            "Предупреждения о подборе пароля это не отключает.",
        })
        public boolean NOTICES_DEFAULT_ON = true;

        @ConfigComment("На сколько запоминать место: с этого IP вход не нужно подтверждать. 0s — не предлагать.")
        public Duration REMEMBER_PLACE = Duration.ofDays(30);

        @ConfigComment("Сколько под подтверждённым входом работает кнопка «Запомнить место». 0s — не показывать.")
        public Duration REMEMBER_BUTTON = Duration.ofHours(1);

        @ConfigComment("Сколько помнить IP, чтобы не считать его новым.")
        public Duration KNOWN_PLACE = Duration.ofDays(180);
    }

    public static class Banners {
        @ConfigComment("Показывать картинки.")
        public boolean ENABLED = true;

        @ConfigComment({
            "Какие картинки не показывать.",
            "Пример:",
            "off:",
            "  - admin",
            "  - password",
            "Пусто: []",
        })
        public List<String> OFF = List.of();
    }

    public static class Link {
        @ConfigComment("Напомнить после входа, что аккаунт не привязан. Только если включён хоть один бот.")
        public boolean REMIND = true;

        @ConfigComment("Через сколько после входа напомнить.")
        public Duration REMIND_AFTER = Duration.ofSeconds(3);

        @ConfigComment({
            "Серверы, куда пускают только с привязкой. Не пишите сюда серверы из config.yml → servers,",
            "только те, куда игроков отправляют другие плагины.",
            "Пример:",
            "required-on-servers:",
            "  - trade",
            "  - donate",
            "Пусто: []",
        })
        public List<String> REQUIRED_ON_SERVERS = List.of();

        @ConfigComment({
            "Какие привязки пускают туда: telegram, vk, discord. Пусто — любая.",
            "Пример:",
            "required-methods:",
            "  - telegram",
            "  - vk",
            "Пусто: []",
        })
        public List<String> REQUIRED_METHODS = List.of();

        @ConfigComment({
            "Кто пускается туда без привязки:",
            "TRUE — все.",
            "FALSE — никто.",
            "PERMISSION — только с правом pnauth.bypass.require-link.",
        })
        public Access BYPASS_ACCESS = Access.PERMISSION;

        @ConfigComment({
            "Где игрок может отвязать каждый мессенджер: game — командой /link remove, bot — кнопкой в самом боте.",
            "[] — нигде, только администратор: /pnauth unlink <ник> <мессенджер>.",
        })
        public Unlink UNLINK = new Unlink();

        @ConfigComment({
            "Кто может отвязать в игре:",
            "TRUE — все.",
            "FALSE — никто.",
            "PERMISSION — только с правом pnauth.unlink.<telegram|vk|discord>.",
        })
        public Access UNLINK_ACCESS = Access.TRUE;

        @ConfigComment("Фигура слева от карточек привязки, как при входе (какая — interface.steps.figure). false — без неё.")
        public boolean FIGURE = true;

        /** Мессенджер, которого нет в настройке, отвязывается и в игре, и в боте. */
        private boolean allows(String service, String place) {
            List<String> places = UNLINK.places(service);
            return places == null || places.stream().anyMatch(value -> value.trim().equalsIgnoreCase(place));
        }

        public boolean unlinkInGame(String service) {
            return allows(service, "game");
        }

        public boolean unlinkInBot(String service) {
            return allows(service, "bot");
        }

        /** Право на отвязку этого мессенджера в игре: зашито в коде. */
        public static String unlinkNode(String service) {
            return "pnauth.unlink." + service;
        }

        public static final String BYPASS_NODE = "pnauth.bypass.require-link";

        public Access unlinkAccess() {
            return UNLINK_ACCESS == null ? Access.TRUE : UNLINK_ACCESS;
        }

        public Access bypassAccess() {
            return BYPASS_ACCESS == null ? Access.PERMISSION : BYPASS_ACCESS;
        }

        /** Подходит ли хоть одна из привязок игрока для защищённых серверов. */
        public boolean allowsMethods(Collection<String> linked) {
            return REQUIRED_METHODS == null || REQUIRED_METHODS.isEmpty() ? !linked.isEmpty()
                : REQUIRED_METHODS.stream().anyMatch(method -> linked.stream().anyMatch(method.trim()::equalsIgnoreCase));
        }

        public boolean requiresLink(String server) {
            return server != null && REQUIRED_ON_SERVERS != null && REQUIRED_ON_SERVERS.stream()
                .anyMatch(name -> name != null && name.trim().equalsIgnoreCase(server));
        }
    }

    public static class Unlink {
        @ConfigComment({
            "Где можно отвязать Telegram:",
            "game — в игре.",
            "bot — в боте.",
            "Можно оба или пусто (нигде).",
        })
        public List<String> TELEGRAM = List.of("game", "bot");

        @ConfigComment({
            "Где можно отвязать VK:",
            "game — в игре.",
            "bot — в боте.",
            "Можно оба или пусто (нигде).",
        })
        public List<String> VK = List.of("game", "bot");

        @ConfigComment({
            "Где можно отвязать Discord:",
            "game — в игре.",
            "bot — в боте.",
            "Можно оба или пусто (нигде).",
        })
        public List<String> DISCORD = List.of("game", "bot");

        /** Пустой список в настройке — нигде; {@code null} — мессенджер нам не знаком. */
        List<String> places(String service) {
            return switch (service.toLowerCase(Locale.ROOT)) {
                case "telegram" -> TELEGRAM == null ? List.of() : TELEGRAM;
                case "vk" -> VK == null ? List.of() : VK;
                case "discord" -> DISCORD == null ? List.of() : DISCORD;
                default -> null;
            };
        }
    }

    public static class Admins {
        @ConfigComment({
            "ID владельцев.",
            "Пример:",
            "owners:",
            "  - '123456789'",
            "  - '987654321'",
            "Пусто: []",
        })
        public List<String> OWNERS = List.of();

        @ConfigComment({
            "ID старших администраторов.",
            "Пример:",
            "super-admins:",
            "  - '123456789'",
            "  - '987654321'",
            "Пусто: []",
        })
        public List<String> SUPER_ADMINS = List.of();

        @ConfigComment({
            "ID администраторов.",
            "Пример:",
            "admins:",
            "  - '123456789'",
            "  - '987654321'",
            "Пусто: []",
        })
        public List<String> ADMINS = List.of();
    }

    public static class MiniApp {
        @ConfigComment("Включить мини-приложение.")
        public boolean ENABLED = false;

        @ConfigComment("Публичный адрес с HTTPS, по которому Telegram откроет приложение, например https://auth.example.com/")
        public String PUBLIC_URL = "";

        @ConfigComment("Где слушать самому. HTTPS делает ваш обратный прокси или туннель перед этим адресом.")
        public String HOST = "127.0.0.1";

        @ConfigComment("Порт, на котором слушать.")
        public int PORT = 8790;
    }

    public static class Bot {
        @ConfigComment("Включить этого бота.")
        public boolean ENABLED = false;

        @ConfigComment("Токен или ключ бота. Никому не показывайте. Можно ${ENV:ИМЯ}.")
        @ConfigSecret
        public String TOKEN = "";

        @ConfigComment("Адрес API. Меняйте только для своего зеркала или прокси.")
        public String API_URL = "";

        @ConfigComment("Сколько игровых аккаунтов можно привязать к одному чату.")
        public int MAX_ACCOUNTS = 10;

        @ConfigComment("Сколько действует код из /link.")
        public Duration CODE_LIFETIME = Duration.ofMinutes(5);

        @ConfigComment("Сколько ждать подтверждения входа в боте.")
        public Duration LOGIN_TIMEOUT = Duration.ofMinutes(2);

        @ConfigComment({
            "Принимать новые привязки. false — новые привязки закрыты (код не принимается), уже привязанные работают.",
            "Подтверждение входов и меню от этого не страдают.",
        })
        public boolean LINKS_OPEN = true;

        @ConfigComment({
            "Свои слова, которые открывают меню бота (кроме /start, /menu, /help), без учёта регистра.",
            "Пример:",
            "menu-words:",
            "  - привязать",
            "  - !привязка",
            "Пусто: []",
        })
        public List<String> MENU_WORDS = List.of();

        @ConfigComment("Свой антиспам этого бота: сколько сообщений и нажатий за окно. 0 — общий flood выше.")
        public int FLOOD_ACTIONS = 0;

        @ConfigComment("Длина окна своего антиспама. 0s — общий flood.")
        public Duration FLOOD_WINDOW = Duration.ZERO;

        @ConfigComment({
            "Только Telegram: привязать аккаунт можно, только подписавшись на канал (@имя или id). Пусто — не нужно.",
            "Бот должен быть администратором этого канала. Не вышло проверить — привязку пускает и пишет в лог.",
        })
        public String REQUIRE_CHANNEL = "";

        @ConfigComment({
            "Администраторы бота: ID пользователей (узнать: /id боту). Снять их из бота нельзя; остальных они выдают сами.",
            "admins — найти игрока и кикнуть; super-admins — ещё пароль, отвязка и выдача admins; owners — ещё super-admins.",
        })
        public Admins ADMINS = new Admins();

        public Bot() {
        }

        public Bot(String apiUrl) {
            this.API_URL = apiUrl;
        }
    }

    public static class Vk extends Bot {
        @ConfigComment("ID сообщества. 0 — бот узнает сам по ключу.")
        public long GROUP_ID = 0;

        @ConfigComment("Версия VK API.")
        public String API_VERSION = "5.199";

        public Vk() {
            super("https://api.vk.com/method");
        }
    }

    public static class Discord extends Bot {
        @ConfigComment({
            "Привязка через канал сервера, без личных сообщений боту: id канала (режим разработчика → ПКМ по каналу →",
            "Копировать ID). Игрок пишет в канал код из /link, бот отвечает ему в личку. Пусто — только личные сообщения.",
            "Нужны права бота на чтение канала и включённый Message Content Intent в панели разработчика.",
        })
        public String LINK_CHANNEL = "";

        @ConfigComment({
            "Привязывать через канал могут только игроки с одной из этих ролей (id ролей). Пусто — любые.",
            "Пример:",
            "link-roles:",
            "  - '123456789012345678'",
            "Пусто: []",
        })
        public List<String> LINK_ROLES = List.of();

        @ConfigComment("Удалять сообщение с кодом в канале привязки. Нужно право «Управлять сообщениями».")
        public boolean DELETE_CODE_MESSAGE = true;

        @ConfigComment("Ссылка для кнопки «Помощь» в сообщениях бота: открывается в браузере. Пусто — обычная кнопка бота.")
        public String HELP_URL = "";

        public Discord() {
            super("https://discord.com/api/v10");
        }
    }
}
