package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigKey;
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
    "Остальное лежит рядом: database.yml, servers.yml, commands.yml, security.yml, login-methods.yml,",
    "messengers.yml, network.yml, limbo.yml. Тексты для игроков — в папке texts/.",
    "Время пишется так: 30s, 5m, 1h, 700ms.",
})
public class MainFile {
    @ConfigComment("Язык текстов, которые pnAuth создаёт в texts/: ru или en.")
    public String locale = "ru";

    @ConfigComment({
        "Как написаны тексты в texts/: MINI_MESSAGE (<red>, <bold>), LEGACY (&c), JSON или PLAIN.",
        "Встроенные тексты написаны в MINI_MESSAGE.",
    })
    public MessageFormat textFormat = MessageFormat.MINI_MESSAGE;

    @ConfigComment("Вход: сколько времени даётся и как вводить пароль.")
    public Login login = new Login();

    @ConfigComment("Что нельзя делать, пока игрок не вошёл.")
    public BeforeLogin beforeLogin = new BeforeLogin();

    @ConfigComment("Как выглядит экран входа.")
    @ConfigKey("interface")
    public Interface ui = new Interface();

    @ConfigComment("Как показывать даты, длительности и списки в текстах.")
    public Formats formats = new Formats();

    @ConfigComment("Журналы регистраций, входов и смен пароля.")
    public Logs logs = new Logs();

    public static class Login {
        @ConfigComment("Сколько времени даётся на вход. Не успел — кик.")
        public Duration timeout = Duration.ofMinutes(3);

        @ConfigComment("Сколько времени даётся новичку на регистрацию. 0s — столько же, сколько timeout.")
        public Duration registerTimeout = Duration.ZERO;

        @ConfigComment("Как часто напоминать, что нужно войти. 0s — не напоминать.")
        public Duration remindEvery = Duration.ofSeconds(10);

        @ConfigComment("true — пароль и код 2FA можно просто написать в чат, его никто не увидит. false — только /login и /register.")
        public boolean passwordInChat = true;

        @ConfigComment("Кто-то подбирает пароль: история, предупреждение при входе и в мессенджер. /pnauth security.")
        public PasswordAlerts passwordAlerts = new PasswordAlerts();

        @ConfigComment("Когда выгонять с сервера, не дожидаясь конца времени на вход.")
        public Kick kick = new Kick();
    }

    public static class Kick {
        @ConfigComment({
            "Пароль или код 2FA ввели неверно больше security.yml → attempts.max раз.",
            "Пока идёт блокировка (attempts.lockout), этот ник не пускает на сервер.",
        })
        public boolean onLockout = true;

        @ConfigComment("Вход отклонили кнопкой «Не я» в мессенджере.")
        public boolean onDenied = true;

        @ConfigComment("Вход не подтвердили в мессенджере вовремя. false — вернуть к вводу пароля.")
        public boolean onExpired = true;
    }

    public static class PasswordAlerts {
        @ConfigComment("Вести историю неудачных попыток.")
        public boolean enabled = true;

        @ConfigComment("С какого числа неудачных попыток предупреждать. Отказ «Не я» в мессенджере виден всегда.")
        public int notifyFrom = 3;

        @ConfigComment("Писать в привязанный мессенджер, пока идёт подбор.")
        public boolean messenger = true;

        @ConfigComment("Показывать предупреждение после входа, пока игрок не ответит «Это был я» или не сменит пароль.")
        public boolean onJoin = true;

        @ConfigComment("Сколько записей истории хранить на игрока. 1–100.")
        public int keep = 20;

        @ConfigComment("Не чаще этого писать в мессенджер.")
        public Duration repeatEvery = Duration.ofMinutes(10);

        @ConfigComment("Попытки с одного IP за это время складываются в одну строку истории. 0s — каждая отдельно.")
        public Duration mergeWithin = Duration.ofMinutes(30);
    }

    public static class BeforeLogin {
        @ConfigComment("Запретить чат.")
        public boolean blockChat = true;

        @ConfigComment("Запретить ходить в стороны (на прокси). Вверх-вниз и поворот головы можно.")
        public boolean blockMovement = true;

        @ConfigComment("Команды, которые можно писать до входа, без слеша. Алиасы команд входа добавляются сами.")
        public List<String> allowedCommands = List.of(
            "auth", "pnauth", "register", "reg", "login", "l", "logout",
            "changepassword", "changepass", "totp", "2fa", "status"
        );
    }

