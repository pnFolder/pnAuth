package ru.privatenull.pnauth.config.files;

import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.display.model.BossBarColor;
import java.util.Set;
import java.util.Locale;
import java.util.HashSet;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import ru.privatenull.pnauth.message.GhastStyle;
import ru.privatenull.pnauth.message.MessageFormat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Файл {@code config.yml}: язык, вход, что нельзя до входа, вид экрана входа, форматы и журналы. */
@ConfigComment({
    "pnAuth: главные настройки.",
    "Остальное лежит рядом: config.yml → database, config.yml → servers, файле команды, папке protection, папке login,",
    "messengers/common.yml, config.yml → network, config.yml → limbo. Тексты для игроков — в папке texts/.",
    "Связано: сами тексты — texts/; число попыток и блокировки — папке protection → attempts.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class MainFile {
    @ConfigComment("Язык текстов, которые pnAuth создаёт в texts/: ru или en.")
    public String LOCALE = "ru";

    @ConfigComment({
        "Как написаны тексты в texts/: MINI_MESSAGE (<red>, <bold>), LEGACY (&c), JSON или PLAIN.",
        "Встроенные тексты написаны в MINI_MESSAGE.",
    })
    public MessageFormat TEXT_FORMAT = MessageFormat.MINI_MESSAGE;

    @ConfigComment("Вход: сколько времени даётся и как вводить пароль.")
    public Login LOGIN = new Login();

    @ConfigComment("Что нельзя делать, пока игрок не вошёл.")
    public BeforeLogin BEFORE_LOGIN = new BeforeLogin();

    @ConfigComment("Как выглядит экран входа.")
    public Interface INTERFACE = new Interface();

    @ConfigComment("Как показывать даты, длительности и списки в текстах.")
    public Formats FORMATS = new Formats();

    @ConfigComment("Журналы регистраций, входов и смен пароля.")
    public Logs LOGS = new Logs();

    public static class Login {
        /** Сколько ждать входа: на регистрацию может быть отдельное время. */
        public Duration timeout(boolean registering) {
            return registering && !REGISTER_TIMEOUT.isZero() ? REGISTER_TIMEOUT : TIMEOUT;
        }

        @ConfigComment("Сколько времени даётся на вход. Не успел — кик.")
        public Duration TIMEOUT = Duration.ofMinutes(3);

        @ConfigComment("Сколько времени даётся новичку на регистрацию. 0s — столько же, сколько timeout.")
        public Duration REGISTER_TIMEOUT = Duration.ZERO;

        @ConfigComment("Как часто напоминать, что нужно войти. 0s — не напоминать.")
        public Duration REMIND_EVERY = Duration.ofSeconds(10);

        @ConfigComment("true — пароль и код 2FA можно просто написать в чат, его никто не увидит. false — только /login и /register.")
        public boolean PASSWORD_IN_CHAT = true;

        @ConfigComment("Кто-то подбирает пароль: история, предупреждение при входе и в мессенджер. /pnauth security.")
        public PasswordAlerts PASSWORD_ALERTS = new PasswordAlerts();

        @ConfigComment("Когда выгонять с сервера, не дожидаясь конца времени на вход.")
        public Kick KICK = new Kick();
    }

    public static class Kick {
        @ConfigComment({
            "Пароль или код 2FA ввели неверно больше папке protection → attempts.max раз.",
            "Пока идёт блокировка (attempts.lockout), этот ник не пускает на сервер.",
        })
        public boolean ON_LOCKOUT = true;

        @ConfigComment("Вход отклонили кнопкой «Не я» в мессенджере.")
        public boolean ON_DENIED = true;

        @ConfigComment("Вход не подтвердили в мессенджере вовремя. false — вернуть к вводу пароля.")
        public boolean ON_EXPIRED = true;
    }

    public static class PasswordAlerts {
        @ConfigComment("Вести историю неудачных попыток.")
        public boolean ENABLED = true;

        @ConfigComment("С какого числа неудачных попыток предупреждать. Отказ «Не я» в мессенджере виден всегда.")
        public int NOTIFY_FROM = 3;

        @ConfigComment("Писать в привязанный мессенджер, пока идёт подбор.")
        public boolean MESSENGER = true;

        @ConfigComment("Показывать предупреждение после входа, пока игрок не ответит «Это был я» или не сменит пароль.")
        public boolean ON_JOIN = true;

        @ConfigComment("Сколько записей истории хранить на игрока. 1–100.")
        public int KEEP = 20;

        @ConfigComment("Не чаще этого писать в мессенджер.")
        public Duration REPEAT_EVERY = Duration.ofMinutes(10);

        @ConfigComment("Попытки с одного IP за это время складываются в одну строку истории. 0s — каждая отдельно.")
        public Duration MERGE_WITHIN = Duration.ofMinutes(30);

        public int notifyFrom() {
            return Math.max(1, NOTIFY_FROM);
        }

        public int keep() {
            return Math.max(1, Math.min(100, KEEP));
        }
    }

    public static class BeforeLogin {
        @ConfigComment("Запретить чат.")
        public boolean BLOCK_CHAT = true;

        @ConfigComment("Запретить ходить в стороны (на прокси). Вверх-вниз и поворот головы можно.")
        public boolean BLOCK_MOVEMENT = true;

        @ConfigComment("Команды, которые можно писать до входа, без слеша. Алиасы команд входа добавляются сами.")
        public List<String> ALLOWED_COMMANDS = List.of(
            "auth", "pnauth", "register", "reg", "login", "l", "logout",
            "changepassword", "changepass", "totp", "2fa", "status"
        );

        /** Из списка плюс все алиасы и ярлыки команд входа, чтобы свои алиасы не блокировались. */
        public Set<String> allowedCommands(CommandsFile commands) {
            Set<String> allowed = new HashSet<>();
            if (ALLOWED_COMMANDS != null) {
                for (String name : ALLOWED_COMMANDS) {
                    if (name != null && !name.isBlank()) {
                        allowed.add(name.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
                    }
                }
            }
            for (String name : CommandsFile.NAMES) {
                List<String> names = commands.namesOf(name);
                if (names.stream().anyMatch(allowed::contains)) {
                    allowed.addAll(names);
                }
            }
            commands.shortcuts().forEach((shortcut, target) -> {
                if (allowed.contains(target.split("\\s+")[0].toLowerCase(Locale.ROOT))) {
                    allowed.add(shortcut);
                }
            });
            return allowed;
        }
    }

    public static class Interface {
        @ConfigComment({
            "Подождать перед первыми надписями, окном и полосой после захода на сервер входа.",
            "0s — сразу. Помогает, если клиент не успевает показать первое сообщение. Только прокси.",
        })
        public Duration FIRST_SHOW_DELAY = Duration.ZERO;

        @ConfigComment("Окно входа с полем для пароля (клиенты 1.21.6 и новее).")
        public Dialogs DIALOGS = new Dialogs();

        @ConfigComment("Вход этапами: здесь поведение, а весь вид (цвета, строки, боссбар, надписи) — steps в texts/login.yml.")
        public Steps STEPS = new Steps();

        @ConfigComment({
            "Ожидание подтверждения входа в мессенджере: вместо таймера входа. Надписи — verification и",
            "screen.verification в texts/. enabled: false — обычный таймер входа и короткая подсказка.",
        })
        public Waiting WAITING = new Waiting();

        @ConfigComment("Сколько самое меньшее держать «Проверяем пароль», чтобы надпись успели увидеть. 0s — сколько идёт проверка.")
        public Duration CHECKING_TIME = Duration.ofSeconds(1);

        @ConfigComment("Сколько показывать приветствие до перехода на сервер. 0s — переводить сразу.")
        public Duration WELCOME_TIME = Duration.ofMillis(2500);

        @ConfigComment("Сколько крупная надпись об ошибке стоит на экране после окна входа. 0s — не показывать.")
        public Duration ERROR_TIME = Duration.ofSeconds(1);

        @ConfigComment("За сколько крупная надпись плавно гаснет.")
        public Duration FADE_TIME = Duration.ofMillis(500);

        @ConfigComment("Сколько переливается приветствие после входа.")
        public Duration ANIMATION_TIME = Duration.ofSeconds(5);

        @ConfigComment("Подсказка крупным текстом по центру экрана.")
        public boolean TITLE = false;

        @ConfigComment("Подсказка над хотбаром.")
        public boolean ACTIONBAR = false;

        @ConfigComment("Полоса сверху, когда вход этапами выключен. Для этапов — interface.steps.bossbar.")
        public BossBar BOSSBAR = new BossBar();

        @ConfigComment({
            "Гаст из блоков рядом с карточками в чате. Где он есть, решает строка [ghast] в texts/:",
            "[ghast] idle | success | error | urgent. Нет строки — нет гаста.",
        })
        public Ghast GHAST = new Ghast();
    }

    public static class Steps {
        @ConfigComment("Столбик этапов в чате. false — прежняя карточка.")
        public boolean ENABLED = true;

        @ConfigComment({
            "Фигура слева: random — новая на каждый вход, player — своя у каждого ника, daily — меняется каждый день,",
            "season — по времени года, id (ghast, cat) или список через запятую. Сами фигуры: login/screen.yml, посмотреть: /pnauth figures.",
        })
        public String FIGURE = "random";

        @ConfigComment("Пустые строки перед карточкой, чтобы прежняя уезжала вверх. 0–100.")
        public int CHAT_GAP = 10;

        @ConfigComment("Как часто присылать карточку заново, чтобы не гасла в чате. 0s — не присылать.")
        public Duration REPEAT_EVERY = Duration.ofSeconds(8);

        @ConfigComment("Сколько ошибка держится в карточке, боссбаре и на экране. 0s — как repeat-every.")
        public Duration AFTER_ERROR = Duration.ofSeconds(3);

        @ConfigComment("Когда остаётся столько времени, часы и глаза фигуры становятся оранжевыми.")
        public Duration HURRY_AT = Duration.ofSeconds(15);

        @ConfigComment("Полоса сверху с этапами и временем. Что на ней написано — steps.bar в texts/login.yml.")
        public StepBar BOSSBAR = new StepBar();

        @ConfigComment("Крупная надпись с текущим действием по центру экрана.")
        public boolean SCREEN_TITLE = true;

    }

    public static class Waiting {
        @ConfigComment("Показывать отдельный экран ожидания.")
        public boolean ENABLED = true;

        @ConfigComment("Полоса сверху с названием мессенджера и временем.")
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
        public String COLOR = "PURPLE";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String OVERLAY = "PROGRESS";

        @ConfigComment("Крупная надпись по центру экрана.")
        public boolean TITLE = true;

        @ConfigComment("Карточка в чате.")
        public boolean CHAT = true;

        @ConfigComment("Как часто присылать карточку заново, пока ждём ответ, чтобы не уезжала из чата. 0s — только один раз.")
        public Duration REPEAT_EVERY = Duration.ofSeconds(8);

        @ConfigComment("Строка-подсказка под этапом («бот прислал вам кнопку»).")
        public boolean SHOW_HINT = true;

        @ConfigComment("Строка с временем на ответ.")
        public boolean SHOW_TIME = true;
    }

    public static class StepBar {
        @ConfigComment("Показывать полосу.")
        public boolean ENABLED = true;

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
        public String COLOR = "BLUE";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String OVERLAY = "PROGRESS";

        @ConfigComment("Желтеть и краснеть, когда время кончается.")
        public boolean DYNAMIC_COLOR = true;

        @ConfigComment("true — полоса растёт, пока идёт время; false — убывает.")
        public boolean FILL = true;

        @ConfigComment("Цвет, пока показывается ошибка.")
        public String ERROR_COLOR = "RED";

        @ConfigComment({
            "Вид полосы:",
            "compact — задание и таймер: «Придумайте пароль. [90 сек.]», подсказки сменяются.",
            "classic — дорожка всех этапов и часы.",
            "Посмотреть строки: /pnauth bar.",
        })
        public String STYLE = "compact";

        @ConfigComment("Как часто сменять подсказку на полосе и на экране (вид compact). 0s — не сменять.")
        public Duration ROTATE_EVERY = Duration.ofSeconds(3);
    }

    public static class Dialogs {
        @ConfigComment("Показывать окно входа на клиентах 1.21.6 и новее. По умолчанию выключено.")
        public boolean ENABLED = false;

        @ConfigComment("Если окно показать нельзя, входить командами.")
        public boolean FALLBACK_TO_COMMANDS = true;

        @ConfigComment("Игрок может сам выключить окно для себя.")
        public boolean ALLOW_PLAYER_PREFERENCE = true;

        @ConfigComment("С какой версии протокола клиента показывать окно. 771 — 1.21.6.")
        public int MIN_CLIENT_PROTOCOL = 771;

        @ConfigComment("После неверного пароля: true — сразу открыть окно снова, false — написать ошибку в чат с кнопкой.")
        public boolean REOPEN_ON_FAILURE = false;
    }

    public static class BossBar {
        public BossBarColor color() {
            return BossBarColor.valueOf(COLOR == null ? "GREEN" : COLOR.trim().toUpperCase(Locale.ROOT));
        }

        public BossBarOverlay overlay() {
            return BossBarOverlay.valueOf(OVERLAY == null ? "PROGRESS" : OVERLAY.trim().toUpperCase(Locale.ROOT));
        }

        @ConfigComment("Показывать полосу.")
        public boolean ENABLED = false;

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
        public String COLOR = "GREEN";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String OVERLAY = "PROGRESS";

        @ConfigComment("Желтеть и краснеть, когда время кончается.")
        public boolean DYNAMIC_COLOR = true;
    }

    public static class Ghast {
        @ConfigComment("false — гаста нет нигде.")
        public boolean ENABLED = true;

        @ConfigComment("Свой гаст вместо того, что в login/screen.yml. Лучше правьте login/screen.yml.")
        public List<String> SHAPE = new ArrayList<>(GhastStyle.DEFAULT.shape());

        @ConfigComment("Цвета тела сверху вниз.")
        public List<String> BODY_COLORS = new ArrayList<>(GhastStyle.DEFAULT.body());

        @ConfigComment("Цвет пустых клеток.")
        public String EMPTY_COLOR = GhastStyle.DEFAULT.empty();

        @ConfigComment("Цвет глаз и рта для каждого настроения.")
        public Map<String, String> FACE_COLORS = new LinkedHashMap<>(Map.of(
            "idle", "#55555C", "success", "#67E8F9", "error", "#E5484D", "urgent", "#F0A020"));
    }

    public static class Formats {
        @ConfigComment("Даты: в /pnauth info, в списке копий базы, у ботов.")
        public DateFormat DATE = new DateFormat();

        @ConfigComment({
            "Как писать длительности ({duration}):",
            "SHORT — 5м 9с.",
            "MEDIUM — 5 мин 9 сек.",
            "FULL — 5 минут 9 секунд.",
            "CLOCK — 05:09.",
        })
        public String DURATION = "MEDIUM";

        @ConfigComment("Списки ников: «Steve, Alex и Bob».")
        public ListFormat LIST = new ListFormat();
    }

    public static class DateFormat {
        @ConfigComment("Шаблон Java DateTimeFormatter: dd.MM.yyyy HH:mm, yyyy-MM-dd HH:mm:ss, d MMMM yyyy.")
        public String PATTERN = "dd.MM.yyyy HH:mm";

        @ConfigComment("Язык месяцев и дней, например ru-RU. Пусто — как locale.")
        public String LOCALE = "";

        @ConfigComment("Часовой пояс, например Europe/Moscow. Пусто — как у машины.")
        public String ZONE = "";
    }

    public static class ListFormat {
        @ConfigComment("Между элементами. Пусто — «, ».")
        public String SEPARATOR = "";

        @ConfigComment("Перед последним. Пусто — « и » (« and » для en).")
        public String LAST_SEPARATOR = "";
    }

    public static class Logs {
        @ConfigComment("Папка журналов внутри папки pnAuth.")
        public String FOLDER = "logs";

        @ConfigComment("Файл больше этого размера (МБ) сжимается в .gz, начинается новый.")
        public int ROTATE_SIZE_MB = 50;

        @ConfigComment("Регистрации: registrations.log.")
        public LogPart REGISTRATIONS = new LogPart();

        @ConfigComment("Входы любым способом: logins.log.")
        public LogPart LOGINS = new LogPart();

        @ConfigComment("Смены пароля игроком и админом: password-changes.log.")
        public LogPart PASSWORD_CHANGES = new LogPart();

        @ConfigComment("Сбои защиты аккаунта: потеря связи с общей базой, двойной вход: security.log.")
        public LogPart SECURITY = new LogPart();

        public String folder() {
            return FOLDER == null || FOLDER.isBlank() ? "logs" : FOLDER.trim();
        }

        public long rotateBytes() {
            return Math.max(1, ROTATE_SIZE_MB) * (1L << 20);
        }
    }

    public static class LogPart {
        @ConfigComment("Писать в файл.")
        public boolean FILE = true;

        @ConfigComment("Писать в консоль.")
        public boolean CONSOLE = false;

        public boolean any() {
            return FILE || CONSOLE;
        }
    }
}