    public static class Interface {
        @ConfigComment("Окно входа с полем для пароля (клиенты 1.21.6 и новее).")
        public Dialogs dialogs = new Dialogs();

        @ConfigComment("Вход этапами: здесь поведение, а весь вид (цвета, строки, боссбар, надписи) — steps в texts/login.yml.")
        public Steps steps = new Steps();

        @ConfigComment({
            "Ожидание подтверждения входа в мессенджере: вместо таймера входа. Надписи — verification и",
            "screen.verification в texts/. enabled: false — обычный таймер входа и короткая подсказка.",
        })
        public Waiting waiting = new Waiting();

        @ConfigComment("Сколько самое меньшее держать «Проверяем пароль», чтобы надпись успели увидеть. 0s — сколько идёт проверка.")
        public Duration checkingTime = Duration.ofSeconds(1);

        @ConfigComment("Сколько показывать приветствие до перехода на сервер. 0s — переводить сразу.")
        public Duration welcomeTime = Duration.ofMillis(2500);

        @ConfigComment("Сколько крупная надпись об ошибке стоит на экране после окна входа. 0s — не показывать.")
        public Duration errorTime = Duration.ofSeconds(1);

        @ConfigComment("За сколько крупная надпись плавно гаснет.")
        public Duration fadeTime = Duration.ofMillis(500);

        @ConfigComment("Сколько переливается приветствие после входа.")
        public Duration animationTime = Duration.ofSeconds(5);

        @ConfigComment("Подсказка крупным текстом по центру экрана.")
        public boolean title = false;

        @ConfigComment("Подсказка над хотбаром.")
        public boolean actionbar = false;

        @ConfigComment("Полоса сверху, когда вход этапами выключен. Для этапов — interface.steps.bossbar.")
        public BossBar bossbar = new BossBar();

        @ConfigComment({
            "Гаст из блоков рядом с карточками в чате. Где он есть, решает строка [ghast] в texts/:",
            "[ghast] idle | success | error | urgent. Нет строки — нет гаста.",
        })
        public Ghast ghast = new Ghast();
    }

    public static class Steps {
        @ConfigComment("Столбик этапов в чате. false — прежняя карточка.")
        public boolean enabled = true;

        @ConfigComment({
            "Фигура слева: random — новая на каждый вход, player — своя у каждого ника, daily — меняется каждый день,",
            "season — по времени года, id (ghast, cat) или список через запятую. Все фигуры: /pnauth figures.",
        })
        public String figure = "random";

        @ConfigComment("Пустые строки перед карточкой, чтобы прежняя уезжала вверх. 0–100.")
        public int chatGap = 10;

        @ConfigComment("Как часто присылать карточку заново, чтобы не гасла в чате. 0s — не присылать.")
        public Duration repeatEvery = Duration.ofSeconds(8);

        @ConfigComment("Сколько ошибка держится в карточке, боссбаре и на экране. 0s — как repeat-every.")
        public Duration afterError = Duration.ofSeconds(3);

        @ConfigComment("Когда остаётся столько времени, часы и глаза фигуры становятся оранжевыми.")
        public Duration hurryAt = Duration.ofSeconds(15);

        @ConfigComment("Полоса сверху с этапами и временем. Что на ней написано — steps.bar в texts/login.yml.")
        public StepBar bossbar = new StepBar();

        @ConfigComment("Крупная надпись с текущим действием по центру экрана.")
        public boolean screenTitle = true;

    }

    public static class Waiting {
        @ConfigComment("Показывать отдельный экран ожидания.")
        public boolean enabled = true;

        @ConfigComment("Полоса сверху с названием мессенджера и временем.")
        public boolean bossbar = true;

        @ConfigComment("Цвет: PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE.")
        public String color = "PURPLE";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String overlay = "PROGRESS";

        @ConfigComment("Крупная надпись по центру экрана.")
        public boolean title = true;

        @ConfigComment("Карточка в чате.")
        public boolean chat = true;

        @ConfigComment("Как часто присылать карточку заново, пока ждём ответ, чтобы не уезжала из чата. 0s — только один раз.")
        public Duration repeatEvery = Duration.ofSeconds(8);

        @ConfigComment("Строка-подсказка под этапом («бот прислал вам кнопку»).")
        public boolean showHint = true;

        @ConfigComment("Строка с временем на ответ.")
        public boolean showTime = true;
    }

    public static class StepBar {
        @ConfigComment("Показывать полосу.")
        public boolean enabled = true;

        @ConfigComment("Цвет: PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE.")
        public String color = "BLUE";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String overlay = "PROGRESS";

        @ConfigComment("Желтеть и краснеть, когда время кончается.")
        public boolean dynamicColor = true;

        @ConfigComment("true — полоса растёт, пока идёт время; false — убывает.")
        public boolean fill = true;

        @ConfigComment("Цвет, пока показывается ошибка.")
        public String errorColor = "RED";
    }

    public static class Dialogs {
        @ConfigComment("Показывать окно входа.")
        public boolean enabled = true;

        @ConfigComment("Если окно показать нельзя, входить командами.")
        public boolean fallbackToCommands = true;

        @ConfigComment("Игрок может сам выключить окно для себя.")
        public boolean allowPlayerPreference = true;

        @ConfigComment("С какой версии протокола клиента показывать окно. 771 — 1.21.6.")
        public int minClientProtocol = 771;

        @ConfigComment("После неверного пароля: true — сразу открыть окно снова, false — написать ошибку в чат с кнопкой.")
        public boolean reopenOnFailure = false;
    }

    public static class BossBar {
        @ConfigComment("Показывать полосу.")
        public boolean enabled = false;

        @ConfigComment("Цвет: PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE.")
        public String color = "GREEN";

        @ConfigComment("Деления: PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20.")
        public String overlay = "PROGRESS";

        @ConfigComment("Желтеть и краснеть, когда время кончается.")
        public boolean dynamicColor = true;
    }

    public static class Ghast {
        @ConfigComment("false — гаста нет нигде.")
        public boolean enabled = true;

        @ConfigComment("Рисунок по строкам: X — тело, e — глаза и рот, точка — пусто.")
        public List<String> shape = new ArrayList<>(GhastStyle.DEFAULT.shape());

        @ConfigComment("Цвета тела сверху вниз.")
        public List<String> bodyColors = new ArrayList<>(GhastStyle.DEFAULT.body());

        @ConfigComment("Цвет пустых клеток.")
        public String emptyColor = GhastStyle.DEFAULT.empty();

        @ConfigComment("Цвет глаз и рта для каждого настроения.")
        public Map<String, String> faceColors = new LinkedHashMap<>(Map.of(
            "idle", "#55555C", "success", "#67E8F9", "error", "#E5484D", "urgent", "#F0A020"));
    }

    public static class Formats {
        @ConfigComment("Даты: в /pnauth info, в списке копий базы, у ботов.")
        public DateFormat date = new DateFormat();

        @ConfigComment("Длительности ({duration}): SHORT — 5м 9с, MEDIUM — 5 мин 9 сек, FULL — 5 минут 9 секунд, CLOCK — 05:09.")
        public String duration = "MEDIUM";

        @ConfigComment("Списки ников: «Steve, Alex и Bob».")
        public ListFormat list = new ListFormat();
    }

    public static class DateFormat {
        @ConfigComment("Шаблон Java DateTimeFormatter: dd.MM.yyyy HH:mm, yyyy-MM-dd HH:mm:ss, d MMMM yyyy.")
        public String pattern = "dd.MM.yyyy HH:mm";

        @ConfigComment("Язык месяцев и дней, например ru-RU. Пусто — как locale.")
        public String locale = "";

        @ConfigComment("Часовой пояс, например Europe/Moscow. Пусто — как у машины.")
        public String zone = "";
    }

    public static class ListFormat {
        @ConfigComment("Между элементами. Пусто — «, ».")
        public String separator = "";

        @ConfigComment("Перед последним. Пусто — « и » (« and » для en).")
        public String lastSeparator = "";
    }

    public static class Logs {
        @ConfigComment("Папка журналов внутри папки pnAuth.")
        public String folder = "logs";

        @ConfigComment("Файл больше этого размера (МБ) сжимается в .gz, начинается новый.")
        public int rotateSizeMb = 50;

        @ConfigComment("Регистрации: registrations.log.")
        public LogPart registrations = new LogPart();

        @ConfigComment("Входы любым способом: logins.log.")
        public LogPart logins = new LogPart();

        @ConfigComment("Смены пароля игроком и админом: password-changes.log.")
        public LogPart passwordChanges = new LogPart();
    }

    public static class LogPart {
        @ConfigComment("Писать в файл.")
        public boolean file = true;

        @ConfigComment("Писать в консоль.")
        public boolean console = false;
    }
}
