package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigKey;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageFormat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Editable YAML message schema managed by pnLibrary {@code ConfigScope}.
 *
 * <p>All fields are directly initialized and mapped without reflection for full compile-time safety.
 */
public class AuthMessagesYamlConfig {
    /*
     * Палитра pnCases: белые заголовки, серые подписи, «↳» с мятным значением,
     * кнопки «ЛКМ» с тёплым градиентом. Ошибки красные, предупреждения оранжевые.
     */
    private static final String BRAND_FROM = "#FFB347";
    private static final String BRAND_TO = "#FF772A";
    private static final String ACCENT = "#FFB347";
    private static final String TEXT = "#FFFFFF";
    /** Цвет подписей; GhastCard по нему узнаёт строки-подписи и прячет их в кратком виде. */
    private static final String SOFT = "#C2CBD3";
    private static final String SOFT_DIM = "#69747E";
    private static final String VALUE = "#A7F3D0";
    private static final String COMMAND = "#FFC27A";
    private static final String NAME = "#A7F3D0";
    private static final String OK = "#9EFC65";
    private static final String OK_TO = "#A7F3D0";
    private static final String ERROR = "#FF8A8A";
    private static final String ERROR_TO = "#EB4646";
    private static final String WARN = "#FFB347";
    private static final String WARN_TO = "#FF772A";

    private static final Set<String> CAPTCHA_MESSAGES = Set.of(
            "captcha.question",
            "captcha.map_code",
            "captcha.map_math",
            "captcha.hint_type",
            "captcha.hint_other",
            "captcha.title",
            "captcha.subtitle",
            "captcha.blocked",
            "captcha.attempts_left",
            "captcha.question_code",
            "captcha.question_sequence",
            "captcha.success",
            "captcha.invalid",
            "captcha.expired"
    );
    @ConfigComment("Сообщение при вызове команды игрока из консоли.")
    public String onlyPlayer = "";

    @ConfigComment("Общая ошибка выполнения операции авторизации.")
    public String operationError = "";

    @ConfigComment("Недостаточно прав для выполнения команды.")
    public String noPermission = "";

    @ConfigComment("Команду вызвали раньше кулдауна из commands.yml: {duration}, {seconds}.")
    public String commandCooldown = "";

    @ConfigComment("Указанный игрок не найден.")
    public String playerNotFound = "";

    @ConfigComment("Строки справки по командам авторизации.")
    public List<String> help = List.of();

    @ConfigComment("Справка администратора: /pnauth без аргументов из консоли или у кого есть права.")
    public List<String> adminHelp = List.of();

    @ConfigComment("Шаблоны использования команд для игроков.")
    public Usage usage = new Usage();

    @ConfigComment("Подсказки статуса в ActionBar/BossBar и при входе.")
    public Prompt prompt = new Prompt();

    @ConfigComment("Приветствие в чате при входе на сервер, когда окно авторизации не открылось; плейсхолдер {player}.")
    public Welcome welcome = new Welcome();

    @ConfigComment("Вход этапами (config.yml → interface.steps): name — этап (пройденный просто зеленеет), done — итог у join, short — в боссбаре, hint — подсказка.")
    public Steps steps = new Steps();

    @ConfigComment("Кнопка переключения вида карточек с гастом.")
    public View view = new View();

    @ConfigComment("Привязка Telegram, VK и Discord командой /link; плейсхолдеры {service}, {id}, {code}, {url}, {hint}, {minutes}, {account}, {services}.")
    public Link link = new Link();

    @ConfigComment("Ответы на команды регистрации, входа, смены пароля и 2FA.")
    public Result result = new Result();

    @ConfigComment("Сообщения внешней 2FA-верификации (Telegram, Discord, VK).")
    public Verification verification = new Verification();

    @ConfigComment("Тексты статуса для команды /status.")
    public Status status = new Status();

    @ConfigComment("Сообщения отказов доступа и сетевых ограничений на прокси.")
    public Access access = new Access();

    @ConfigComment("Административные команды (/auth ...).")
    public Admin admin = new Admin();
    public Security security = new Security();

    @ConfigComment("Сообщение кика после команды /logout.")
    public Disconnect logout = new Disconnect();

    @ConfigComment("Сообщение кика после удаления аккаунта (/unregister).")
    public Disconnect unregister = new Disconnect();

    @ConfigComment("Сообщения настройки и подсказок встроенного TOTP.")
    public Totp totp = new Totp();

    @ConfigComment("Тексты диалоговых окон (PacketEvents dialogs).")
    public Dialog dialog = new Dialog();

    @ConfigComment("Напоминания о входе или регистрации.")
    public Reminder reminder = new Reminder();

    @ConfigComment("Сообщение кика при истечении времени авторизации.")
    public Kick kick = new Kick();

    @ConfigComment("Тексты заголовков и индикаторов ожидания.")
    public Display display = new Display();

    @ConfigComment("Сообщения интерактивной капчи.")
    public Captcha captcha = new Captcha();

    @ConfigComment("Вход без пароля: сообщения проверки клиента.")
    public SessionTexts session = new SessionTexts();

    @ConfigComment("Сообщение об успешной авторизации.")
    public Auth auth = new Auth();

    @ConfigComment("Формат объявления для /auth broadcast.")
    public Broadcast broadcast = new Broadcast();

    @ConfigComment("Основные заголовки Title при входе, регистрации и ошибках.")
    public Screen title = new Screen();

    @ConfigComment("Подзаголовки Title при входе, регистрации и ошибках.")
    public Screen subtitle = new Screen();

    @ConfigComment("Служебные сообщения перезагрузки конфигурации.")
    public ConfigSection config = new ConfigSection();

    public static AuthMessagesYamlConfig forLocale(String locale) {
        String normalized = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return "ru".equals(normalized) ? russian() : english();
    }

    /**
     * Встроенные тексты языка, поверх них — тексты из секций texts файлов настроек.
     * Ключи текстов в kebab-case; неизвестные ключи пропускаются.
     */
    public static AuthMessages compose(String locale, Map<String, Object> texts, MessageFormat format) {
        Map<String, Object> values = forLocale(locale).toFlatMap();
        if (texts != null && !texts.isEmpty()) {
            Map<String, String> keys = new java.util.HashMap<>();
            values.keySet().forEach(key -> keys.put(MessageLayout.norm(key), key));
            texts.forEach((key, value) -> {
                String target = key != null ? keys.get(MessageLayout.norm(key)) : null;
                // Скорость можно задать любому экрану, даже если у него нет встроенной.
                if (target == null && key != null && MessageLayout.norm(key).startsWith("screen.")) {
                    target = MessageLayout.norm(key);
                }
                if (target != null && value != null) {
                    values.put(target, value);
                }
            });
        }
        decorateChat(values);
        return AuthMessages.of(values, format).formats(ru.privatenull.pnauth.message.DisplayFormats.defaults(locale));
    }

    public AuthMessages toAuthMessages(MessageFormat format) {
        return AuthMessages.of(toDecoratedFlatMap(), format);
    }

    public Map<String, Object> toDecoratedFlatMap() {
        Map<String, Object> values = toFlatMap();
        decorateChat(values);
        return values;
    }

    /** Adds editable MiniMessage presentation to player-facing text defaults when unbranded. */
    public static boolean decorateChat(Map<String, Object> values) {
        boolean changed = false;
        for (Map.Entry<String, Object> entry : new LinkedHashMap<>(values).entrySet()) {
            String key = entry.getKey();
            if (!(entry.getValue() instanceof String raw)
                    || !chatKey(key)
                    || raw.contains("<")
                    || raw.contains("&")
                    || raw.contains("§")
                    || raw.toLowerCase(Locale.ROOT).contains("pnauth")) {
                continue;
            }
            String decorated;
            if (successKey(key)) {
                decorated = ok(raw);
            } else if (errorKey(key)) {
                decorated = err(raw);
            } else {
                decorated = info(raw);
            }
            values.put(key, decorated);
            changed = true;
        }
        return changed;
    }

    /** Подписи кнопок и подсказок при наведении для одного языка. */
    private record Lang(String insert, String copy) {
    }

    /** Три кадра с бегущими точками; точки встают внутрь цвета строки. */
    private static List<String> dots(String text) {
        int end = text.endsWith(">") && text.lastIndexOf("</") >= 0 ? text.lastIndexOf("</") : text.length();
        return java.util.stream.Stream.of(".", "..", "...")
                .map(dot -> text.substring(0, end) + dot + text.substring(end))
                .toList();
    }

    /** Кадры перелива для title проверки пароля. */
    private static List<String> shimmer(String text) {
        return java.util.stream.IntStream.range(0, 10)
                .mapToObj(i -> "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:" + (i - 5) / 5.0 + "><bold>" + text + "</bold></gradient>")
                .toList();
    }

    private static String c(String color, String text) {
        return "<color:" + color + ">" + text + "</color>";
    }

    private static String grad(String from, String to, String text) {
        return "<gradient:" + from + ":" + to + ">" + text + "</gradient>";
    }

    private static String line(String tone, String icon, String text) {
        return line(tone, icon, TEXT, text);
    }

    private static String line(String tone, String icon, String color, String text) {
        return "  " + c(tone, icon) + "  " + c(color, text);
    }

    private static String ok(String text) {
        return line(OK, "✔", "#EFFFF2", text);
    }

    private static String err(String text) {
        return line(ERROR, "✖", "#FFEDED", text);
    }

    private static String warn(String text) {
        return line(WARN, "⚠", "#FFF4E3", text);
    }

    private static String info(String text) {
        return line(ACCENT, "✦", text);
    }

    /** Значение в тексте: игрок, число, название. */
    private static String v(String text) {
        return c(VALUE, text);
    }

    /** Стрелка между сообщением и тем, что с ним делать. */
    private static String arrow() {
        return " " + c(SOFT_DIM, "↳") + " ";
    }

    /** Жирный заголовок с градиентом. */
    private static String heading(String text) {
        return grad(BRAND_FROM, BRAND_TO, "<bold>" + text + "</bold>");
    }

    /** Клавиша мыши с тёплым градиентом, как в GUI pnCases. */
    private static String mouse(String key) {
        return grad(BRAND_FROM, BRAND_TO, key);
    }

    /** Строка «ЛКМ  действие» внизу подсказки. */
    private static String press(String key, String text) {
        return mouse(key) + "  " + c(TEXT, text);
    }

    /** Подсказка при наведении, как описание предмета: заголовок, подпись и клавиша внизу. */
    private static String hoverCard(String color, String title, String description, String footer) {
        return " " + c(color, "<bold>" + title + "</bold>") + "<newline><newline> " + c(SOFT, description)
                + "<newline><newline> " + footer;
    }

    /** Команда, которую можно нажать: вставляется в чат, при наведении показывает подсказку. */
    private static String cmd(String command, String args, String suggest, String description, Lang l) {
        String body = c(COMMAND, "<underlined>" + command + "</underlined>")
                + (args.isEmpty() ? "" : " " + c(SOFT_DIM, args));
        return "<click:suggest_command:'" + suggest + "'><hover:show_text:'"
                + hoverCard(COMMAND, command, description, l.insert()) + "'>" + body + "</hover></click>";
    }

    /** Значение, которое копируется по нажатию. */
    private static String copy(String value, String color, String title, Lang l) {
        return "<click:copy_to_clipboard:'" + value + "'><hover:show_text:'"
                + hoverCard(color, title, value, l.copy())
                + "'>" + c(color, "<underlined>" + value + "</underlined>") + "</hover></click>";
    }

    private static String usage(String label, String command) {
        return info(c(SOFT, label) + " " + command);
    }

    private static String helpHeader(String title, String subtitle) {
        return "\n  " + heading(title) + "  " + c(SOFT_DIM, subtitle);
    }

    private static String helpLine(String command, String args, String description, String suggest, Lang l) {
        return "  " + c(ACCENT, "▸") + " " + cmd(command, args, suggest, description, l)
                + "  " + c(SOFT, description);
    }

    private static String status(String label, String color, String state) {
        return line(color, "✦", c(SOFT, label) + arrow() + c(color, "<bold>" + state + "</bold>"));
    }

    /** Экран кика: крупный заголовок в цвете состояния, текст и тихая подсказка. */
    private static String screen(String from, String to, String title, String body, String hint) {
        return grad(from, to, "<bold>" + title + "</bold>") + "\n\n"
                + c(TEXT, body) + "\n\n\n"
                + c(SOFT_DIM, hint);
    }

    private static String kickCard(String title, String body, String hint) {
        return screen(ERROR, ERROR_TO, title, body, hint);
    }

    /** Кнопка карточки «ЛКМ  действие»: вставляет команду в чат. */
    private static String action(String key, String insert, String command, String label, String description) {
        return "<click:suggest_command:'" + command + "'><hover:show_text:'"
                + hoverCard(TEXT, label, description, press(key, insert)) + "'> "
                + press(key, label) + "</hover></click>";
    }

    /** Кнопка карточки «ЛКМ  действие» с любым действием: run_command, open_url... */
    private static String button(String click, String key, String footer, String value, String label, String description) {
        return "<click:" + click + ":'" + value + "'><hover:show_text:'"
                + hoverCard(TEXT, label, description, press(key, footer)) + "'> "
                + press(key, label) + "</hover></click>";
    }

    /** Подчёркнутая команда внутри строки, выполняется по нажатию. */
    private static String inline(String command, String label, String description, String footer) {
        return "<click:run_command:'" + command + "'><hover:show_text:'" + hoverCard(TEXT, label, description, footer)
                + "'>" + c(COMMAND, "<underlined>" + label + "</underlined>") + "</hover></click>";
    }

    /** Сообщение в две строки: цветной заголовок и пояснение под ним. */
    private static String note(String from, String to, String title, String hint) {
        return "  " + c(from, "●") + "  " + grad(from, to, "<bold>" + title + "</bold>")
                + "\n     " + c(SOFT_DIM, "↳ ") + c(SOFT, hint);
    }

    /** Кнопка в чате: «[ Подпись ]», при наведении — карточка с описанием и клавишей. */
    private static String pill(String click, String value, String color, String label, String hover) {
        boolean ru = hover.codePoints().anyMatch(ch -> ch >= 0x0400 && ch <= 0x04FF)
                || label.codePoints().anyMatch(ch -> ch >= 0x0400 && ch <= 0x04FF);
        String verb = switch (click) {
            case "open_url" -> ru ? "открыть" : "open";
            case "copy_to_clipboard" -> ru ? "скопировать" : "copy";
            case "suggest_command" -> ru ? "вставить в чат" : "put into chat";
            default -> ru ? "нажать" : "click";
        };
        return "<click:" + click + ":'" + value + "'><hover:show_text:'"
                + hoverCard(color, label, hover, press(ru ? "ЛКМ" : "LMB", verb)) + "'>"
                + c(SOFT_DIM, "[ ") + c(color, label) + c(SOFT_DIM, " ]") + "</hover></click>";
    }

    /** Переключатель вида карточек. */
    private static String link(String label, String description, String footer) {
        return "<click:run_command:'/pnauthmenu view'><hover:show_text:'" + hoverCard(TEXT, label, description, footer)
                + "'>" + c(SOFT, "<underlined>" + label + "</underlined>") + "</hover></click>";
    }

    /** Строка админской сводки: «  Подпись ↳ значение». */
    private static String row(String label, String value) {
        return "  " + c(SOFT, label) + arrow() + value;
    }

    /** Подчёркнутая команда внутри строки, вставляется в чат по нажатию. */
    private static String suggestLink(String command, String label, String description, String footer) {
        return "<click:suggest_command:'" + command + "'><hover:show_text:'" + hoverCard(TEXT, label, description, footer)
                + "'>" + c(COMMAND, "<underlined>" + label + "</underlined>") + "</hover></click>";
    }

    /** Подпись строки карточки. */
    private static String lbl(String text) {
        return " " + c(SOFT, text);
    }

    /** Значение под подписью. */
    private static String val(String text) {
        return " " + c(SOFT_DIM, "↳ ") + c(VALUE, text);
    }

    private static String title(String color, String text) {
        return " " + c(color, "<bold>" + text + "</bold>");
    }

    /** Строки карточки; гаста слева пририсовывает GhastCard. */
    /** Значение под точками: видно только при наведении (чтобы не светить на стриме и скриншотах). */
    private static String secret(String mask, String title, String value) {
        return "<hover:show_text:' " + c(SOFT, title) + "<newline><newline> " + c(VALUE, value) + "'>"
                + c(SOFT_DIM, mask) + "</hover>";
    }

    private static String cardText(String... lines) {
        return String.join("\n", lines);
    }

    private static void problem(Problem problem, String text, String advice) {
        problem.text = text;
        problem.advice = advice;
    }

    private static void problem(Map<String, Object> m, String key, Problem problem) {
        m.put("steps.error." + key + ".text", problem.text);
        m.put("steps.error." + key + ".advice", problem.advice);
    }

    private static void step(Step step, String name, String done, String shortName, String hint, String hintCommand) {
        step.name = name;
        step.done = done;
        step.shortName = shortName;
        step.hint = hint;
        step.hintCommand = hintCommand;
    }

    private static String passwordHover(String label, String revealTitle, String warning) {
        return "<hover:show_text:' " + c(TEXT, "<bold>" + revealTitle + "</bold>") + "<newline><newline> "
                + c(SOFT_DIM, "↳ ") + c(VALUE, "<bold>{password}</bold>") + "<newline><newline> " + c(WARN, warning) + "'>"
                + c(VALUE, "<underlined>" + label + "</underlined>") + "</hover>";
    }

    /**
     * Прошлые сборки держали рисунок прямо в тексте карточки. Такие значения из старого файла
     * заменяются встроенными, иначе старый замок рисуется рядом с гастом.
     */
    void replaceOutdatedCards(AuthMessagesYamlConfig defaults) {
        welcome.unregistered = fresh(welcome.unregistered, defaults.welcome.unregistered);
        welcome.unauthenticated = fresh(welcome.unauthenticated, defaults.welcome.unauthenticated);
        auth.registered = fresh(auth.registered, defaults.auth.registered);
        auth.wrongPassword = fresh(auth.wrongPassword, defaults.auth.wrongPassword);
        auth.passwordsMismatch = fresh(auth.passwordsMismatch, defaults.auth.passwordsMismatch);
        auth.passwordFormat = fresh(auth.passwordFormat, defaults.auth.passwordFormat);
        auth.locked = fresh(auth.locked, defaults.auth.locked);
        reminder.urgent = fresh(reminder.urgent, defaults.reminder.urgent);
        if (!view.toCompact.contains("ЛКМ") && !view.toCompact.contains("LMB")) {
            view.toCompact = defaults.view.toCompact;
        }
        if (!view.toFull.contains("ЛКМ") && !view.toFull.contains("LMB")) {
            view.toFull = defaults.view.toFull;
        }
        if (admin.usage != null && !admin.usage.contains("figures|unlink|unlock")) {
            admin.usage = defaults.admin.usage;
        }
        // Привязка прошлой сборки была только для Telegram.
        if (link.code != null && !link.code.contains("{service}")) {
            link.code = defaults.link.code;
            link.confirm = defaults.link.confirm;
            link.done = defaults.link.done;
            link.waiting = defaults.link.waiting;
            link.statusLinked = defaults.link.statusLinked;
            link.statusFree = defaults.link.statusFree;
            link.disabled = defaults.link.disabled;
            link.starting = defaults.link.starting;
            link.noPending = defaults.link.noPending;
            link.removed = defaults.link.removed;
            link.notLinked = defaults.link.notLinked;
            link.usage = defaults.link.usage;
            link.kicked = defaults.link.kicked;
        }
        // Боссбар прошлой сборки.
        if (display.bossbar != null && display.bossbar.contains("{time}") && display.bossbar.contains("·")) {
            display.bossbar = defaults.display.bossbar;
        }
    }

    /** Карточки прошлых сборок были без строк «↳»: их заменяем встроенными. */
    private static String fresh(String card, String defaults) {
        return card == null || !card.contains("↳") ? defaults : card;
    }

    private static boolean chatKey(String key) {
        return "only-player".equals(key)
                || "operation-error".equals(key)
                || "no-permission".equals(key)
                || "command-cooldown".equals(key)
                || "player-not-found".equals(key)
                || "auth.success".equals(key)
                || key.startsWith("usage.")
                || key.startsWith("prompt.")
                || key.startsWith("result.")
                || key.startsWith("status.")
                || key.startsWith("access.")
                || key.startsWith("admin.")
                || key.startsWith("reminder.")
                || CAPTCHA_MESSAGES.contains(key)
                || key.endsWith(".disconnect");
    }

    private static boolean successKey(String key) {
        return key.contains("success")
                || key.endsWith(".authenticated")
                || key.endsWith(".enabled")
                || key.endsWith(".disabled")
                || key.endsWith(".updated");
    }

    private static boolean errorKey(String key) {
        return key.contains("error")
                || key.contains("invalid")
                || key.contains("denied")
                || key.contains("locked")
                || key.contains("expired")
                || key.contains("too_many")
                || key.contains("too-many")
                || "no-permission".equals(key)
                || "player-not-found".equals(key);
    }

    public Map<String, Object> toFlatMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("only-player", onlyPlayer);
        m.put("operation-error", operationError);
        m.put("no-permission", noPermission);
        m.put("command-cooldown", commandCooldown);
        m.put("player-not-found", playerNotFound);
        m.put("help", help);

        m.put("usage.register", usage.register);
        m.put("usage.register-single", usage.registerSingle);
        m.put("usage.login", usage.login);
        m.put("usage.logout", usage.logout);
        m.put("usage.changepassword", usage.changepassword);
        m.put("usage.status", usage.status);
        m.put("usage.totp", usage.totp);
        m.put("usage.unregister", usage.unregister);
        m.put("usage.premium", usage.premium);
        m.put("usage.ui", usage.ui);

        m.put("prompt.unregistered", prompt.unregistered);
        m.put("prompt.unauthenticated", prompt.unauthenticated);
        m.put("prompt.authenticated", prompt.authenticated);
        m.put("prompt.not_loaded", prompt.notLoaded);
        m.put("prompt.totp_pending", prompt.totpPending);
        m.put("prompt.how_chat_register", prompt.howChatRegister);
        m.put("prompt.how_chat_login", prompt.howChatLogin);
        m.put("prompt.how_command_register", prompt.howCommandRegister);
        m.put("prompt.how_command_login", prompt.howCommandLogin);
        m.put("prompt.repeat_password", prompt.repeatPassword);

        m.put("steps.greeting", steps.greeting);
        m.put("steps.time", steps.time);
        m.put("steps.welcome_new", steps.welcomeNew);
        m.put("steps.welcome_back", steps.welcomeBack);
        problem(m, "wrong_password", steps.error.wrongPassword);
        problem(m, "locked", steps.error.locked);
        problem(m, "passwords_mismatch", steps.error.passwordsMismatch);
        problem(m, "password_format", steps.error.passwordFormat);
        problem(m, "password_name", steps.error.passwordName);
        problem(m, "password_common", steps.error.passwordCommon);
        problem(m, "password_leaked", steps.error.passwordLeaked);
        problem(m, "password_only_digits", steps.error.passwordOnlyDigits);
        problem(m, "password_needs_digits", steps.error.passwordNeedsDigits);
        problem(m, "password_needs_letters", steps.error.passwordNeedsLetters);
        problem(m, "totp_invalid", steps.error.totpInvalid);
        m.put("steps.bar.text", steps.bar.text);
        m.put("steps.bar.parts.done", steps.bar.parts.done);
        m.put("steps.bar.parts.current", steps.bar.parts.current);
        m.put("steps.bar.parts.later", steps.bar.parts.later);
        m.put("steps.bar.parts.separator", steps.bar.parts.separator);
        m.put("steps.bar.parts.time", steps.bar.parts.time);
        m.put("steps.bar.parts.time_hurry", steps.bar.parts.timeHurry);
        m.put("steps.bar.error", steps.bar.error);
        m.put("steps.card.done", steps.card.done);
        m.put("steps.card.current", steps.card.current);
        m.put("steps.card.failed", steps.card.failed);
        m.put("steps.card.later", steps.card.later);
        m.put("steps.card.hint", steps.card.hint);
        m.put("steps.card.error", steps.card.error);
        m.put("steps.card.advice", steps.card.advice);
        m.put("steps.card.result", steps.card.result);
        m.put("steps.card.result_hint", steps.card.resultHint);
        m.put("steps.card.time", steps.card.time);
        m.put("steps.card.time_hurry", steps.card.timeHurry);
        m.put("steps.screen.title", steps.screen.title);
        m.put("steps.screen.subtitle", steps.screen.subtitle);
        m.put("steps.screen.error_title", steps.screen.errorTitle);
        m.put("steps.screen.error_subtitle", steps.screen.errorSubtitle);
        m.put("steps.register.name", steps.register.name);
        m.put("steps.register.done", steps.register.done);
        m.put("steps.register.short", steps.register.shortName);
        m.put("steps.register.hint", steps.register.hint);
        m.put("steps.register.hint_command", steps.register.hintCommand);
        m.put("steps.repeat.name", steps.repeat.name);
        m.put("steps.repeat.done", steps.repeat.done);
        m.put("steps.repeat.short", steps.repeat.shortName);
        m.put("steps.repeat.hint", steps.repeat.hint);
        m.put("steps.repeat.hint_command", steps.repeat.hintCommand);
        m.put("steps.login.name", steps.login.name);
        m.put("steps.login.done", steps.login.done);
        m.put("steps.login.short", steps.login.shortName);
        m.put("steps.login.hint", steps.login.hint);
        m.put("steps.login.hint_command", steps.login.hintCommand);
        m.put("steps.totp.name", steps.totp.name);
        m.put("steps.totp.done", steps.totp.done);
        m.put("steps.totp.short", steps.totp.shortName);
        m.put("steps.totp.hint", steps.totp.hint);
        m.put("steps.totp.hint_command", steps.totp.hintCommand);
        m.put("steps.join.name", steps.join.name);
        m.put("steps.join.done", steps.join.done);
        m.put("steps.join.short", steps.join.shortName);
        m.put("steps.join.hint", steps.join.hint);
        m.put("steps.join.hint_command", steps.join.hintCommand);
        m.put("welcome.unregistered", welcome.unregistered);
        m.put("welcome.unauthenticated", welcome.unauthenticated);

        m.put("result.success", result.success);
        m.put("result.already_registered", result.alreadyRegistered);
        m.put("result.username_taken", result.usernameTaken);
        m.put("result.invalid_username", result.invalidUsername);
        m.put("result.not_registered", result.notRegistered);
        m.put("result.already_authenticated", result.alreadyAuthenticated);
        m.put("result.not_authenticated", result.notAuthenticated);
        m.put("result.not_joined", result.notJoined);
        m.put("result.invalid_password", result.invalidPassword);
        m.put("result.passwords_do_not_match", result.passwordsDoNotMatch);
        m.put("result.invalid_password_format", result.invalidPasswordFormat);
        m.put("result.password_contains_username", result.passwordContainsUsername);
        m.put("result.password_too_common", result.passwordTooCommon);
        m.put("result.password_leaked", result.passwordLeaked);
        m.put("result.password_only_digits", result.passwordOnlyDigits);
        m.put("result.password_needs_digits", result.passwordNeedsDigits);
        m.put("result.password_needs_letters", result.passwordNeedsLetters);
        m.put("result.too_many_attempts", result.tooManyAttempts);
        m.put("result.locked_out", result.lockedOut);
        m.put("result.checking", result.checking);
        m.put("result.totp_required", result.totpRequired);
        m.put("result.totp_invalid", result.totpInvalid);
        m.put("result.totp_already_enabled", result.totpAlreadyEnabled);
        m.put("result.totp_not_enabled", result.totpNotEnabled);
        m.put("result.totp_enabled", result.totpEnabled);
        m.put("result.totp_disabled", result.totpDisabled);
        m.put("result.totp_setup_required", result.totpSetupRequired);
        m.put("result.recovery_code_invalid", result.recoveryCodeInvalid);
        m.put("result.dialog_preference_updated", result.dialogPreferenceUpdated);
        m.put("result.dialog_preference_disabled", result.dialogPreferenceDisabled);
        m.put("result.operation_denied", result.operationDenied);
        m.put("result.additional_verification_required", result.additionalVerificationRequired);

        m.put("security.alert", security.alert);
        m.put("security.alert_hidden", security.alertHidden);
        m.put("security.line_hidden", security.lineHidden);
        m.put("security.line_seen_hidden", security.lineSeenHidden);
        m.put("security.reveal", security.reveal);
        m.put("security.conceal", security.conceal);
        m.put("security.shown", security.shown);
        m.put("security.hidden", security.hidden);
        m.put("security.header", security.header);
        m.put("security.line", security.line);
        m.put("security.line_seen", security.lineSeen);
        m.put("security.actions", security.actions);
        m.put("security.empty", security.empty);
        m.put("security.acknowledged", security.acknowledged);
        m.put("security.unknown_player", security.unknownPlayer);
        m.put("security.password", security.password);
        m.put("security.code", security.code);
        m.put("security.denied", security.denied);
        m.put("verification.approved", verification.approved);
        m.put("verification.denied", verification.denied);
        m.put("verification.bar", verification.bar);
        m.put("verification.heading", verification.heading);
        m.put("verification.password", verification.password);
        m.put("verification.step", verification.step);
        m.put("verification.hint", verification.hint);
        m.put("verification.time", verification.time);
        m.put("verification.still_waiting", verification.stillWaiting);
        m.put("verification.rejected", verification.rejected);
        m.put("verification.expired", verification.expired);

        m.put("status.authenticated", status.authenticated);
        m.put("status.unauthenticated", status.unauthenticated);
        m.put("status.unregistered", status.unregistered);
        m.put("status.not_loaded", status.notLoaded);

        m.put("access.blocked", access.blocked);
        m.put("access.auth_server_missing", access.authServerMissing);
        m.put("access.database", access.database);
        m.put("access.already_online", access.alreadyOnline);
        m.put("access.ip_online_limit", access.ipOnlineLimit);
        m.put("access.ip_registered_limit", access.ipRegisteredLimit);
        m.put("access.ip_registered_limit_accounts", access.ipRegisteredLimitAccounts);
        m.put("access.backend_missing", access.backendMissing);
        m.put("access.backend_old_client", access.backendOldClient);
        m.put("access.backend_new_client", access.backendNewClient);
        m.put("access.backend_full", access.backendFull);
        m.put("access.backend_refused", access.backendRefused);
        m.put("access.banned", access.banned);
        m.put("access.rejoin_delay", access.rejoinDelay);
        m.put("access.locked", access.locked);
        m.put("access.frozen", access.frozen);
        m.put("access.invalid_name", access.invalidName);
        m.put("access.wrong_name_case", access.wrongNameCase);

        m.put("admin.usage", admin.usage);
        m.put("admin.commands.unlink", admin.commands.unlink);
        m.put("admin.unlink.nothing", admin.unlink.nothing);
        m.put("admin.unlink.entry", admin.unlink.entry);
        m.put("admin.unlink.done", admin.unlink.done);
        m.put("admin.commands.unregister", admin.commands.unregister);
        m.put("admin.commands.changepassword", admin.commands.changepassword);
        m.put("admin.commands.forcelogin", admin.commands.forcelogin);
        m.put("admin.commands.forceregister", admin.commands.forceregister);
        m.put("admin.commands.forcepremium", admin.commands.forcepremium);
        m.put("admin.commands.migrate", admin.commands.migrate);
        m.put("admin.commands.broadcast", admin.commands.broadcast);
        m.put("admin.unregister.success", admin.unregister.success);
        m.put("admin.changepassword.success", admin.changepassword.success);
        m.put("admin.forcelogin.success", admin.forcelogin.success);
        m.put("admin.forceregister.success", admin.forceregister.success);
        m.put("admin.forcepremium.success", admin.forcepremium.success);
        m.put("admin.migrate.success", admin.migrate.success);
        m.put("admin.migrate.error", admin.migrate.error);
        m.put("admin.broadcast.success", admin.broadcast.success);
        m.put("admin.commands.info", admin.commands.info);
        m.put("admin.commands.ip", admin.commands.ip);
        m.put("admin.commands.backup", admin.commands.backup);
        m.put("admin.commands.unlock", admin.commands.unlock);
        m.put("admin.info.header", admin.info.header);
        m.put("admin.info.state_authenticated", admin.info.stateAuthenticated);
        m.put("admin.info.state_waiting", admin.info.stateWaiting);
        m.put("admin.info.state_offline", admin.info.stateOffline);
        m.put("admin.info.uuid", admin.info.uuid);
        m.put("admin.info.registered", admin.info.registered);
        m.put("admin.info.last_login", admin.info.lastLogin);
        m.put("admin.info.protection", admin.info.protection);
        m.put("admin.info.links", admin.info.links);
        m.put("admin.info.same_ip", admin.info.sameIp);
        m.put("admin.info.blocks", admin.info.blocks);
        m.put("admin.info.actions", admin.info.actions);
        m.put("admin.info.yes", admin.info.yes);
        m.put("admin.info.no", admin.info.no);
        m.put("admin.info.on", admin.info.on);
        m.put("admin.info.off", admin.info.off);
        m.put("admin.info.never", admin.info.never);
        m.put("admin.info.none", admin.info.none);
        m.put("admin.ip.header", admin.ip.header);
        m.put("admin.ip.entry", admin.ip.entry);
        m.put("admin.ip.registered_here", admin.ip.registeredHere);
        m.put("admin.ip.logged_here", admin.ip.loggedHere);
        m.put("admin.ip.both", admin.ip.both);
        m.put("admin.ip.empty", admin.ip.empty);
        m.put("admin.alts.registered", admin.alts.registered);
        m.put("admin.alts.blocked", admin.alts.blocked);
        m.put("admin.alts.on", admin.alts.on);
        m.put("admin.alts.off", admin.alts.off);
        m.put("admin.commands.limbo", admin.commands.limbo);
        m.put("admin.limbo.status", admin.limbo.status);
        m.put("admin.limbo.off", admin.limbo.off);
        m.put("admin.limbo.restarting", admin.limbo.restarting);
        m.put("admin.files.header", admin.files.header);
        m.put("admin.files.texts", admin.files.texts);
        m.put("admin.files.line", admin.files.line);
        m.put("admin.files.missing", admin.files.missing);
        m.put("admin.unlock.done", admin.unlock.done);
        m.put("admin.unlock.nothing", admin.unlock.nothing);
        m.put("admin.freeze.frozen", admin.freeze.frozen);
        m.put("admin.freeze.unfrozen", admin.freeze.unfrozen);
        m.put("admin.freeze.not_frozen", admin.freeze.notFrozen);
        m.put("admin.freeze.usage", admin.freeze.usage);
        m.put("admin.unlock.rejoin", admin.unlock.rejoin);
        m.put("admin.unlock.lockout", admin.unlock.lockout);
        m.put("admin.unlock.ban", admin.unlock.ban);
        m.put("admin.unlock.captcha", admin.unlock.captcha);
        m.put("admin.unlock.captcha_entry", admin.unlock.captchaEntry);
        m.put("admin.backup.created", admin.backup.created);
        m.put("admin.backup.header", admin.backup.header);
        m.put("admin.backup.entry", admin.backup.entry);
        m.put("admin.backup.empty", admin.backup.empty);
        m.put("admin.backup.restored", admin.backup.restored);
        m.put("admin.backup.not_found", admin.backup.notFound);
        m.put("admin.backup.error", admin.backup.error);
        m.put("admin.backup.disabled", admin.backup.disabled);
        m.put("admin-help", adminHelp);

        m.put("logout.disconnect", logout.disconnect);
        m.put("unregister.disconnect", unregister.disconnect);

        m.put("totp.secret", totp.secret);
        m.put("totp.uri", totp.uri);
        m.put("totp.recovery", totp.recovery);
        m.put("totp.confirm", totp.confirm);

        m.put("dialog.error", dialog.error);
        m.put("dialog.register.title", dialog.register.title);
        m.put("dialog.register.description", dialog.register.description);
        m.put("dialog.register.password", dialog.register.password);
        m.put("dialog.register.repeat", dialog.register.repeat);
        m.put("dialog.register.button", dialog.register.button);
        m.put("dialog.login.title", dialog.login.title);
        m.put("dialog.login.description", dialog.login.description);
        m.put("dialog.login.password", dialog.login.password);
        m.put("dialog.login.button", dialog.login.button);

        m.put("reminder.login", reminder.login);
        m.put("reminder.register", reminder.register);
        m.put("kick.timeout", kick.timeout);
        m.put("kick.locked", kick.locked);
        m.put("kick.frozen", kick.frozen);
        m.put("kick.denied", kick.denied);
        m.put("kick.expired", kick.expired);

        m.put("screen.processing.speed", 2);
        m.put("screen.processing.title", title.processingFrames);
        m.put("screen.processing.subtitle-speed", 8);
        m.put("screen.processing.subtitle", dots(subtitle.processing));
        m.put("screen.processing-code.speed", 2);
        m.put("screen.processing-code.title", title.processingCodeFrames);
        m.put("screen.processing-code.subtitle-speed", 8);
        m.put("screen.processing-code.subtitle", dots(subtitle.processingCode));
        m.put("screen.login-success.title", title.login.success);
        m.put("screen.login-success.subtitle", subtitle.login.success);
        m.put("screen.register-success.title", title.register.success);
        m.put("screen.register-success.subtitle", subtitle.register.success);
        m.put("screen.error.title", title.error);
        m.put("screen.error.subtitle", subtitle.error);
        m.put("screen.waiting.title", display.title);
        m.put("screen.waiting.subtitle", display.subtitle);
        m.put("screen.captcha.title", captcha.title);
        m.put("screen.captcha.subtitle", captcha.subtitle);
        m.put("screen.verification.title", verification.waitingTitle);
        m.put("screen.verification.subtitle", verification.waitingSubtitle);
        m.put("display.actionbar", display.actionbar);
        m.put("display.bossbar", display.bossbar);
        m.put("display.bossbar-register", display.bossbarRegister);
        m.put("display.bossbar-login", display.bossbarLogin);

        m.put("captcha.question", captcha.question);
        m.put("captcha.map_code", captcha.mapCode);
        m.put("captcha.map_math", captcha.mapMath);
        m.put("captcha.hint_type", captcha.hintType);
        m.put("captcha.hint_other", captcha.hintOther);
        m.put("captcha.blocked", captcha.blocked);
        m.put("captcha.attempts_left", captcha.attemptsLeft);
        m.put("captcha.question_code", captcha.questionCode);
        m.put("captcha.question_sequence", captcha.questionSequence);
        m.put("captcha.success", captcha.success);
        m.put("captcha.invalid", captcha.invalid);
        m.put("captcha.expired", captcha.expired);
        m.put("captcha.retry", captcha.retry);

        m.put("session.restored", session.restored);
        m.put("session.client_changed", session.clientChanged);
        m.put("session.client_totp", session.clientTotp);
        m.put("auth.success", auth.success);
        m.put("auth.registered", auth.registered);
        m.put("auth.wrong_password", auth.wrongPassword);
        m.put("auth.passwords_mismatch", auth.passwordsMismatch);
        m.put("auth.password_name", auth.passwordName);
        m.put("auth.password_common", auth.passwordCommon);
        m.put("auth.password_leaked", auth.passwordLeaked);
        m.put("auth.password_leaked_login", auth.passwordLeakedLogin);
        m.put("auth.password_only_digits", auth.passwordOnlyDigits);
        m.put("auth.password_needs_digits", auth.passwordNeedsDigits);
        m.put("auth.password_needs_letters", auth.passwordNeedsLetters);
        m.put("auth.password_format", auth.passwordFormat);
        m.put("auth.locked", auth.locked);
        m.put("reminder.urgent", reminder.urgent);
        m.put("view.to_compact", view.toCompact);
        m.put("view.to_full", view.toFull);
        m.put("view.saved", view.saved);
        m.put("link.code", link.code);
        m.put("link.confirm", link.confirm);
        m.put("link.done", link.done);
        m.put("link.waiting", link.waiting);
        m.put("link.status_linked", link.statusLinked);
        m.put("link.status_free", link.statusFree);
        m.put("link.status_locked", link.statusLocked);
        m.put("link.unlink_in_bot", link.unlinkInBot);
        m.put("link.unlink_by_admin", link.unlinkByAdmin);
        m.put("link.disabled", link.disabled);
        m.put("link.starting", link.starting);
        m.put("link.no_pending", link.noPending);
        m.put("link.denied", link.denied);
        m.put("link.cancelled", link.cancelled);
        m.put("link.removed", link.removed);
        m.put("link.reminder", link.reminder);
        m.put("link.required_server", link.requiredServer);
        m.put("link.not_linked", link.notLinked);
        m.put("link.usage", link.usage);
        m.put("link.kicked", link.kicked);
        m.put("broadcast.message", broadcast.message);



        m.put("config.reload.success", config.reload.success);
        m.put("config.reload.invalid", config.reload.invalid);
        m.put("config.reload.failed", config.reload.failed);
        m.put("config.reload.restart-required", config.reload.restartRequired);
        return m;
    }

    private static AuthMessagesYamlConfig english() {
        AuthMessagesYamlConfig c = new AuthMessagesYamlConfig();
        Lang l = new Lang(press("LMB", "Insert into chat"), press("LMB", "Copy"));
        String use = "Usage:";

        c.onlyPlayer = err("This command is available only to players.");
        c.operationError = err("The authentication operation could not be completed.");
        c.noPermission = err("You do not have permission.");
        c.commandCooldown = warn("Not so fast, try again in " + v("{duration}") + ".");
        c.playerNotFound = err("Player not found.");
        c.help = List.of(
                helpHeader("Account commands", "click to insert"),
                helpLine("/register", "<password> <repeat>", "create an account", "/register ", l),
                helpLine("/login", "<password>", "sign in", "/login ", l),
                helpLine("/logout", "", "end the session", "/logout", l),
                helpLine("/changepassword", "<old> <new>", "change password", "/changepassword ", l),
                helpLine("/totp", "<enable|verify|disable>", "two-factor protection", "/totp ", l),
                helpLine("/status", "", "account status", "/status", l),
                " " + arrow() + c(SOFT, "Click a command to insert it into chat")
        );

        c.usage.register = usage(use, cmd("/register", "<password> <repeat>", "/register ", "Create an account", l));
        c.usage.registerSingle = usage(use, cmd("/register", "<password>", "/register ", "Create an account", l));
        c.usage.login = usage(use, cmd("/login", "<password>", "/login ", "Sign in to your account", l));
        c.usage.logout = usage(use, cmd("/logout", "", "/logout", "End the current session", l));
        c.usage.changepassword = usage(use, cmd("/changepassword", "<old> <new>", "/changepassword ", "Change your password", l));
        c.usage.status = usage(use, cmd("/status", "", "/status", "Show account status", l));
        c.usage.totp = usage(use, cmd("/totp", "enable <password> | verify <code> | disable <password> <code>", "/totp ", "Two-factor protection", l));
        c.usage.unregister = usage(use, cmd("/unregister", "<password>", "/unregister ", "Delete your account", l));
        c.usage.premium = usage(use, cmd("/premium", "", "/premium", "Toggle premium login", l));
        c.usage.ui = usage(use, cmd("/auth ui", "<auto|on|off>", "/auth ui ", "Login window mode", l));

        c.prompt.unregistered = info("Account is not registered" + arrow() + cmd("/register", "<password> <repeat>", "/register ", "Create an account", l));
        c.prompt.unauthenticated = info("Enter your password" + arrow() + cmd("/login", "<password>", "/login ", "Sign in to your account", l));
        c.prompt.authenticated = ok("You are authenticated.");
        c.prompt.notLoaded = warn("Your profile is still loading, try again in a moment.");
        c.prompt.totpPending = info("Enter your 2FA code" + arrow() + cmd("/totp verify", "<code>", "/totp verify ", "Confirm two-factor code", l));

        c.result.success = ok("Done.");
        c.result.alreadyRegistered = warn("This account is already registered.");
        c.result.usernameTaken = err("This username is already taken.");
        c.result.invalidUsername = err("The username is invalid.");
        c.result.notRegistered = err("The account is not registered.");
        c.result.alreadyAuthenticated = warn("You are already authenticated.");
        c.result.notAuthenticated = err("Log in first.");
        c.result.notJoined = warn("Your profile is not loaded yet, try again in a moment.");
        c.result.invalidPassword = err("Invalid password.");
        c.result.passwordsDoNotMatch = err("Passwords do not match.");
        c.result.invalidPasswordFormat = err("The password length is invalid.");
        c.result.passwordContainsUsername = err("The password must not contain your name.");
        c.result.passwordTooCommon = err("The password is too simple, choose a harder one.");
        c.result.passwordLeaked = err("This password is in public breach lists, choose another one.");
        c.result.passwordOnlyDigits = err("The password can't be digits only, add letters.");
        c.result.passwordNeedsDigits = err("The password needs more digits.");
        c.result.passwordNeedsLetters = err("The password needs more letters.");
        c.result.tooManyAttempts = err("Too many login attempts.");
        c.result.lockedOut = err("Login is temporarily locked. Try again later.");
        c.result.checking = info("Still checking, one moment.");
        c.result.totpRequired = info("Enter your two-factor code" + arrow() + cmd("/totp verify", "<code>", "/totp verify ", "Confirm two-factor code", l));
        c.result.totpInvalid = err("Invalid two-factor code.");
        c.result.totpAlreadyEnabled = warn("Two-factor protection is already enabled.");
        c.result.totpNotEnabled = err("Two-factor protection is not enabled.");
        c.result.totpEnabled = ok("Two-factor protection " + c(OK, "enabled") + c(TEXT, "."));
        c.result.totpDisabled = ok("Two-factor protection " + c(ERROR, "disabled") + c(TEXT, "."));
        c.result.totpSetupRequired = warn("Start setup first" + arrow() + cmd("/totp enable", "<password>", "/totp enable ", "Start two-factor setup", l));
        c.result.recoveryCodeInvalid = err("Invalid recovery code.");
        c.result.dialogPreferenceUpdated = ok("Login window preference updated.");
        c.result.dialogPreferenceDisabled = err("Players cannot change the login window preference.");
        c.result.operationDenied = err("This operation was denied by a security policy.");
        c.result.additionalVerificationRequired = info(c(COMMAND, "Additional verification required") + arrow() + c(SOFT, "check the linked service"));

        c.verification.waitingTitle = heading("Confirm your login");
        c.verification.waitingSubtitle = c(SOFT, "Open") + " " + c(VALUE, "<bold>{provider}</bold>") + " " + c(SOFT, "and press confirm");
        c.security.alert = cardText("", "  " + c("#FF8A8A", "●") + "  " + grad("#FF8A8A", "#FF5C7A", "<bold>Someone tried to get into your account</bold>"),
                "     " + c(SOFT, "wrong attempts: {count}  •  last: {date}"),
                "     " + c(SOFT_DIM, "↳ IP ") + c(VALUE, "{ip}") + "  " + pill("run_command", "/pnauth security hide", "#94A3B8", "🔒 Hide", "Date and IP show on hover only. Remembered"), "",
                "     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Change password", "Type your old and new password") + " " + pill("run_command", "/pnauth security", "#67E8F9", "☰ History", "Who tried and when") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ That was me", "Stop reminding about these attempts"), "");
        c.security.alertHidden = cardText("", "  " + c("#FF8A8A", "●") + "  " + grad("#FF8A8A", "#FF5C7A", "<bold>Someone tried to get into your account</bold>"),
                "     " + c(SOFT, "wrong attempts: {count}  •  last: ") + secret("••.•• ••:••", "When", "{date}"),
                "     " + c(SOFT_DIM, "↳ IP ") + secret("•••.•••.•••", "From where", "{ip}") + "  " + pill("run_command", "/pnauth security show", "#C4B5FD", "👁 Show", "Date and IP stay visible. Remembered"), "",
                "     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Change password", "Type your old and new password") + " " + pill("run_command", "/pnauth security", "#67E8F9", "☰ History", "Who tried and when") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ That was me", "Stop reminding about these attempts"), "");
        c.security.lineHidden = "  " + c("#FF8A8A", "●") + " " + secret("••.•• ••:••", "When", "{date}") + c(SOFT_DIM, "  ") + c(SOFT, "{what} ×{count}") + c(SOFT_DIM, "  IP ") + secret("•••.•••", "From where", "{ip}");
        c.security.lineSeenHidden = "  " + c(SOFT_DIM, "• ") + secret("••.•• ••:••", "When", "{date}") + c(SOFT_DIM, "  {what} ×{count}  IP ") + secret("•••.•••", "From where", "{ip}");
        c.security.reveal = "     " + pill("run_command", "/pnauth security show", "#C4B5FD", "👁 Show", "Date and IP stay visible. Remembered");
        c.security.conceal = "     " + pill("run_command", "/pnauth security hide", "#94A3B8", "🔒 Hide", "Date and IP show on hover only. Remembered");
        c.security.shown = ok("Date and IP are now always visible.");
        c.security.hidden = ok("Date and IP are hidden, hover to see them.");
        c.security.header = "\n  " + heading("Login attempts");
        c.security.line = "  " + c("#FF8A8A", "●") + " " + c(VALUE, "{date}") + c(SOFT_DIM, "  ") + c(SOFT, "{what} ×{count}") + c(SOFT_DIM, "  IP {ip}");
        c.security.lineSeen = "  " + c(SOFT_DIM, "• {date}  {what} ×{count}  IP {ip}");
        c.security.actions = "\n     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Change password", "Type your old and new password") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ That was me", "Stop reminding about these attempts");
        c.security.empty = ok("No failed attempts. Your account is calm.");
        c.security.acknowledged = ok("Noted. No more reminders.");
        c.security.unknownPlayer = err("No such account.");
        c.security.password = "wrong password";
        c.security.code = "wrong 2FA code";
        c.security.denied = "rejected in messenger";
        c.verification.approved = ok("Login confirmed. " + c(NAME, "Welcome!"));
        c.verification.denied = err("Confirmation denied" + arrow() + c(SOFT, "{reason}"));
        c.verification.bar = c("#C4B5FD", "Confirm the login in <bold>{service}</bold>") + c(SOFT_DIM, "  •  ") + c(VALUE, "{time}");
        c.verification.heading = grad("#67E8F9", "#A78BFA", "<bold>Almost there</bold>");
        c.verification.password = "Password";
        c.verification.step = "Confirm in {service}";
        c.verification.hint = "the bot has sent you a button";
        c.verification.time = "time to answer: {time}";
        c.verification.stillWaiting = note("#67E8F9", "#A78BFA", "Already waiting for {service}", "the request is in the bot, no need to repeat the password");
        c.verification.rejected = note("#FF8A8A", "#FF5C7A", "Login rejected in {service}", "if that was not you, change your password");
        c.verification.expired = note("#FFB347", "#FF772A", "Time to confirm is over", "enter the password again to get a new request");

        c.status.authenticated = status("Status", OK, "✔ authenticated");
        c.status.unauthenticated = status("Status", WARN, "login required");
        c.status.unregistered = status("Status", COMMAND, "registration required");
        c.status.notLoaded = status("Status", SOFT, "profile is loading");

        c.access.blocked = err("Authenticate first.");
        c.access.authServerMissing = kickCard("Authentication unavailable", "Authentication server not found: " + v("{server}"), "Please contact a server administrator");
        c.access.database = kickCard("Database error", "The database could not verify this connection.", "Try reconnecting in a moment");
        c.access.alreadyOnline = kickCard("Already playing", "This account is online through another proxy of the network.",
            "Just left? Wait half a minute and join again. Not you? Change your password.");
        c.access.locked = kickCard("Login locked", "The password was entered wrong too many times.", "Join again in " + v("{duration}") + ".");
        c.access.frozen = kickCard("Account frozen", "The owner froze this account in a messenger.", "Unfreeze it in the bot or ask the staff.");
        c.access.ipOnlineLimit = kickCard("Connection limit", "Too many accounts are already online from this IP.", "Disconnect another session before joining");
        c.access.ipRegisteredLimit = kickCard("Registration limit", "Too many accounts are registered from this IP.", "Contact support if you share this network");
        c.access.ipRegisteredLimitAccounts = kickCard("Registration limit", "Accounts already registered from this IP: " + v("{accounts}"), "Join with one of them or contact support");
        c.access.backendMissing = kickCard("Server unavailable", "The game server is not responding right now.", "Try again in a few moments");
        c.access.backendOldClient = kickCard("Update your game", "The server runs " + v("{server}") + ", you have " + v("{client}") + ".", "Pick a newer version in your launcher");
        c.access.backendNewClient = kickCard("Your version is too new", "The server runs " + v("{server}") + ", you have " + v("{client}") + ".", "Pick an older version in your launcher");
        c.access.backendFull = kickCard("Server is full", v("{online}") + " of " + v("{max}") + " players.", "Try again in a little while");
        c.access.backendRefused = kickCard("The server refused you", v("{reason}"), "If this is a mistake, contact the staff");
        c.access.banned = kickCard("Connection blocked", "This connection is temporarily blocked.", "Too many failed attempts, try again later");
        c.access.rejoinDelay = kickCard("Too fast", "You just left the server.", "Join again in " + v("{duration}"));
        c.access.invalidName = kickCard("Invalid nickname", "You are joining as " + v("{name}") + ".",
            "Use 3–16 characters: Latin letters, digits and _.");
        c.access.wrongNameCase = kickCard("Check the nickname", "You are joining as " + v("{name}") + ".",
            "Your account is " + v("{correct_name}") + ", join with exactly this nickname.");

        String admin = "Account management";
        c.admin.usage = usage(use, cmd("/auth", "<info|ip|alerts|figures|unlink|unlock|freeze|unfreeze|backup|unregister|changepassword|forcelogin|forceregister|forcepremium|broadcast|migrate>", "/auth ", admin, l));
        c.admin.commands.unregister = usage(use, cmd("/auth unregister", "<player>", "/auth unregister ", "Delete a player account", l));
        c.admin.commands.changepassword = usage(use, cmd("/auth changepassword", "<player> <password>", "/auth changepassword ", "Set a new password", l));
        c.admin.commands.forcelogin = usage(use, cmd("/auth forcelogin", "<player>", "/auth forcelogin ", "Authenticate a player", l));
        c.admin.commands.forceregister = usage(use, cmd("/auth forceregister", "<player> <password>", "/auth forceregister ", "Register a player", l));
        c.admin.commands.forcepremium = usage(use, cmd("/auth forcepremium", "<player>", "/auth forcepremium ", "Toggle premium login", l));
        c.admin.commands.migrate = usage(use, cmd("/auth migrate", "<TIAUTH|AUTHME|MCAUTH|LIMBOAUTH|NLOGIN> <JDBC URL> [user] [password]", "/auth migrate ", "Import accounts from another plugin", l));
        c.admin.commands.broadcast = usage(use, cmd("/auth broadcast", "<message>", "/auth broadcast ", "Announce to all players", l));
        c.admin.unregister.success = ok("Account " + c(NAME, "{player}") + c(TEXT, " was deleted."));
        c.admin.changepassword.success = ok("Password for " + c(NAME, "{player}") + c(TEXT, " was changed."));
        c.admin.forcelogin.success = ok("Player " + c(NAME, "{player}") + c(TEXT, " was force-authenticated."));
        c.admin.forceregister.success = ok("Account " + c(NAME, "{player}") + c(TEXT, " was registered."));
        c.admin.forcepremium.success = ok("Premium mode for " + c(NAME, "{player}") + c(TEXT, " was changed."));
        c.admin.migrate.success = ok("Imported accounts" + arrow() + v("<bold>{count}</bold>"));
        c.admin.migrate.error = err("Database migration failed.");
        c.admin.broadcast.success = ok("Announcement sent to all players.");
        c.admin.commands.info = usage(use, cmd("/auth info", "<player>", "/auth info ", "Everything about a player account", l));
        c.admin.commands.ip = usage(use, cmd("/auth ip", "<IP | player>", "/auth ip ", "Accounts from one IP", l));
        c.admin.commands.backup = usage(use, cmd("/auth backup", "[list | restore <file>]", "/auth backup ", "Database backups", l));
        c.admin.commands.limbo = usage(use, cmd("/auth limbo", "[restart]", "/auth limbo", "Embedded server", l));
        c.admin.limbo.status = info("Embedded server " + v("{type}") + arrow() + c(SOFT_DIM, "{address} · {state}"));
        c.admin.limbo.off = info("The embedded server is disabled.");
        c.admin.limbo.restarting = ok("Restarting the embedded server.");
        c.admin.files.header = info("Settings files" + arrow() + c(SOFT_DIM, "{folder}"));
        c.admin.files.texts = info("Texts for players:");
        c.admin.files.line = c(TEXT, " " + "{file}") + arrow() + c(SOFT_DIM, "{description}");
        c.admin.files.missing = warn("{file}" + arrow() + c(SOFT_DIM, "{description} · missing, will be created on reload"));
        c.admin.commands.unlock = usage(use, cmd("/auth unlock", "<player | IP>", "/auth unlock ", "Lift rejoin delay, login lockout and IP ban", l));
        c.admin.info.header = "\n  " + heading("{player}") + "  {state}";
        c.admin.info.stateAuthenticated = c(OK, "● in game, logged in");
        c.admin.info.stateWaiting = c(WARN, "● in game, not logged in");
        c.admin.info.stateOffline = c(SOFT_DIM, "○ offline");
        c.admin.info.uuid = row("UUID", copy("{uuid}", VALUE, "UUID", l));
        c.admin.info.registered = row("Registered", v("{registered_at}") + c(SOFT_DIM, " · IP ") + inline("/pnauth ip {registered_ip}", "{registered_ip}", "All accounts from this IP", press("LMB", "Show")));
        c.admin.info.lastLogin = row("Last login", v("{last_login}") + c(SOFT_DIM, " · IP ") + inline("/pnauth ip {last_ip}", "{last_ip}", "All accounts from this IP", press("LMB", "Show")));
        c.admin.info.protection = row("Protection", c(SOFT, "2FA ") + v("{totp}") + c(SOFT_DIM, " · ") + c(SOFT, "premium ") + v("{premium}"));
        c.admin.info.links = row("Linked", v("{links}"));
        c.admin.info.sameIp = row("Same IP", v("{count}") + " " + c(SOFT_DIM, "accounts") + "  "
                + inline("/pnauth ip {last_ip}", "show", "All accounts from this IP", press("LMB", "Show")));
        c.admin.info.blocks = row("Blocked", c(WARN, "{blocks}") + "  "
                + inline("/pnauth unlock {player}", "lift", "Lift all blocks", press("LMB", "Run")));
        c.admin.info.actions = "  " + suggestLink("/pnauth changepassword {player} ", "New password", "Set a new password", press("LMB", "Insert into chat"))
                + "   " + inline("/pnauth forcelogin {player}", "Log in", "Let the player in without a password", press("LMB", "Run"))
                + "   " + suggestLink("/pnauth forcepremium {player}", "Premium", "Toggle premium login", press("LMB", "Insert into chat"))
                + "   " + suggestLink("/pnauth unregister {player}", "Delete", "Delete the account. A backup can bring it back.", press("LMB", "Insert into chat"));
        c.admin.info.yes = "yes";
        c.admin.info.no = "no";
        c.admin.info.on = "on";
        c.admin.info.off = "off";
        c.admin.info.never = "never";
        c.admin.info.none = "none";
        c.admin.ip.header = "\n  " + heading("IP {ip}") + "  " + c(SOFT_DIM, "accounts: {count}");
        c.admin.ip.entry = "  " + c(ACCENT, "▸") + " " + inline("/pnauth info {player}", "{player}", "Account details", press("LMB", "Show"))
                + "  " + c(SOFT_DIM, "{how} · {last_login}");
        c.admin.ip.registeredHere = "registered";
        c.admin.ip.loggedHere = "login";
        c.admin.ip.both = "registered and login";
        c.admin.ip.empty = warn("No accounts from " + v("{ip}") + c(TEXT, "."));
        c.admin.alts.registered = warn(v("{player}") + c(TEXT, " registered from IP ")
                + inline("/pnauth ip {ip}", "{ip}", "All accounts from this IP", press("LMB", "Show"))
                + c(SOFT_DIM, " · {count} acc.") + arrow() + v("{accounts}"));
        c.admin.alts.blocked = warn(v("{player}") + c(TEXT, " was not let in: registration limit on IP ")
                + inline("/pnauth ip {ip}", "{ip}", "All accounts from this IP", press("LMB", "Show")) + arrow() + v("{accounts}"));
        c.admin.alts.on = ok("Multi-account alerts" + arrow() + c(OK, "<bold>on</bold>"));
        c.admin.alts.off = info("Multi-account alerts" + arrow() + c(SOFT_DIM, "<bold>off</bold>"));
        c.admin.commands.unlink = usage(use, cmd("/auth unlink", "<player> [messenger | all]", "/auth unlink ", "Show or unlink messengers", l));
        c.admin.unlink.nothing = info(v("{player}") + c(TEXT, " has nothing linked."));
        c.admin.unlink.entry = info(v("{player}") + c(SOFT, "  {service}") + arrow() + v("{account}") + c(SOFT_DIM, "  /auth unlink {player} {id}"));
        c.admin.unlink.done = ok(c(TEXT, "{service} unlinked from ") + v("{player}"));
        c.admin.unlock.done = ok(v("{target}") + c(TEXT, " unblocked") + arrow() + c(SOFT_DIM, "{blocks}"));
        c.admin.unlock.nothing = info(v("{target}") + c(TEXT, " has no blocks."));
        c.admin.freeze.frozen = ok(v("{target}") + c(TEXT, " is frozen: nobody can log in."));
        c.admin.freeze.unfrozen = ok(v("{target}") + c(TEXT, " is unfrozen."));
        c.admin.freeze.notFrozen = info(v("{target}") + c(TEXT, " was not frozen."));
        c.admin.freeze.usage = info(c(TEXT, "/pnauth freeze|unfreeze <player>"));
        c.admin.unlock.rejoin = "rejoin {duration}";
        c.admin.unlock.lockout = "login {duration}";
        c.admin.unlock.captcha = "captcha";
        c.admin.unlock.captchaEntry = warn(v("{player}") + c(SOFT_DIM, " {ip}") + c(TEXT, " captcha block, {seconds} s"));
        c.admin.unlock.ban = "IP {duration}";
        c.admin.backup.created = ok("Backup created" + arrow() + v("{file}") + c(SOFT_DIM, " · {accounts} acc. · {size}"));
        c.admin.backup.header = "\n  " + heading("Backups") + "  " + c(SOFT_DIM, "{folder} · total {count}");
        c.admin.backup.entry = "  " + c(ACCENT, "▸") + " " + suggestLink("/pnauth backup restore {file}", "{file}", "Bring back deleted accounts from this backup. Existing ones are not changed.", press("LMB", "Insert into chat"))
                + "  " + c(SOFT_DIM, "{date} · {size}");
        c.admin.backup.empty = warn("No backups yet." + arrow() + inline("/pnauth backup", "Create now", "Back up the database", press("LMB", "Run")));
        c.admin.backup.restored = ok("Restored accounts" + arrow() + v("{accounts}") + c(SOFT_DIM, " · already present {skipped} · bot data {data}"));
        c.admin.backup.notFound = err("Backup not found" + arrow() + inline("/pnauth backup list", "list backups", "Show all backups", press("LMB", "Show")));
        c.admin.backup.error = err("Backup failed, see the console.");
        c.admin.backup.disabled = err("Backups are unavailable on this platform.");
        c.adminHelp = List.of(
                helpHeader("Admin commands", "click to insert"),
                helpLine("/pnauth info", "<player>", "account details", "/pnauth info ", l),
                helpLine("/pnauth ip", "<IP | player>", "accounts from one IP", "/pnauth ip ", l),
                helpLine("/pnauth unlink", "", "unlink a messenger of a player", "/pnauth unlink ", l),
                helpLine("/pnauth figures", "", "all login figures", "/pnauth figures", l),
                helpLine("/pnauth alerts", "", "multi-account alerts on/off", "/pnauth alerts", l),
                helpLine("/pnauth unlock", "<player | IP>", "lift blocks", "/pnauth unlock ", l),
                helpLine("/pnauth freeze", "<player>", "close the login to an account", "/pnauth freeze ", l),
                helpLine("/pnauth unfreeze", "<player>", "open it again", "/pnauth unfreeze ", l),
                helpLine("/pnauth limbo", "[restart]", "embedded server", "/pnauth limbo", l),
                helpLine("/pnauth config", "", "settings files", "/pnauth config", l),
                helpLine("/pnauth changepassword", "<player> <password>", "new password", "/pnauth changepassword ", l),
                helpLine("/pnauth forcelogin", "<player>", "log in without password", "/pnauth forcelogin ", l),
                helpLine("/pnauth forceregister", "<player> <password>", "register", "/pnauth forceregister ", l),
                helpLine("/pnauth forcepremium", "<player>", "premium login", "/pnauth forcepremium ", l),
                helpLine("/pnauth unregister", "<player>", "delete account", "/pnauth unregister ", l),
                helpLine("/pnauth backup", "[list | restore]", "backups", "/pnauth backup ", l),
                helpLine("/pnauth migrate", "<plugin> <JDBC URL>", "import from another plugin", "/pnauth migrate ", l),
                helpLine("/pnauth broadcast", "<text>", "announce to all", "/pnauth broadcast ", l),
                helpLine("/pnauth reload", "", "reload settings", "/pnauth reload", l));


        c.logout.disconnect = screen(BRAND_FROM, BRAND_TO, "You have logged out", "See you soon!", "Reconnect whenever you want to play again");
        c.unregister.disconnect = screen(WARN, WARN_TO, "Account deleted", "Your account data has been removed.", "You can register again on your next join");

        c.totp.secret = info(c(SOFT, "2FA secret") + arrow() + copy("{secret}", VALUE, "2FA secret", l));
        c.totp.uri = info(c(SOFT, "App link") + arrow() + copy("{uri}", COMMAND, "Authenticator link", l));
        c.totp.recovery = info(c(SOFT, "Recovery codes") + arrow() + copy("{codes}", TEXT, "Keep them somewhere safe", l));
        c.totp.confirm = info("Confirm setup" + arrow() + cmd("/totp verify", "<code>", "/totp verify ", "Confirm two-factor code", l));

        c.dialog.register.title = heading("Registration");
        c.dialog.register.description = c(SOFT, "Create a strong password to protect your account.");
        c.dialog.register.password = c(SOFT, "Password");
        c.dialog.register.repeat = c(SOFT, "Repeat password");
        c.dialog.register.button = heading("Register");
        c.dialog.login.title = heading("Login");
        c.dialog.login.description = c(SOFT, "Enter your password to continue.");
        c.dialog.login.password = c(SOFT, "Password");
        c.dialog.login.button = heading("Log in");
        c.dialog.error = err("{error}") + c(SOFT_DIM, "  window closed  ")
                + "<auth:open_dialog><hover:show_text:'" + hoverCard(COMMAND, "Login window", "Bring it back", press("LMB", "Open"))
                + "'>" + c(COMMAND, "<underlined>Open again</underlined>") + "</hover></auth>";

        c.reminder.login = info("Log in to keep playing" + arrow() + cmd("/login", "<password>", "/login ", "Sign in to your account", l));
        c.reminder.register = info("Register to start playing" + arrow() + cmd("/register", "<password> <repeat>", "/register ", "Create an account", l));
        c.kick.timeout = kickCard("Time is up", "You did not authenticate in time.", "Reconnect and try again");
        c.kick.locked = kickCard("Too many attempts", "The password was entered wrong too many times.", "Join again in " + v("{duration}") + ".");
        c.kick.frozen = kickCard("Account frozen", "The account was frozen in " + v("{service}") + ".", "Unfreeze it in the bot.");
        c.kick.denied = kickCard("Login denied", "The login was denied in " + v("{service}") + ".",
            "If it was not you, change your password.");
        c.kick.expired = kickCard("Not confirmed", "The login was not confirmed in " + v("{service}") + " in time.", "Join again and press the button sooner.");

        c.display.title = heading("Authentication");
        c.display.subtitle = c(SOFT, "Sign in to enter the server");
        c.display.actionbar = grad(BRAND_FROM, BRAND_TO, "Authenticate to continue");
        c.display.bossbar = c(TEXT, "{action}") + c(SOFT_DIM, " » ") + c(VALUE, "{seconds} sec");
        c.display.bossbarRegister = "Registration";
        c.display.bossbarLogin = "Authentication";

        c.captcha.questionSequence = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "What number comes next?"), "");
        c.captcha.questionCode = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Rewrite the digits"), "");
        c.captcha.question = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Solve the example"), "");
        c.captcha.mapCode = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Rewrite the code from the map in your hand"), "");
        c.captcha.mapMath = cardText("", " " + heading("SECURITY CHECK"), " " + c(TEXT, "Solve the example on the map in your hand"), "");
        c.captcha.hintType = " " + c(ACCENT, "➜") + " " + c(TEXT, "Just type the answer in chat") + "  " + c(SOFT_DIM, "or /captcha ANSWER");
        c.captcha.hintOther = " " + c(COMMAND, "<underlined>↻ Another one</underlined>");
        c.captcha.title = heading("Security check");
        c.captcha.blocked = cardText(heading("TOO MANY ATTEMPTS"), "", c(TEXT, "Try again in {time}"));
        c.captcha.attemptsLeft = warn("Attempts before a temporary block: {count}");
        c.captcha.subtitle = c(SOFT, "type the answer in chat");
        c.captcha.success = ok("Security check passed.");
        c.captcha.invalid = err("Wrong answer" + arrow() + c(SOFT, "here is a new one"));
        c.captcha.expired = err("The check expired" + arrow() + c(SOFT, "request a new one"));
        c.captcha.retry = c(COMMAND, "<underlined>↻ New check</underlined>");

        c.steps.welcomeNew = "<white>Welcome, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.welcomeBack = "<white>Welcome back, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.greeting = "<white>Hi, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.time = "Time left: {timeout_duration}";
        problem(c.steps.error.wrongPassword, "Wrong password", "check the layout and Caps Lock");
        problem(c.steps.error.locked, "Too many attempts", "wait and join again");
        problem(c.steps.error.passwordsMismatch, "Passwords differ", "create the password again");
        problem(c.steps.error.passwordFormat, "Wrong length", "use {min} to {max} characters");
        problem(c.steps.error.passwordName, "Your nickname is in it", "choose another one");
        problem(c.steps.error.passwordCommon, "Too simple", "try two words and digits");
        problem(c.steps.error.passwordLeaked, "This password has leaked", "choose another one");
        problem(c.steps.error.passwordOnlyDigits, "Digits only", "add a word");
        problem(c.steps.error.passwordNeedsDigits, "Not enough digits", "at least {digits}");
        problem(c.steps.error.passwordNeedsLetters, "Not enough letters", "at least {letters}");
        problem(c.steps.error.totpInvalid, "Wrong code", "take a fresh one from the app");
        c.steps.bar.text = "{steps}<color:#6B7682>   |   </color>{time}";
        c.steps.bar.parts.done = "<color:#86EFAC>✔ {step}</color>";
        c.steps.bar.parts.current = "<bold><color:#FFB347>{step}</color></bold>";
        c.steps.bar.parts.later = "<color:#6B7682>{step}</color>";
        c.steps.bar.parts.separator = "<color:#6B7682>  ›  </color>";
        c.steps.bar.parts.time = "<bold><color:#67E8F9>{time}</color></bold>";
        c.steps.bar.parts.timeHurry = "<bold><color:#FFB347>{time}</color></bold>";
        c.steps.bar.error = "<bold><color:#FF8A8A>✖ {error}</color></bold><color:#6B7682>   |   </color>{time}";
        c.steps.card.done = " <color:#86EFAC>●  {step}</color>";
        c.steps.card.current = " <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>";
        c.steps.card.failed = " <color:#FF8A8A>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>";
        c.steps.card.later = " <color:#6B7682>●  {step}</color>";
        c.steps.card.hint = "    <color:#AEB8C2>↳ <italic>{hint}</italic></color>";
        c.steps.card.error = "    <color:#FF8A8A>✖ {error}</color>";
        c.steps.card.advice = "    <color:#AEB8C2>↳ {advice}</color>";
        c.steps.card.result = " <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>{step}</gradient>";
        c.steps.card.resultHint = "    <color:#AEB8C2>↳ {hint}</color>";
        c.steps.card.time = " <color:#6B7682>{text}</color>";
        c.steps.card.timeHurry = " <color:#FFB347>{text}</color>";
        c.steps.screen.title = "<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>";
        c.steps.screen.subtitle = "<color:#AEB8C2>{hint}</color>";
        c.steps.screen.errorTitle = "<color:#FF8A8A>✖ {error}</color>";
        c.steps.screen.errorSubtitle = "<color:#AEB8C2>{advice}</color>";
        step(c.steps.register, "Create a password", "Password created", "Password", "type it <color:#FFE29A>in chat</color> · <color:#A7F3D0>{min}</color>+ characters", "<color:#FFE29A>/register</color> · <color:#A7F3D0>{min}</color>+ characters");
        step(c.steps.repeat, "Repeat the password", "Password repeated", "Repeat", "type <color:#FFE29A>the same one</color> again", "<color:#FFE29A>the same one</color> again");
        step(c.steps.login, "Enter your password", "Password accepted", "Password", "just type it <color:#FFE29A>in chat</color>", "<color:#FFE29A>/login</color> <password>");
        step(c.steps.totp, "Enter the 2FA code", "2FA passed", "2FA", "type the code <color:#FFE29A>in chat</color>", "<color:#FFE29A>/totp verify</color> <code>");
        step(c.steps.join, "Play", "You are in", "Play", "enjoy", "enjoy");
        c.prompt.howChatRegister = "<color:#FFB347>▶</color> <color:#FFFFFF>Just type the password in chat</color>";
        c.prompt.howChatLogin = "<color:#FFB347>▶</color> <color:#FFFFFF>Just type the password in chat</color>";
        c.prompt.howCommandRegister = "<click:suggest_command:'/register '><hover:show_text:'Click to insert'><color:#FFB347>▶</color> <color:#FFFFFF>Type</color> <color:#A7F3D0><underlined>/register</underlined></color></hover></click>";
        c.prompt.howCommandLogin = "<click:suggest_command:'/login '><hover:show_text:'Click to insert'><color:#FFB347>▶</color> <color:#FFFFFF>Type</color> <color:#A7F3D0><underlined>/login</underlined></color></hover></click>";
        c.prompt.repeatPassword = "<color:#FFB347>▶</color> <color:#FFFFFF>Type the same password again</color>";
        c.welcome.unauthenticated = cardText(" <color:#E8ECF2>Welcome back, <gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "",
                lbl("Type your password"),
                val("the one you registered with"),
                " <color:#69747E>Time left:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "",
                " {how}");
        c.welcome.unregistered = cardText(" <color:#E8ECF2>Welcome, <gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "",
                lbl("Make up a password"),
                val("{min} to {max} characters"),
                " <color:#69747E>Time left:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "",
                " {how}");
        c.session.restored = "<green>Signed in without a password: same address and client.</green>";
        c.session.clientChanged = "<yellow>Your client settings changed. Enter your password.</yellow>";
        c.session.clientTotp = "<yellow>Client recognised. Enter your 2FA code: /totp [code]</yellow>";
        c.auth.registered = cardText(title(OK, "Account created, {player}"),
                "",
                lbl("Password"),
                " " + c(SOFT_DIM, "↳ ") + passwordHover("hover to see", "Your password", "Do not show it on stream"),
                "",
                "",
                action("LMB", "Insert into chat", "/changepassword ", "Change password", "Type the old and the new password"));
        c.auth.wrongPassword = cardText(title(ERROR, "Wrong password"),
                "",
                lbl("Check"),
                val("layout and Caps Lock"),
                "",
                "",
                action("LMB", "Insert into chat", "/login ", "Try again", "Type your password"));
        c.auth.passwordsMismatch = cardText(title(ERROR, "Passwords differ"),
                "",
                lbl("What to do"),
                val("type the same password twice"),
                "",
                "",
                action("LMB", "Insert into chat", "/register ", "Type again", "Type the password twice"));
        c.auth.passwordFormat = cardText(title(WARN, "Wrong password length"),
                "",
                lbl("Needed"),
                val("{min} to {max} characters"),
                "",
                "",
                action("LMB", "Insert into chat", "/register ", "Type again", "Type the password twice"));
        c.auth.passwordName = cardText(title(WARN, "Name in the password"),
                "",
                lbl("Why not"),
                val("every player sees the name"),
                lbl("Tip"),
                val("two words and digits"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordCommon = cardText(title(WARN, "Password is too simple"),
                "",
                lbl("Why not"),
                val("such passwords are guessed first"),
                lbl("Tip"),
                val("two words and digits"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordOnlyDigits = cardText(title(WARN, "Digits only"),
                "",
                lbl("Why not"),
                val("digit passwords are guessed fast"),
                lbl("Tip"),
                val("add a word"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordNeedsDigits = cardText(title(WARN, "Add digits"),
                "",
                lbl("Digits needed"),
                val("at least {digits}"),
                lbl("Tip"),
                val("a word and a year"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordNeedsLetters = cardText(title(WARN, "Add letters"),
                "",
                lbl("Letters needed"),
                val("at least {letters}"),
                lbl("Tip"),
                val("a word and digits"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.passwordLeakedLogin = cardText(title(WARN, "Your password has leaked"),
                "",
                lbl("Where"),
                val("in public breach lists"),
                lbl("What to do"),
                val("/changepassword old new"));
        c.auth.passwordLeaked = cardText(title(ERROR, "Password has leaked"),
                "",
                lbl("Where"),
                val("in public breach lists"),
                lbl("Tip"),
                val("change it on other sites too"),
                action("LMB", "Insert into chat", "/register ", "Type again", "Choose another password"));
        c.auth.locked = cardText(title(WARN, "Too many attempts"),
                "",
                lbl("Login is closed"),
                val("wait and join again"));
        c.reminder.urgent = cardText(title(WARN, "Hurry up"),
                "",
                lbl("Disconnecting soon"),
                val("enter the password to stay"));
        c.view.toCompact = " " + c(SOFT_DIM, "Does not fit?") + " " + link("Compact view", "Text only, no picture", press("LMB", "Switch"));
        c.view.toFull = link("Full view", "Card with the picture", press("LMB", "Switch"));
        c.link.code = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "linking"), "",
                " " + c("#FFB347", "●") + "  " + "<bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>" + "Open the bot" + "</gradient></bold>",
                "    " + c(SOFT_DIM, "↳ ") + pill("open_url", "{url}", "#67E8F9", "Open the bot", "{hint}"),
                " " + c(SOFT_DIM, "●  " + "Send it the code"),
                "    " + c(SOFT_DIM, "↳ ") + pill("copy_to_clipboard", "{code}", "#A7F3D0", "{code}", "Click to copy"),
                " " + c(SOFT_DIM, "●  " + "Confirm here"),
                " " + c(SOFT_DIM, "The code is valid for {minutes} min"));
        c.link.confirm = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "linking"), "",
                " " + c("#86EFAC", "●  " + "Code sent"),
                " " + c("#FFB347", "●") + "  " + "<bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>" + "Confirm the link" + "</gradient></bold>",
                "    " + c(SOFT_DIM, "↳ ") + c(VALUE, "{account}"),
                "    " + pill("run_command", "/link accept", "#86EFAC", "✔ " + "Link", "This is my messenger. Every login will ask me there") + "   " + pill("run_command", "/link deny", "#FF8A8A", "✖ " + "Reject", "Not me or a mistake. Nothing gets linked, the sender is told"), "",
                " " + c(SOFT_DIM, "Not your messenger? Press Reject"));
        c.link.done = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "linking"), "",
                " " + c("#86EFAC", "●  " + "Code sent"),
                " " + c("#86EFAC", "●  " + "Link confirmed"),
                " " + c("#67E8F9", "✦") + "  <gradient:#67E8F9:#A78BFA:#F9A8D4>" + "Logins are confirmed in the bot" + "</gradient>",
                "    " + c(SOFT_DIM, "↳ ") + c(VALUE, "{account}"));
        c.link.statusLinked = "  " + c("#86EFAC", "●") + "  " + c(TEXT, "{service}") + "  " + c(VALUE, "{account}") + "   "
                + pill("run_command", "/link remove {id}", "#FF8A8A", "Unlink", "Logins will no longer be confirmed in the bot");
        c.link.statusLocked = "  " + c("#86EFAC", "●") + "  " + c(TEXT, "{service}") + "  " + c(VALUE, "{account}")
                + c(SOFT_DIM, "   " + "unlink in the bot");
        c.link.statusFree = "  " + c(SOFT_DIM, "●") + "  " + c(TEXT, "{service}") + "  " + c(SOFT_DIM, "not linked") + "   "
                + pill("run_command", "/link {id}", "#67E8F9", "Link", "Link {service} to the account");
        c.link.reminder = cardText("", "  " + c("#FFB347", "●") + "  " + grad("#FFB347", "#FF772A", "<bold>Your account is open</bold>"),
                "     " + c(SOFT_DIM, "↳ ") + c(SOFT, "confirm logins in your messenger"),
                "       " + pill("run_command", "/link", "#67E8F9", "✦ Protect", "Only you will be let in: every login asks you in the bot") + c(SOFT_DIM, "  takes a minute"), "");
        c.link.requiredServer = note("#FF8A8A", "#FF5C7A", "{server} is closed for you", "it needs a linked messenger") + "   "
                + pill("run_command", "/link", "#67E8F9", "Link", "Show the available messengers");
        c.link.unlinkInBot = note("#FFB347", "#FF772A", "Not from here", "{service} is unlinked only in the bot");
        c.link.unlinkByAdmin = note("#FFB347", "#FF772A", "Staff only", "ask the administration to unlink {service}");
        c.link.waiting = note("#67E8F9", "#A78BFA", "Confirm the login", "the button is already in {service}");
        c.link.disabled = note("#C2CBD3", "#8A8F98", "Linking is off", "this server does not use messengers");
        c.link.starting = note("#FFB347", "#FF772A", "{service} is waking up", "try again in a few seconds");
        c.link.noPending = note("#C2CBD3", "#8A8F98", "Nothing to confirm", "the request is closed or expired") + "   " + pill("run_command", "/link", "#67E8F9", "My links", "Show linked messengers");
        c.link.denied = note("#FF8A8A", "#FF5C7A", "Linking rejected", "nothing was linked, your account is safe");
        c.link.cancelled = note("#C2CBD3", "#8A8F98", "Linking cancelled", "cancelled in {service}");
        c.link.removed = note("#86EFAC", "#67E8F9", "{service} unlinked", "logins are no longer confirmed there");
        c.link.notLinked = note("#C2CBD3", "#8A8F98", "{service} is not linked", "there is nothing to remove");
        c.link.usage = usage(use, cmd("/link", "[{services} | remove <messenger>]", "/link ", "Link a messenger to the account", l));
        c.link.kicked = screen(WARN, WARN_TO, "You were disconnected", "This was done through the {service} bot.", "If it was not you, change the password");
        c.view.saved = ok("View saved.");
        c.auth.success = ok("You are logged in. " + c(NAME, "Welcome!"));
        c.broadcast.message = info(heading("Announcement") + arrow() + c(TEXT, "{message}"));

        c.title.login.success = grad(OK, OK_TO, "<bold>Welcome back</bold>");
        c.subtitle.login.success = c(SOFT, "Have a good game!");
        c.title.register.success = heading("Account created");
        c.subtitle.register.success = c(SOFT, "Welcome to the server!");
        c.title.error = grad(ERROR, ERROR_TO, "<bold>Login failed</bold>");
        c.subtitle.error = c(TEXT, "{error}");
        c.title.processingFrames = shimmer("Checking the password");
        c.subtitle.processing = c(SOFT, "Please wait a moment");
        c.title.processingCodeFrames = shimmer("Checking the 2FA code");
        c.subtitle.processingCode = c(SOFT, "Two-factor protection");

        c.config.reload.success = ok("Configuration reloaded.");
        c.config.reload.invalid = err("Configuration was not reloaded" + arrow() + c(SOFT, "{error}"));
        c.config.reload.failed = err("Could not apply configuration" + arrow() + c(SOFT, "{error}"));
        c.config.reload.restartRequired = warn("Section " + v("{section}") + c(TEXT, " needs a proxy restart."));
        return c;
    }

    private static AuthMessagesYamlConfig russian() {
        AuthMessagesYamlConfig c = new AuthMessagesYamlConfig();
        Lang l = new Lang(press("ЛКМ", "Вставить в чат"), press("ЛКМ", "Скопировать"));
        String use = "Использование:";

        c.onlyPlayer = err("Эта команда доступна только игрокам.");
        c.operationError = err("Не удалось выполнить операцию авторизации.");
        c.noPermission = err("Недостаточно прав.");
        c.commandCooldown = warn("Не так быстро, повторите через " + v("{duration}") + ".");
        c.playerNotFound = err("Игрок не найден.");
        c.help = List.of(
                helpHeader("Команды аккаунта", "нажмите, чтобы вставить"),
                helpLine("/register", "<пароль> <повтор>", "создать аккаунт", "/register ", l),
                helpLine("/login", "<пароль>", "войти в аккаунт", "/login ", l),
                helpLine("/logout", "", "выйти из сессии", "/logout", l),
                helpLine("/changepassword", "<старый> <новый>", "сменить пароль", "/changepassword ", l),
                helpLine("/totp", "<enable|verify|disable>", "двухфакторная защита", "/totp ", l),
                helpLine("/status", "", "статус аккаунта", "/status", l),
                " " + arrow() + c(SOFT, "Нажмите на команду, чтобы вставить её в чат")
        );

        c.usage.register = usage(use, cmd("/register", "<пароль> <повтор>", "/register ", "Создать аккаунт", l));
        c.usage.registerSingle = usage(use, cmd("/register", "<пароль>", "/register ", "Создать аккаунт", l));
        c.usage.login = usage(use, cmd("/login", "<пароль>", "/login ", "Войти в аккаунт", l));
        c.usage.logout = usage(use, cmd("/logout", "", "/logout", "Выйти из текущей сессии", l));
        c.usage.changepassword = usage(use, cmd("/changepassword", "<старый> <новый>", "/changepassword ", "Сменить пароль", l));
        c.usage.status = usage(use, cmd("/status", "", "/status", "Показать статус аккаунта", l));
        c.usage.totp = usage(use, cmd("/totp", "enable <пароль> | verify <код> | disable <пароль> <код>", "/totp ", "Двухфакторная защита", l));
        c.usage.unregister = usage(use, cmd("/unregister", "<пароль>", "/unregister ", "Удалить свой аккаунт", l));
        c.usage.premium = usage(use, cmd("/premium", "", "/premium", "Вход по лицензии", l));
        c.usage.ui = usage(use, cmd("/auth ui", "<auto|on|off>", "/auth ui ", "Режим окна входа", l));

        c.prompt.unregistered = info("Аккаунт не зарегистрирован" + arrow() + cmd("/register", "<пароль> <повтор>", "/register ", "Создать аккаунт", l));
        c.prompt.unauthenticated = info("Введите пароль" + arrow() + cmd("/login", "<пароль>", "/login ", "Войти в аккаунт", l));
        c.prompt.authenticated = ok("Вы авторизованы.");
        c.prompt.notLoaded = warn("Профиль загружается, повторите через секунду.");
        c.prompt.totpPending = info("Введите код 2FA" + arrow() + cmd("/totp verify", "<код>", "/totp verify ", "Подтвердить код 2FA", l));

        c.result.success = ok("Готово.");
        c.result.alreadyRegistered = warn("Этот аккаунт уже зарегистрирован.");
        c.result.usernameTaken = err("Это имя уже занято.");
        c.result.invalidUsername = err("Недопустимое имя игрока.");
        c.result.notRegistered = err("Аккаунт не зарегистрирован.");
        c.result.alreadyAuthenticated = warn("Вы уже авторизованы.");
        c.result.notAuthenticated = err("Сначала войдите в аккаунт.");
        c.result.notJoined = warn("Профиль ещё не загружен, повторите через секунду.");
        c.result.invalidPassword = err("Неверный пароль.");
        c.result.passwordsDoNotMatch = err("Пароли не совпадают.");
        c.result.invalidPasswordFormat = err("Недопустимая длина пароля.");
        c.result.passwordContainsUsername = err("В пароле не должно быть ника.");
        c.result.passwordTooCommon = err("Пароль слишком простой, придумайте сложнее.");
        c.result.passwordLeaked = err("Этот пароль есть в базах утечек, выберите другой.");
        c.result.passwordOnlyDigits = err("Пароль не может быть только из цифр, добавьте буквы.");
        c.result.passwordNeedsDigits = err("В пароле мало цифр, добавьте ещё.");
        c.result.passwordNeedsLetters = err("В пароле мало букв, добавьте ещё.");
        c.result.tooManyAttempts = err("Слишком много попыток входа.");
        c.result.lockedOut = err("Вход временно заблокирован. Попробуйте позже.");
        c.result.checking = info("Ещё проверяем, секунду.");
        c.result.totpRequired = info("Введите код 2FA" + arrow() + cmd("/totp verify", "<код>", "/totp verify ", "Подтвердить код 2FA", l));
        c.result.totpInvalid = err("Неверный код 2FA.");
        c.result.totpAlreadyEnabled = warn("Двухфакторная защита уже включена.");
        c.result.totpNotEnabled = err("Двухфакторная защита не включена.");
        c.result.totpEnabled = ok("Двухфакторная защита " + c(OK, "включена") + c(TEXT, "."));
        c.result.totpDisabled = ok("Двухфакторная защита " + c(ERROR, "отключена") + c(TEXT, "."));
        c.result.totpSetupRequired = warn("Сначала начните настройку" + arrow() + cmd("/totp enable", "<пароль>", "/totp enable ", "Начать настройку 2FA", l));
        c.result.recoveryCodeInvalid = err("Неверный код восстановления.");
        c.result.dialogPreferenceUpdated = ok("Режим окна входа изменён.");
        c.result.dialogPreferenceDisabled = err("Игрокам нельзя менять режим окна входа.");
        c.result.operationDenied = err("Операция запрещена политикой безопасности.");
        c.result.additionalVerificationRequired = info(c(COMMAND, "Нужно дополнительное подтверждение") + arrow() + c(SOFT, "проверьте привязанный сервис"));

        c.verification.waitingTitle = heading("Подтвердите вход");
        c.verification.waitingSubtitle = c(SOFT, "Откройте") + " " + c(VALUE, "<bold>{provider}</bold>") + " " + c(SOFT, "и нажмите «Подтвердить»");
        c.security.alert = cardText("", "  " + c("#FF8A8A", "●") + "  " + grad("#FF8A8A", "#FF5C7A", "<bold>Кто-то пытался войти в ваш аккаунт</bold>"),
                "     " + c(SOFT, "неудачных попыток: {count}  •  последняя: {date}"),
                "     " + c(SOFT_DIM, "↳ IP ") + c(VALUE, "{ip}") + "  " + pill("run_command", "/pnauth security hide", "#94A3B8", "🔒 Скрывать", "Дата и IP будут видны только при наведении. Запомнится"), "",
                "     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Сменить пароль", "Впишите старый и новый пароль") + " " + pill("run_command", "/pnauth security", "#67E8F9", "☰ История", "Кто пытался и когда") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ Это был я", "Больше не напоминать об этих попытках"), "");
        c.security.alertHidden = cardText("", "  " + c("#FF8A8A", "●") + "  " + grad("#FF8A8A", "#FF5C7A", "<bold>Кто-то пытался войти в ваш аккаунт</bold>"),
                "     " + c(SOFT, "неудачных попыток: {count}  •  последняя: ") + secret("••.•• ••:••", "Когда", "{date}"),
                "     " + c(SOFT_DIM, "↳ IP ") + secret("•••.•••.•••", "Откуда", "{ip}") + "  " + pill("run_command", "/pnauth security show", "#C4B5FD", "👁 Показывать", "Дата и IP будут видны всегда. Запомнится"), "",
                "     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Сменить пароль", "Впишите старый и новый пароль") + " " + pill("run_command", "/pnauth security", "#67E8F9", "☰ История", "Кто пытался и когда") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ Это был я", "Больше не напоминать об этих попытках"), "");
        c.security.lineHidden = "  " + c("#FF8A8A", "●") + " " + secret("••.•• ••:••", "Когда", "{date}") + c(SOFT_DIM, "  ") + c(SOFT, "{what} ×{count}") + c(SOFT_DIM, "  IP ") + secret("•••.•••", "Откуда", "{ip}");
        c.security.lineSeenHidden = "  " + c(SOFT_DIM, "• ") + secret("••.•• ••:••", "Когда", "{date}") + c(SOFT_DIM, "  {what} ×{count}  IP ") + secret("•••.•••", "Откуда", "{ip}");
        c.security.reveal = "     " + pill("run_command", "/pnauth security show", "#C4B5FD", "👁 Показывать", "Дата и IP будут видны всегда. Запомнится");
        c.security.conceal = "     " + pill("run_command", "/pnauth security hide", "#94A3B8", "🔒 Скрывать", "Дата и IP будут видны только при наведении. Запомнится");
        c.security.shown = ok("Дата и IP теперь видны всегда.");
        c.security.hidden = ok("Дата и IP скрыты, наведите, чтобы увидеть.");
        c.security.header = "\n  " + heading("Попытки входа");
        c.security.line = "  " + c("#FF8A8A", "●") + " " + c(VALUE, "{date}") + c(SOFT_DIM, "  ") + c(SOFT, "{what} ×{count}") + c(SOFT_DIM, "  IP {ip}");
        c.security.lineSeen = "  " + c(SOFT_DIM, "• {date}  {what} ×{count}  IP {ip}");
        c.security.actions = "\n     " + pill("suggest_command", "/changepassword ", "#FFB347", "✎ Сменить пароль", "Впишите старый и новый пароль") + " " + pill("run_command", "/pnauth security ok", "#86EFAC", "✔ Это был я", "Больше не напоминать об этих попытках");
        c.security.empty = ok("Неудачных попыток не было. Всё спокойно.");
        c.security.acknowledged = ok("Отметили. Напоминать не будем.");
        c.security.unknownPlayer = err("Такого аккаунта нет.");
        c.security.password = "неверный пароль";
        c.security.code = "неверный код 2FA";
        c.security.denied = "отклонён в мессенджере";
        c.verification.approved = ok("Вход подтверждён. " + c(NAME, "Добро пожаловать!"));
        c.verification.denied = err("Подтверждение отклонено" + arrow() + c(SOFT, "{reason}"));
        c.verification.bar = c("#C4B5FD", "Подтвердите вход в <bold>{service}</bold>") + c(SOFT_DIM, "  •  ") + c(VALUE, "{time}");
        c.verification.heading = grad("#67E8F9", "#A78BFA", "<bold>Остался один шаг</bold>");
        c.verification.password = "Пароль";
        c.verification.step = "Подтверждение в {service}";
        c.verification.hint = "бот прислал вам кнопку";
        c.verification.time = "на ответ: {time}";
        c.verification.stillWaiting = note("#67E8F9", "#A78BFA", "Уже ждём ответ в {service}", "запрос в боте, пароль повторять не нужно");
        c.verification.rejected = note("#FF8A8A", "#FF5C7A", "Вход отклонён в {service}", "если это были не вы — смените пароль");
        c.verification.expired = note("#FFB347", "#FF772A", "Время на подтверждение вышло", "введите пароль ещё раз — придёт новый запрос");

        c.status.authenticated = status("Статус", OK, "✔ авторизован");
        c.status.unauthenticated = status("Статус", WARN, "нужно войти");
        c.status.unregistered = status("Статус", COMMAND, "нужна регистрация");
        c.status.notLoaded = status("Статус", SOFT, "профиль загружается");

        c.access.blocked = err("Сначала авторизуйтесь.");
        c.access.authServerMissing = kickCard("Авторизация недоступна", "Сервер авторизации не найден: " + v("{server}"), "Обратитесь к администратору сервера");
        c.access.database = kickCard("Ошибка базы данных", "Не удалось проверить подключение.", "Повторите вход через несколько секунд");
        c.access.alreadyOnline = kickCard("Аккаунт уже в игре", "С этим ником сейчас играют через другой прокси сети.",
            "Только что вышли — подождите полминуты и зайдите снова. Это не вы — смените пароль.");
        c.access.locked = kickCard("Вход заблокирован", "Пароль слишком много раз ввели неверно.", "Зайдите снова через " + v("{duration}") + ".");
        c.access.frozen = kickCard("Аккаунт заморожен", "Владелец заморозил этот аккаунт в мессенджере.", "Разморозьте его в боте или напишите администрации.");
        c.access.ipOnlineLimit = kickCard("Лимит подключений", "С этого IP уже играет слишком много аккаунтов.", "Отключите одну из активных сессий");
        c.access.ipRegisteredLimit = kickCard("Лимит регистраций", "С этого IP зарегистрировано слишком много аккаунтов.", "Если у вас общая сеть, напишите в поддержку");
        c.access.ipRegisteredLimitAccounts = kickCard("Лимит регистраций", "С этого IP уже зарегистрированы: " + v("{accounts}"), "Зайдите под одним из них или напишите в поддержку");
        c.access.backendMissing = kickCard("Сервер недоступен", "Игровой сервер сейчас не отвечает.", "Попробуйте подключиться чуть позже");
        c.access.backendOldClient = kickCard("Обновите игру", "На сервере " + v("{server}") + ", а у вас " + v("{client}") + ".", "Выберите версию новее в лаунчере");
        c.access.backendNewClient = kickCard("Слишком новая версия", "На сервере " + v("{server}") + ", а у вас " + v("{client}") + ".", "Выберите версию старее в лаунчере");
        c.access.backendFull = kickCard("Сервер заполнен", "Игроков " + v("{online}") + " из " + v("{max}") + ".", "Попробуйте зайти чуть позже");
        c.access.backendRefused = kickCard("Сервер не пустил", v("{reason}"), "Если это ошибка, напишите администрации");
        c.access.banned = kickCard("Подключение заблокировано", "Это подключение временно заблокировано.", "Слишком много неудачных попыток, попробуйте позже");
        c.access.rejoinDelay = kickCard("Слишком быстро", "Вы только что вышли с сервера.", "Зайдите снова через " + v("{duration}") + ".");
        c.access.invalidName = kickCard("Неподходящий ник", "Вы входите с ником " + v("{name}") + ".",
            "Нужно 3–16 символов: латинские буквы, цифры и _.");
        c.access.wrongNameCase = kickCard("Проверьте ник", "Вы входите с ником " + v("{name}") + ".",
            "Ваш аккаунт " + v("{correct_name}") + ", заходите именно с таким ником.");

        c.admin.usage = usage(use, cmd("/auth", "<info|ip|alerts|figures|unlink|unlock|freeze|unfreeze|backup|unregister|changepassword|forcelogin|forceregister|forcepremium|broadcast|migrate>", "/auth ", "Управление аккаунтами", l));
        c.admin.commands.unregister = usage(use, cmd("/auth unregister", "<игрок>", "/auth unregister ", "Удалить аккаунт игрока", l));
        c.admin.commands.changepassword = usage(use, cmd("/auth changepassword", "<игрок> <пароль>", "/auth changepassword ", "Задать новый пароль", l));
        c.admin.commands.forcelogin = usage(use, cmd("/auth forcelogin", "<игрок>", "/auth forcelogin ", "Авторизовать игрока", l));
        c.admin.commands.forceregister = usage(use, cmd("/auth forceregister", "<игрок> <пароль>", "/auth forceregister ", "Зарегистрировать игрока", l));
        c.admin.commands.forcepremium = usage(use, cmd("/auth forcepremium", "<игрок>", "/auth forcepremium ", "Вход по лицензии для игрока", l));
        c.admin.commands.migrate = usage(use, cmd("/auth migrate", "<TIAUTH|AUTHME|MCAUTH|LIMBOAUTH|NLOGIN> <JDBC URL> [user] [password]", "/auth migrate ", "Перенести аккаунты из другого плагина", l));
        c.admin.commands.broadcast = usage(use, cmd("/auth broadcast", "<сообщение>", "/auth broadcast ", "Объявление всем игрокам", l));
        c.admin.unregister.success = ok("Аккаунт игрока " + c(NAME, "{player}") + c(TEXT, " удалён."));
        c.admin.changepassword.success = ok("Пароль игрока " + c(NAME, "{player}") + c(TEXT, " изменён."));
        c.admin.forcelogin.success = ok("Игрок " + c(NAME, "{player}") + c(TEXT, " принудительно авторизован."));
        c.admin.forceregister.success = ok("Аккаунт игрока " + c(NAME, "{player}") + c(TEXT, " зарегистрирован."));
        c.admin.forcepremium.success = ok("Вход по лицензии для " + c(NAME, "{player}") + c(TEXT, " изменён."));
        c.admin.migrate.success = ok("Перенесено аккаунтов" + arrow() + v("<bold>{count}</bold>"));
        c.admin.migrate.error = err("Не удалось перенести базу данных.");
        c.admin.broadcast.success = ok("Объявление отправлено всем игрокам.");
        c.admin.commands.info = usage(use, cmd("/auth info", "<игрок>", "/auth info ", "Всё об аккаунте игрока", l));
        c.admin.commands.ip = usage(use, cmd("/auth ip", "<IP | игрок>", "/auth ip ", "Аккаунты с одного IP", l));
        c.admin.commands.backup = usage(use, cmd("/auth backup", "[list | restore <файл>]", "/auth backup ", "Резервные копии базы", l));
        c.admin.commands.limbo = usage(use, cmd("/auth limbo", "[restart]", "/auth limbo", "Встроенный сервер", l));
        c.admin.limbo.status = info(c(TEXT, "Встроенный сервер ") + v("{type}") + arrow() + c(SOFT_DIM, "{address} · {state}"));
        c.admin.limbo.off = info("Встроенный сервер выключен.");
        c.admin.limbo.restarting = ok("Перезапускаю встроенный сервер.");
        c.admin.files.header = info(c(TEXT, "Файлы настроек") + arrow() + c(SOFT_DIM, "{folder}"));
        c.admin.files.texts = info("Тексты для игроков:");
        c.admin.files.line = c(TEXT, " " + "{file}") + arrow() + c(SOFT_DIM, "{description}");
        c.admin.files.missing = warn("{file}" + arrow() + c(SOFT_DIM, "{description} · файла нет, создастся при перезагрузке"));
        c.admin.commands.unlock = usage(use, cmd("/auth unlock", "<игрок | IP>", "/auth unlock ", "Снять задержку перезахода, блокировку входа и бан IP", l));
        c.admin.info.header = "\n  " + heading("{player}") + "  {state}";
        c.admin.info.stateAuthenticated = c(OK, "● в игре, вошёл");
        c.admin.info.stateWaiting = c(WARN, "● в игре, не вошёл");
        c.admin.info.stateOffline = c(SOFT_DIM, "○ не в сети");
        c.admin.info.uuid = row("UUID", copy("{uuid}", VALUE, "UUID", l));
        c.admin.info.registered = row("Регистрация", v("{registered_at}") + c(SOFT_DIM, " · IP ") + inline("/pnauth ip {registered_ip}", "{registered_ip}", "Все аккаунты с этого IP", press("ЛКМ", "Показать")));
        c.admin.info.lastLogin = row("Последний вход", v("{last_login}") + c(SOFT_DIM, " · IP ") + inline("/pnauth ip {last_ip}", "{last_ip}", "Все аккаунты с этого IP", press("ЛКМ", "Показать")));
        c.admin.info.protection = row("Защита", c(SOFT, "2FA ") + v("{totp}") + c(SOFT_DIM, " · ") + c(SOFT, "лицензия ") + v("{premium}"));
        c.admin.info.links = row("Привязки", v("{links}"));
        c.admin.info.sameIp = row("Тот же IP", v("{count}") + " " + c(SOFT_DIM, "аккаунтов") + "  "
                + inline("/pnauth ip {last_ip}", "показать", "Все аккаунты с этого IP", press("ЛКМ", "Показать")));
        c.admin.info.blocks = row("Блокировки", c(WARN, "{blocks}") + "  "
                + inline("/pnauth unlock {player}", "снять", "Снять все блокировки", press("ЛКМ", "Выполнить")));
        c.admin.info.actions = "  " + suggestLink("/pnauth changepassword {player} ", "Новый пароль", "Задать игроку новый пароль", press("ЛКМ", "Вставить в чат"))
                + "   " + inline("/pnauth forcelogin {player}", "Авторизовать", "Пустить игрока без пароля", press("ЛКМ", "Выполнить"))
                + "   " + suggestLink("/pnauth forcepremium {player}", "Лицензия", "Включить или выключить вход по лицензии", press("ЛКМ", "Вставить в чат"))
                + "   " + suggestLink("/pnauth unregister {player}", "Удалить", "Удалить аккаунт. Копия базы поможет вернуть его.", press("ЛКМ", "Вставить в чат"));
        c.admin.info.yes = "да";
        c.admin.info.no = "нет";
        c.admin.info.on = "вкл";
        c.admin.info.off = "выкл";
        c.admin.info.never = "ещё не было";
        c.admin.info.none = "нет";
        c.admin.ip.header = "\n  " + heading("IP {ip}") + "  " + c(SOFT_DIM, "аккаунтов: {count}");
        c.admin.ip.entry = "  " + c(ACCENT, "▸") + " " + inline("/pnauth info {player}", "{player}", "Всё об аккаунте", press("ЛКМ", "Показать"))
                + "  " + c(SOFT_DIM, "{how} · {last_login}");
        c.admin.ip.registeredHere = "регистрация";
        c.admin.ip.loggedHere = "вход";
        c.admin.ip.both = "регистрация и вход";
        c.admin.ip.empty = warn("С IP " + v("{ip}") + c(TEXT, " аккаунтов нет."));
        c.admin.alts.registered = warn(v("{player}") + c(TEXT, " зарегистрировался с IP ")
                + inline("/pnauth ip {ip}", "{ip}", "Все аккаунты с этого IP", press("ЛКМ", "Показать"))
                + c(SOFT_DIM, " · аккаунтов: {count}") + arrow() + v("{accounts}"));
        c.admin.alts.blocked = warn(v("{player}") + c(TEXT, " не пущен: лимит регистраций с IP ")
                + inline("/pnauth ip {ip}", "{ip}", "Все аккаунты с этого IP", press("ЛКМ", "Показать")) + arrow() + v("{accounts}"));
        c.admin.alts.on = ok("Уведомления о мультиаккаунтах" + arrow() + c(OK, "<bold>включены</bold>"));
        c.admin.alts.off = info("Уведомления о мультиаккаунтах" + arrow() + c(SOFT_DIM, "<bold>выключены</bold>"));
        c.admin.commands.unlink = usage(use, cmd("/auth unlink", "<игрок> [мессенджер | all]", "/auth unlink ", "Посмотреть или отвязать мессенджеры", l));
        c.admin.unlink.nothing = info(c(TEXT, "У ") + v("{player}") + c(TEXT, " нет таких привязок."));
        c.admin.unlink.entry = info(v("{player}") + c(SOFT, "  {service}") + arrow() + v("{account}") + c(SOFT_DIM, "  /auth unlink {player} {id}"));
        c.admin.unlink.done = ok(c(TEXT, "{service} отвязан от ") + v("{player}"));
        c.admin.unlock.done = ok(v("{target}") + c(TEXT, " разблокирован") + arrow() + c(SOFT_DIM, "{blocks}"));
        c.admin.unlock.nothing = info(c(TEXT, "У ") + v("{target}") + c(TEXT, " блокировок нет."));
        c.admin.freeze.frozen = ok(v("{target}") + c(TEXT, " заморожен: войти нельзя."));
        c.admin.freeze.unfrozen = ok(v("{target}") + c(TEXT, " разморожен."));
        c.admin.freeze.notFrozen = info(v("{target}") + c(TEXT, " не был заморожен."));
        c.admin.freeze.usage = info(c(TEXT, "/pnauth freeze|unfreeze <игрок>"));
        c.admin.unlock.rejoin = "перезаход {duration}";
        c.admin.unlock.lockout = "вход {duration}";
        c.admin.unlock.captcha = "капча";
        c.admin.unlock.captchaEntry = warn(v("{player}") + c(SOFT_DIM, " {ip}") + c(TEXT, " блок за капчу, {seconds} с"));
        c.admin.unlock.ban = "IP {duration}";
        c.admin.backup.created = ok("Копия готова" + arrow() + v("{file}") + c(SOFT_DIM, " · {accounts} акк. · {size}"));
        c.admin.backup.header = "\n  " + heading("Резервные копии") + "  " + c(SOFT_DIM, "{folder} · всего {count}");
        c.admin.backup.entry = "  " + c(ACCENT, "▸") + " " + suggestLink("/pnauth backup restore {file}", "{file}", "Вернуть удалённые аккаунты из этой копии. Существующие не меняются.", press("ЛКМ", "Вставить в чат"))
                + "  " + c(SOFT_DIM, "{date} · {size}");
        c.admin.backup.empty = warn("Копий пока нет." + arrow() + inline("/pnauth backup", "Сделать сейчас", "Сделать копию базы", press("ЛКМ", "Выполнить")));
        c.admin.backup.restored = ok("Восстановлено аккаунтов" + arrow() + v("{accounts}") + c(SOFT_DIM, " · уже были {skipped} · данных ботов {data}"));
        c.admin.backup.notFound = err("Копия не найдена" + arrow() + inline("/pnauth backup list", "список копий", "Показать все копии", press("ЛКМ", "Показать")));
        c.admin.backup.error = err("Не удалось сделать копию, подробности в консоли.");
        c.admin.backup.disabled = err("Резервные копии недоступны на этой платформе.");
        c.adminHelp = List.of(
                helpHeader("Команды администратора", "нажмите, чтобы вставить"),
                helpLine("/pnauth info", "<игрок>", "всё об аккаунте", "/pnauth info ", l),
                helpLine("/pnauth ip", "<IP | игрок>", "аккаунты с одного IP", "/pnauth ip ", l),
                helpLine("/pnauth unlink", "", "отвязать мессенджер игрока", "/pnauth unlink ", l),
                helpLine("/pnauth figures", "", "все фигуры входа", "/pnauth figures", l),
                helpLine("/pnauth alerts", "", "уведомления о мультиаккаунтах", "/pnauth alerts", l),
                helpLine("/pnauth unlock", "<игрок | IP>", "снять блокировки", "/pnauth unlock ", l),
                helpLine("/pnauth freeze", "<игрок>", "закрыть вход в аккаунт", "/pnauth freeze ", l),
                helpLine("/pnauth unfreeze", "<игрок>", "открыть снова", "/pnauth unfreeze ", l),
                helpLine("/pnauth limbo", "[restart]", "встроенный сервер", "/pnauth limbo", l),
                helpLine("/pnauth config", "", "файлы настроек", "/pnauth config", l),
                helpLine("/pnauth changepassword", "<игрок> <пароль>", "новый пароль", "/pnauth changepassword ", l),
                helpLine("/pnauth forcelogin", "<игрок>", "пустить без пароля", "/pnauth forcelogin ", l),
                helpLine("/pnauth forceregister", "<игрок> <пароль>", "зарегистрировать", "/pnauth forceregister ", l),
                helpLine("/pnauth forcepremium", "<игрок>", "вход по лицензии", "/pnauth forcepremium ", l),
                helpLine("/pnauth unregister", "<игрок>", "удалить аккаунт", "/pnauth unregister ", l),
                helpLine("/pnauth backup", "[list | restore]", "резервные копии", "/pnauth backup ", l),
                helpLine("/pnauth migrate", "<плагин> <JDBC URL>", "перенос из другого плагина", "/pnauth migrate ", l),
                helpLine("/pnauth broadcast", "<текст>", "объявление всем", "/pnauth broadcast ", l),
                helpLine("/pnauth reload", "", "перечитать настройки", "/pnauth reload", l));


        c.logout.disconnect = screen(BRAND_FROM, BRAND_TO, "Вы вышли из аккаунта", "До скорой встречи!", "Подключитесь снова, чтобы продолжить игру");
        c.unregister.disconnect = screen(WARN, WARN_TO, "Аккаунт удалён", "Данные вашего профиля удалены.", "При следующем входе можно зарегистрироваться заново");

        c.totp.secret = info(c(SOFT, "Секрет 2FA") + arrow() + copy("{secret}", VALUE, "Секрет 2FA", l));
        c.totp.uri = info(c(SOFT, "Ссылка для приложения") + arrow() + copy("{uri}", COMMAND, "Ссылка для приложения", l));
        c.totp.recovery = info(c(SOFT, "Коды восстановления") + arrow() + copy("{codes}", TEXT, "Сохраните их в надёжном месте", l));
        c.totp.confirm = info("Подтвердите настройку" + arrow() + cmd("/totp verify", "<код>", "/totp verify ", "Подтвердить код 2FA", l));

        c.dialog.register.title = heading("Регистрация");
        c.dialog.register.description = c(SOFT, "Придумайте надёжный пароль для защиты аккаунта.");
        c.dialog.register.password = c(SOFT, "Пароль");
        c.dialog.register.repeat = c(SOFT, "Повторите пароль");
        c.dialog.register.button = heading("Зарегистрироваться");
        c.dialog.login.title = heading("Авторизация");
        c.dialog.login.description = c(SOFT, "Введите пароль, чтобы продолжить.");
        c.dialog.login.password = c(SOFT, "Пароль");
        c.dialog.login.button = heading("Войти");
        c.dialog.error = err("{error}") + c(SOFT_DIM, "  окно закрыто  ")
                + "<auth:open_dialog><hover:show_text:'" + hoverCard(COMMAND, "Окно входа", "Открыть его снова", press("ЛКМ", "Открыть"))
                + "'>" + c(COMMAND, "<underlined>Открыть снова</underlined>") + "</hover></auth>";

        c.reminder.login = info("Войдите, чтобы продолжить игру" + arrow() + cmd("/login", "<пароль>", "/login ", "Войти в аккаунт", l));
        c.reminder.register = info("Зарегистрируйтесь, чтобы начать игру" + arrow() + cmd("/register", "<пароль> <повтор>", "/register ", "Создать аккаунт", l));
        c.kick.timeout = kickCard("Время вышло", "Вы не успели авторизоваться.", "Перезайдите на сервер и попробуйте снова");
        c.kick.locked = kickCard("Слишком много попыток", "Пароль слишком много раз ввели неверно.", "Зайдите снова через " + v("{duration}") + ".");
        c.kick.frozen = kickCard("Аккаунт заморожен", "Аккаунт заморозили в " + v("{service}") + ".", "Разморозить можно в боте.");
        c.kick.denied = kickCard("Вход отклонён", "Вход отклонили в " + v("{service}") + ".",
            "Если это были не вы — смените пароль.");
        c.kick.expired = kickCard("Вход не подтверждён", "Вход не подтвердили в " + v("{service}") + " вовремя.", "Зайдите снова и нажмите кнопку быстрее.");

        c.display.title = heading("Авторизация");
        c.display.subtitle = c(SOFT, "Войдите, чтобы играть на сервере");
        c.display.actionbar = grad(BRAND_FROM, BRAND_TO, "Авторизуйтесь, чтобы продолжить");
        c.display.bossbar = c(TEXT, "{action}") + c(SOFT_DIM, " » ") + c(VALUE, "{seconds} сек.");
        c.display.bossbarRegister = "Регистрация";
        c.display.bossbarLogin = "Авторизация";

        c.captcha.questionSequence = cardText("", " " + heading("ПРОВЕРКА"), " " + c(TEXT, "Какое число следующее?"), "");
        c.captcha.questionCode = cardText("", " " + heading("ПРОВЕРКА"), " " + c(TEXT, "Перепишите цифры"), "");
        c.captcha.question = cardText("", " " + heading("ПРОВЕРКА"), " " + c(TEXT, "Решите пример"), "");
        c.captcha.mapCode = cardText("", " " + heading("ПРОВЕРКА"), " " + c(TEXT, "Перепишите код с карты в руке"), "");
        c.captcha.mapMath = cardText("", " " + heading("ПРОВЕРКА"), " " + c(TEXT, "Решите пример с карты в руке"), "");
        c.captcha.hintType = " " + c(ACCENT, "➜") + " " + c(TEXT, "Просто напишите ответ в чат") + "  " + c(SOFT_DIM, "или /captcha ОТВЕТ");
        c.captcha.hintOther = " " + c(COMMAND, "<underlined>↻ Другое задание</underlined>");
        c.captcha.title = heading("Проверка");
        c.captcha.blocked = cardText(heading("СЛИШКОМ МНОГО ПОПЫТОК"), "", c(TEXT, "Зайдите снова через {time}"));
        c.captcha.attemptsLeft = warn("Попыток до временной блокировки: {count}");
        c.captcha.subtitle = c(SOFT, "напишите ответ в чат");
        c.captcha.success = ok("Проверка пройдена.");
        c.captcha.invalid = err("Неверный ответ" + arrow() + c(SOFT, "вот новое задание"));
        c.captcha.expired = err("Проверка устарела" + arrow() + c(SOFT, "запросите новую"));
        c.captcha.retry = c(COMMAND, "<underlined>↻ Новая проверка</underlined>");

        c.steps.welcomeNew = "<white>Добро пожаловать, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.welcomeBack = "<white>С возвращением, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.greeting = "<white>Привет, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>";
        c.steps.time = "Осталось: {timeout_duration}";
        problem(c.steps.error.wrongPassword, "Неверный пароль", "проверьте раскладку и Caps Lock");
        problem(c.steps.error.locked, "Слишком много попыток", "подождите и зайдите снова");
        problem(c.steps.error.passwordsMismatch, "Пароли не совпали", "придумайте пароль ещё раз");
        problem(c.steps.error.passwordFormat, "Не та длина пароля", "нужно от {min} до {max} символов");
        problem(c.steps.error.passwordName, "В пароле есть ваш ник", "придумайте другой");
        problem(c.steps.error.passwordCommon, "Слишком простой пароль", "возьмите пару слов и цифры");
        problem(c.steps.error.passwordLeaked, "Этот пароль уже утёк", "придумайте другой");
        problem(c.steps.error.passwordOnlyDigits, "Одни цифры", "добавьте слово");
        problem(c.steps.error.passwordNeedsDigits, "Мало цифр", "нужно хотя бы {digits}");
        problem(c.steps.error.passwordNeedsLetters, "Мало букв", "нужно хотя бы {letters}");
        problem(c.steps.error.totpInvalid, "Неверный код", "возьмите свежий из приложения");
        c.steps.bar.text = "{steps}<color:#6B7682>   |   </color>{time}";
        c.steps.bar.parts.done = "<color:#86EFAC>✔ {step}</color>";
        c.steps.bar.parts.current = "<bold><color:#FFB347>{step}</color></bold>";
        c.steps.bar.parts.later = "<color:#6B7682>{step}</color>";
        c.steps.bar.parts.separator = "<color:#6B7682>  ›  </color>";
        c.steps.bar.parts.time = "<bold><color:#67E8F9>{time}</color></bold>";
        c.steps.bar.parts.timeHurry = "<bold><color:#FFB347>{time}</color></bold>";
        c.steps.bar.error = "<bold><color:#FF8A8A>✖ {error}</color></bold><color:#6B7682>   |   </color>{time}";
        c.steps.card.done = " <color:#86EFAC>●  {step}</color>";
        c.steps.card.current = " <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>";
        c.steps.card.failed = " <color:#FF8A8A>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>";
        c.steps.card.later = " <color:#6B7682>●  {step}</color>";
        c.steps.card.hint = "    <color:#AEB8C2>↳ <italic>{hint}</italic></color>";
        c.steps.card.error = "    <color:#FF8A8A>✖ {error}</color>";
        c.steps.card.advice = "    <color:#AEB8C2>↳ {advice}</color>";
        c.steps.card.result = " <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>{step}</gradient>";
        c.steps.card.resultHint = "    <color:#AEB8C2>↳ {hint}</color>";
        c.steps.card.time = " <color:#6B7682>{text}</color>";
        c.steps.card.timeHurry = " <color:#FFB347>{text}</color>";
        c.steps.screen.title = "<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>";
        c.steps.screen.subtitle = "<color:#AEB8C2>{hint}</color>";
        c.steps.screen.errorTitle = "<color:#FF8A8A>✖ {error}</color>";
        c.steps.screen.errorSubtitle = "<color:#AEB8C2>{advice}</color>";
        step(c.steps.register, "Придумайте пароль", "Пароль придуман", "Пароль", "напишите <color:#FFE29A>в чат</color> · от <color:#A7F3D0>{min}</color> символов", "<color:#FFE29A>/register</color> · от <color:#A7F3D0>{min}</color> символов");
        step(c.steps.repeat, "Повторите пароль", "Пароль повторён", "Повтор", "напишите <color:#FFE29A>тот же</color> ещё раз", "<color:#FFE29A>тот же пароль</color> второй раз");
        step(c.steps.login, "Введите пароль", "Пароль принят", "Пароль", "напишите его <color:#FFE29A>в чат</color>", "<color:#FFE29A>/login</color> <пароль>");
        step(c.steps.totp, "Введите код 2FA", "Код принят", "Код 2FA", "напишите код <color:#FFE29A>в чат</color>", "<color:#FFE29A>/totp verify</color> <код>");
        step(c.steps.join, "В игру", "Вы в игре", "Игра", "приятной игры", "приятной игры");
        c.prompt.howChatRegister = "<color:#FFB347>▶</color> <color:#FFFFFF>Напишите пароль прямо в чат</color>";
        c.prompt.howChatLogin = "<color:#FFB347>▶</color> <color:#FFFFFF>Напишите пароль прямо в чат</color>";
        c.prompt.howCommandRegister = "<click:suggest_command:'/register '><hover:show_text:'Нажмите, чтобы вставить в чат'><color:#FFB347>▶</color> <color:#FFFFFF>Напишите</color> <color:#A7F3D0><underlined>/register</underlined></color></hover></click>";
        c.prompt.howCommandLogin = "<click:suggest_command:'/login '><hover:show_text:'Нажмите, чтобы вставить в чат'><color:#FFB347>▶</color> <color:#FFFFFF>Напишите</color> <color:#A7F3D0><underlined>/login</underlined></color></hover></click>";
        c.prompt.repeatPassword = "<color:#FFB347>▶</color> <color:#FFFFFF>Напишите тот же пароль ещё раз</color>";
        c.welcome.unauthenticated = cardText(" <color:#E8ECF2>С возвращением, <gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "",
                lbl("Введите свой пароль"),
                val("тот, что задали при регистрации"),
                " <color:#69747E>Осталось:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "",
                " {how}");
        c.welcome.unregistered = cardText(" <color:#E8ECF2>Добро пожаловать, <gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "",
                lbl("Придумайте пароль"),
                val("от {min} до {max} символов"),
                " <color:#69747E>Осталось:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "",
                " {how}");
        c.session.restored = "<green>Вход без пароля: тот же адрес и клиент.</green>";
        c.session.clientChanged = "<yellow>Настройки клиента изменились. Введите пароль.</yellow>";
        c.session.clientTotp = "<yellow>Клиент узнан. Введите код 2FA: /totp [код]</yellow>";
        c.auth.registered = cardText(title(OK, "Аккаунт создан, {player}"),
                "",
                lbl("Пароль"),
                " " + c(SOFT_DIM, "↳ ") + passwordHover("наведите, чтобы увидеть", "Ваш пароль", "Не показывайте на стриме"),
                "",
                "",
                action("ЛКМ", "Вставить в чат", "/changepassword ", "Сменить пароль", "Впишите старый и новый пароль"));
        c.auth.wrongPassword = cardText(title(ERROR, "Неверный пароль"),
                "",
                lbl("Проверьте"),
                val("раскладку и Caps Lock"),
                "",
                "",
                action("ЛКМ", "Вставить в чат", "/login ", "Попробовать снова", "Впишите свой пароль"));
        c.auth.passwordsMismatch = cardText(title(ERROR, "Пароли не совпали"),
                "",
                lbl("Что сделать"),
                val("ввести один пароль два раза"),
                "",
                "",
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Впишите пароль два раза"));
        c.auth.passwordFormat = cardText(title(WARN, "Не та длина пароля"),
                "",
                lbl("Нужно"),
                val("от {min} до {max} символов"),
                "",
                "",
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Впишите пароль два раза"));
        c.auth.passwordName = cardText(title(WARN, "Ник в пароле"),
                "",
                lbl("Почему нельзя"),
                val("ник видят все игроки"),
                lbl("Совет"),
                val("пара слов и цифры"),
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Придумайте другой пароль"));
        c.auth.passwordCommon = cardText(title(WARN, "Слишком простой пароль"),
                "",
                lbl("Почему нельзя"),
                val("такие подбирают первыми"),
                lbl("Совет"),
                val("пара слов и цифры"),
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Придумайте другой пароль"));
        c.auth.passwordOnlyDigits = cardText(title(WARN, "Только цифры"),
                "",
                lbl("Почему нельзя"),
                val("цифровые пароли подбирают быстро"),
                lbl("Совет"),
                val("добавьте слово"),
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Придумайте другой пароль"));
        c.auth.passwordNeedsDigits = cardText(title(WARN, "Добавьте цифры"),
                "",
                lbl("Нужно цифр"),
                val("хотя бы {digits}"),
                lbl("Совет"),
                val("слово и год"),
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Придумайте другой пароль"));
        c.auth.passwordNeedsLetters = cardText(title(WARN, "Добавьте буквы"),
                "",
                lbl("Нужно букв"),
                val("хотя бы {letters}"),
                lbl("Совет"),
                val("слово и цифры"),
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Придумайте другой пароль"));
        c.auth.passwordLeakedLogin = cardText(title(WARN, "Ваш пароль утёк"),
                "",
                lbl("Где"),
                val("в открытых базах утечек"),
                lbl("Что сделать"),
                val("/changepassword старый новый"));
        c.auth.passwordLeaked = cardText(title(ERROR, "Пароль уже утёк"),
                "",
                lbl("Где"),
                val("в открытых базах утечек"),
                lbl("Совет"),
                val("смените его и на других сайтах"),
                action("ЛКМ", "Вставить в чат", "/register ", "Ввести заново", "Придумайте другой пароль"));
        c.auth.locked = cardText(title(WARN, "Слишком много попыток"),
                "",
                lbl("Вход закрыт"),
                val("подождите и зайдите снова"));
        c.reminder.urgent = cardText(title(WARN, "Поторопитесь"),
                "",
                lbl("Скоро отключение"),
                val("введите пароль, чтобы остаться"));
        c.view.toCompact = " " + c(SOFT_DIM, "Не помещается?") + " " + link("Краткий вид", "Только текст, без картинки", press("ЛКМ", "Переключить"));
        c.view.toFull = link("Полный вид", "Карточка с картинкой", press("ЛКМ", "Переключить"));
        c.link.code = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "привязка"), "",
                " " + c("#FFB347", "●") + "  " + "<bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>" + "Откройте бота" + "</gradient></bold>",
                "    " + c(SOFT_DIM, "↳ ") + pill("open_url", "{url}", "#67E8F9", "Открыть бота", "{hint}"),
                " " + c(SOFT_DIM, "●  " + "Отправьте ему код"),
                "    " + c(SOFT_DIM, "↳ ") + pill("copy_to_clipboard", "{code}", "#A7F3D0", "{code}", "Нажмите, чтобы скопировать"),
                " " + c(SOFT_DIM, "●  " + "Подтвердите здесь"),
                " " + c(SOFT_DIM, "Код действует {minutes} мин."));
        c.link.confirm = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "привязка"), "",
                " " + c("#86EFAC", "●  " + "Код отправлен"),
                " " + c("#FFB347", "●") + "  " + "<bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>" + "Подтвердите привязку" + "</gradient></bold>",
                "    " + c(SOFT_DIM, "↳ ") + c(VALUE, "{account}"),
                "    " + pill("run_command", "/link accept", "#86EFAC", "✔ " + "Привязать", "Это мой мессенджер. Каждый вход будет спрашивать разрешения там") + "   " + pill("run_command", "/link deny", "#FF8A8A", "✖ " + "Отклонить", "Это не я или ошибка. Ничего не привяжется, отправитель узнает об отказе"), "",
                " " + c(SOFT_DIM, "Не ваш аккаунт? Жмите «Отклонить»"));
        c.link.done = cardText("", " <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient>" + c(SOFT_DIM, "  " + "привязка"), "",
                " " + c("#86EFAC", "●  " + "Код отправлен"),
                " " + c("#86EFAC", "●  " + "Привязка подтверждена"),
                " " + c("#67E8F9", "✦") + "  <gradient:#67E8F9:#A78BFA:#F9A8D4>" + "Вход подтверждается в боте" + "</gradient>",
                "    " + c(SOFT_DIM, "↳ ") + c(VALUE, "{account}"));
        c.link.statusLinked = "  " + c("#86EFAC", "●") + "  " + c(TEXT, "{service}") + "  " + c(VALUE, "{account}") + "   "
                + pill("run_command", "/link remove {id}", "#FF8A8A", "Отвязать", "Вход перестанет подтверждаться в боте");
        c.link.statusLocked = "  " + c("#86EFAC", "●") + "  " + c(TEXT, "{service}") + "  " + c(VALUE, "{account}")
                + c(SOFT_DIM, "   " + "отвязать можно в боте");
        c.link.statusFree = "  " + c(SOFT_DIM, "●") + "  " + c(TEXT, "{service}") + "  " + c(SOFT_DIM, "не привязан") + "   "
                + pill("run_command", "/link {id}", "#67E8F9", "Привязать", "Привязать {service} к аккаунту");
        c.link.reminder = cardText("", "  " + c("#FFB347", "●") + "  " + grad("#FFB347", "#FF772A", "<bold>Аккаунт открыт</bold>"),
                "     " + c(SOFT_DIM, "↳ ") + c(SOFT, "подтверждайте входы в мессенджере"),
                "       " + pill("run_command", "/link", "#67E8F9", "✦ Защитить", "Пустят только вас: каждый вход спросит разрешения в боте") + c(SOFT_DIM, "  это минута"), "");
        c.link.requiredServer = note("#FF8A8A", "#FF5C7A", "{server} пока закрыт", "нужна привязка мессенджера") + "   "
                + pill("run_command", "/link", "#67E8F9", "Привязать", "Показать доступные мессенджеры");
        c.link.unlinkInBot = note("#FFB347", "#FF772A", "Не отсюда", "{service} отвязывается только в боте");
        c.link.unlinkByAdmin = note("#FFB347", "#FF772A", "Только администрация", "попросите отвязать {service}");
        c.link.waiting = note("#67E8F9", "#A78BFA", "Подтвердите вход", "кнопка уже в {service}");
        c.link.disabled = note("#C2CBD3", "#8A8F98", "Привязка выключена", "на этом сервере нет мессенджеров");
        c.link.starting = note("#FFB347", "#FF772A", "{service} просыпается", "повторите через пару секунд");
        c.link.noPending = note("#C2CBD3", "#8A8F98", "Подтверждать нечего", "запрос закрыт или устарел") + "   " + pill("run_command", "/link", "#67E8F9", "Мои привязки", "Посмотреть привязанные мессенджеры");
        c.link.denied = note("#FF8A8A", "#FF5C7A", "Привязка отклонена", "ничего не привязано, аккаунт в порядке");
        c.link.cancelled = note("#C2CBD3", "#8A8F98", "Привязка отменена", "отменили в {service}");
        c.link.removed = note("#86EFAC", "#67E8F9", "{service} отвязан", "вход там больше не подтверждается");
        c.link.notLinked = note("#C2CBD3", "#8A8F98", "{service} не привязан", "отвязывать нечего");
        c.link.usage = usage(use, cmd("/link", "[{services} | remove <мессенджер>]", "/link ", "Привязать мессенджер к аккаунту", l));
        c.link.kicked = screen(WARN, WARN_TO, "Вы отключены", "Это сделали через бота {service}.", "Если это были не вы, смените пароль");
        c.view.saved = ok("Вид сохранён.");
        c.auth.success = ok("Вы вошли в аккаунт. " + c(NAME, "Добро пожаловать!"));
        c.broadcast.message = info(heading("Объявление") + arrow() + c(TEXT, "{message}"));

        c.title.login.success = grad(OK, OK_TO, "<bold>С возвращением</bold>");
        c.subtitle.login.success = c(SOFT, "Приятной игры!");
        c.title.register.success = heading("Аккаунт создан");
        c.subtitle.register.success = c(SOFT, "Добро пожаловать на сервер!");
        c.title.error = grad(ERROR, ERROR_TO, "<bold>Не получилось войти</bold>");
        c.subtitle.error = c(TEXT, "{error}");
        c.title.processingFrames = shimmer("Проверяем пароль");
        c.subtitle.processing = c(SOFT, "Секунду, проверяем");
        c.title.processingCodeFrames = shimmer("Проверяем код 2FA");
        c.subtitle.processingCode = c(SOFT, "Двухэтапная защита");

        c.config.reload.success = ok("Конфигурация перезагружена.");
        c.config.reload.invalid = err("Конфигурация не перезагружена" + arrow() + c(SOFT, "{error}"));
        c.config.reload.failed = err("Не удалось применить конфигурацию" + arrow() + c(SOFT, "{error}"));
        c.config.reload.restartRequired = warn("Раздел " + v("{section}") + c(TEXT, " требует перезапуска прокси."));
        return c;
    }

    public static class Usage {
        public String register = "";
        public String registerSingle = "";
        public String login = "";
        public String logout = "";
        public String changepassword = "";
        public String status = "";
        public String totp = "";
        public String unregister = "";
        public String premium = "";
        public String ui = "";
    }

    public static class Prompt {
        public String unregistered = "";
        public String unauthenticated = "";
        public String authenticated = "";
        public String notLoaded = "";
        public String totpPending = "";
        public String howChatRegister = "";
        public String howChatLogin = "";
        public String howCommandRegister = "";
        public String howCommandLogin = "";
        public String repeatPassword = "";
    }

    /** Ошибка под текущим этапом: что не так и что сделать. */
    public static class Problem {
        public String text = "";
        public String advice = "";
    }

    public static class Problems {
        public Problem wrongPassword = new Problem();
        public Problem locked = new Problem();
        public Problem passwordsMismatch = new Problem();
        public Problem passwordFormat = new Problem();
        public Problem passwordName = new Problem();
        public Problem passwordCommon = new Problem();
        public Problem passwordLeaked = new Problem();
        public Problem passwordOnlyDigits = new Problem();
        public Problem passwordNeedsDigits = new Problem();
        public Problem passwordNeedsLetters = new Problem();
        public Problem totpInvalid = new Problem();
    }

    /** Надпись боссбара. {step} — название этапа, {number}, {total}, {player}, {time}, {steps} — все этапы. */
    public static class Bar {
        public String text = "";
        public String error = "";
        public BarParts parts = new BarParts();
    }

    /** Из чего собираются {steps} и {time}. */
    public static class BarParts {
        public String done = "";
        public String current = "";
        public String later = "";
        public String separator = "";
        public String time = "";
        public String timeHurry = "";
    }

    public static class CardLines {
        public String done = "";
        public String current = "";
        public String failed = "";
        public String later = "";
        public String hint = "";
        public String error = "";
        public String advice = "";
        public String result = "";
        public String resultHint = "";
        public String time = "";
        public String timeHurry = "";
    }

    public static class ScreenLines {
        public String title = "";
        public String subtitle = "";
        public String errorTitle = "";
        public String errorSubtitle = "";
    }

    public static class Steps {
        @ConfigComment("Строки карточки в чате: {step}, {hint}, {error}, {advice}, {text} — строка времени.")
        public CardLines card = new CardLines();
        @ConfigComment("Надпись по центру экрана: {step}, {hint}; при ошибке {error}, {advice}.")
        public ScreenLines screen = new ScreenLines();
        @ConfigComment("Боссбар: text — что написано, error — при ошибке, parts — части для {steps} и {time}.")
        public Bar bar = new Bar();
        public Problems error = new Problems();
        public String greeting = "";
        public String welcomeNew = "";
        public String welcomeBack = "";
        public String time = "";
        public Step register = new Step();
        public Step repeat = new Step();
        public Step login = new Step();
        public Step totp = new Step();
        public Step join = new Step();
    }

    public static class Step {
        public String name = "";
        public String done = "";
        @ConfigKey("short")
        public String shortName = "";
        public String hint = "";
        public String hintCommand = "";
    }

    public static class View {
        public String toCompact = "";
        public String toFull = "";
        public String saved = "";
    }

    public static class Link {
        public String code = "";
        public String confirm = "";
        public String done = "";
        public String waiting = "";
        public String statusLinked = "";
        public String statusFree = "";
        public String statusLocked = "";
        public String unlinkInBot = "";
        public String unlinkByAdmin = "";
        public String disabled = "";
        public String starting = "";
        public String noPending = "";
        public String denied = "";
        public String cancelled = "";
        public String removed = "";
        public String notLinked = "";

        @ConfigComment("Напоминание после входа, если нет ни одной привязки (messengers.yml → link).")
        public String reminder = "";

        @ConfigComment("Сервер только для игроков с привязкой: {server}.")
        public String requiredServer = "";
        public String usage = "";
        public String kicked = "";
    }

    public static class Welcome {
        public String unregistered = "";
        public String unauthenticated = "";
    }

    public static class Result {
        public String success = "";
        public String alreadyRegistered = "";
        public String usernameTaken = "";
        public String invalidUsername = "";
        public String notRegistered = "";
        public String alreadyAuthenticated = "";
        public String notAuthenticated = "";
        public String notJoined = "";
        public String invalidPassword = "";
        public String passwordsDoNotMatch = "";
        public String invalidPasswordFormat = "";
        public String passwordContainsUsername = "";
        public String passwordTooCommon = "";
        public String passwordLeaked = "";
        public String passwordOnlyDigits = "";
        public String passwordNeedsDigits = "";
        public String passwordNeedsLetters = "";
        public String tooManyAttempts = "";
        public String lockedOut = "";
        public String checking = "";
        public String totpRequired = "";
        public String totpInvalid = "";
        public String totpAlreadyEnabled = "";
        public String totpNotEnabled = "";
        public String totpEnabled = "";
        public String totpDisabled = "";
        public String totpSetupRequired = "";
        public String recoveryCodeInvalid = "";
        public String dialogPreferenceUpdated = "";
        public String dialogPreferenceDisabled = "";
        public String operationDenied = "";
        public String additionalVerificationRequired = "";
    }

    public static class Verification {
        @ConfigComment("Заголовок Title при ожидании подтверждения (например в Telegram или Discord).")
        public String waitingTitle = "";

        @ConfigComment("Подзаголовок Title при ожидании подтверждения; доступен плейсхолдер {provider}.")
        public String waitingSubtitle = "";

        @ConfigComment("Сообщение игроку при успешном прохождении дополнительной проверки.")
        public String approved = "";

        @ConfigComment("Сообщение игроку при отклонении дополнительной проверки; плейсхолдер {reason}.")
        public String denied = "";

        @ConfigComment("Ожидание в мессенджере: полоса сверху. {service}, {time}.")
        public String bar = "";

        @ConfigComment("Строки карточки ожидания: заголовок, пройденный этап, текущий, пояснение, время.")
        public String heading = "";
        public String password = "";
        public String step = "";
        public String hint = "";
        public String time = "";

        @ConfigComment("Пароль введён ещё раз, пока запрос уже ждёт ответа.")
        public String stillWaiting = "";

        @ConfigComment("Вход отклонён в мессенджере; время на ответ вышло.")
        public String rejected = "";
        public String expired = "";
    }

    public static class Status {
        public String authenticated = "";
        public String unauthenticated = "";
        public String unregistered = "";
        public String notLoaded = "";
    }

    public static class Access {
        public String blocked = "";
        public String authServerMissing = "";
        public String database = "";
        public String ipOnlineLimit = "";
        public String alreadyOnline = "";
        public String ipRegisteredLimit = "";
        @ConfigComment("Лимит регистраций, когда известны аккаунты с этого IP: {accounts}.")
        public String ipRegisteredLimitAccounts = "";
        public String backendMissing = "";
        @ConfigComment("Сервер не пустил: {server} и {client} — версии, {online} и {max}, {reason} — что ответил сервер.")
        public String backendOldClient = "";
        public String backendNewClient = "";
        public String backendFull = "";
        public String backendRefused = "";
        public String banned = "";
        @ConfigComment("Задержка перезахода: {seconds}, {duration} (вид из config.yml → formats).")
        public String rejoinDelay = "";

        @ConfigComment("Вход в аккаунт заблокирован после неверных паролей: {duration}.")
        public String locked = "";
        public String frozen = "";

        @ConfigComment("Ник не подходит под шаблон из security.yml → nickname: {name}.")
        public String invalidName = "";

        @ConfigComment("Ник в другом регистре, чем при регистрации: {name}, {correct_name}.")
        public String wrongNameCase = "";
    }

    public static class Security {
        public String alert = "";
        public String alertHidden = "";
        public String lineHidden = "";
        public String lineSeenHidden = "";
        public String reveal = "";
        public String conceal = "";
        public String shown = "";
        public String hidden = "";
        public String header = "";
        public String line = "";
        public String lineSeen = "";
        public String actions = "";
        public String empty = "";
        public String acknowledged = "";
        public String unknownPlayer = "";
        public String password = "";
        public String code = "";
        public String denied = "";
    }

    public static class Freeze {
        public String frozen = "";
        public String unfrozen = "";
        public String notFrozen = "";
        public String usage = "";
    }

    public static class Admin {
        public String usage = "";
        public AdminCommands commands = new AdminCommands();
        public ActionSuccess unregister = new ActionSuccess();
        public ActionSuccess changepassword = new ActionSuccess();
        public ActionSuccess forcelogin = new ActionSuccess();
        public ActionSuccess forceregister = new ActionSuccess();
        public ActionSuccess forcepremium = new ActionSuccess();
        public Migrate migrate = new Migrate();
        public ActionSuccess broadcast = new ActionSuccess();
        @ConfigComment("/pnauth info: {player}, {state}, {uuid}, {registered_at}, {registered_ip}, {last_login}, {last_ip}, {totp}, {premium}, {links}, {count}, {blocks}.")
        public Info info = new Info();
        @ConfigComment("/pnauth ip: {ip}, {count}, {player}, {how}, {last_login}.")
        public Ip ip = new Ip();
        @ConfigComment("/pnauth backup: {file}, {accounts}, {size}, {date}, {folder}, {count}, {skipped}, {data}.")
        public Backup backup = new Backup();
        @ConfigComment("Уведомления о мультиаккаунтах (/pnauth alerts): {player}, {ip}, {count}, {accounts}.")
        public Alts alts = new Alts();
        @ConfigComment("/pnauth unlock: {target}, {blocks}, {seconds}, {duration}.")
        public Unlock unlock = new Unlock();
        @ConfigComment("/pnauth freeze и unfreeze: {target}.")
        public Freeze freeze = new Freeze();
        public Unlink unlink = new Unlink();
        @ConfigComment("/pnauth limbo: {type}, {address}, {state}.")
        public Limbo limbo = new Limbo();
        @ConfigComment("/pnauth config: {folder}, {file}, {description}.")
        public Files files = new Files();

        public static class Files {
            public String header = "";
            public String texts = "";
            public String line = "";
            public String missing = "";
        }

        public static class Limbo {
            public String status = "";
            public String off = "";
            public String restarting = "";
        }

        public static class Unlink {
            public String nothing = "";
            public String entry = "";
            public String done = "";
        }

        public static class Unlock {
            public String done = "";
            public String nothing = "";
            public String rejoin = "";
            public String lockout = "";
            public String captcha = "";
            public String captchaEntry = "";
            public String ban = "";
        }

        public static class Alts {
            public String registered = "";
            public String blocked = "";
            public String on = "";
            public String off = "";
        }

        public static class Info {
            public String header = "";
            public String stateAuthenticated = "";
            public String stateWaiting = "";
            public String stateOffline = "";
            public String uuid = "";
            public String registered = "";
            public String lastLogin = "";
            public String protection = "";
            public String links = "";
            public String sameIp = "";
            public String blocks = "";
            public String actions = "";
            public String yes = "";
            public String no = "";
            public String on = "";
            public String off = "";
            public String never = "";
            public String none = "";
        }

        public static class Ip {
            public String header = "";
            public String entry = "";
            public String registeredHere = "";
            public String loggedHere = "";
            public String both = "";
            public String empty = "";
        }

        public static class Backup {
            public String created = "";
            public String header = "";
            public String entry = "";
            public String empty = "";
            public String restored = "";
            public String notFound = "";
            public String error = "";
            public String disabled = "";
        }

        public static class AdminCommands {
            public String unregister = "";
            public String changepassword = "";
            public String forcelogin = "";
            public String forceregister = "";
            public String forcepremium = "";
            public String migrate = "";
            public String broadcast = "";
            public String info = "";
            public String ip = "";
            public String backup = "";
            public String unlock = "";
            public String unlink = "";
            public String limbo = "";
        }

        public static class ActionSuccess {
            public String success = "";
        }

        public static class Migrate {
            public String success = "";
            public String error = "";
        }
    }

    public static class Disconnect {
        public String disconnect = "";
    }

    public static class Totp {
        public String secret = "";
        public String uri = "";
        public String recovery = "";
        public String confirm = "";
    }

    public static class Dialog {
        public String error = "";
        public Register register = new Register();
        public Login login = new Login();

        public static class Register {
            public String title = "";
            public String description = "";
            public String password = "";
            public String repeat = "";
            public String button = "";
        }

        public static class Login {
            public String title = "";
            public String description = "";
            public String password = "";
            public String button = "";
        }
    }

    public static class Reminder {
        public String urgent = "";
        public String login = "";
        public String register = "";
    }

    public static class Kick {
        public String timeout = "";
        @ConfigComment("Пароль или код введены неверно слишком много раз: {duration} — через сколько можно снова.")
        public String locked = "";
        public String frozen = "";
        @ConfigComment("Вход отклонили кнопкой «Не я» в мессенджере: {service}.")
        public String denied = "";
        @ConfigComment("Вход не подтвердили в мессенджере вовремя: {service}.")
        public String expired = "";
    }

    public static class Display {
        public String title = "";
        public String subtitle = "";
        public String actionbar = "";
        @ConfigComment("Текст BossBar во время авторизации (плейсхолдеры: {action}, {seconds}, {time}, {total}).")
        public String bossbar = "";

        @ConfigComment("Подстановка {action} в BossBar, если игрок ещё не зарегистрирован.")
        public String bossbarRegister = "";

        @ConfigComment("Подстановка {action} в BossBar, если игрок уже зарегистрирован и входит.")
        public String bossbarLogin = "";
    }

    public static class Captcha {
        public String mapCode = "";
        public String mapMath = "";
        public String hintType = "";
        public String hintOther = "";
        public String blocked = "";
        public String attemptsLeft = "";
        public String title = "";
        public String subtitle = "";
        public String questionCode = "";
        public String questionSequence = "";
        public String question = "";
        public String success = "";
        public String invalid = "";
        public String expired = "";
        public String retry = "";
    }

    public static class SessionTexts {
        public String restored = "";
        public String clientChanged = "";
        public String clientTotp = "";
    }

    public static class Auth {
        public String success = "";
        @ConfigComment("Сообщение после регистрации; плейсхолдеры {player} и {password}. Уберите {password}, чтобы не показывать пароль.")
        public String registered = "";
        public String wrongPassword = "";
        public String passwordsMismatch = "";
        @ConfigComment("Плейсхолдеры {min} и {max}: допустимая длина пароля.")
        public String passwordFormat = "";
        public String passwordName = "";
        public String passwordCommon = "";
        public String passwordLeaked = "";
        @ConfigComment("Предупреждение после входа: пароль найден в утечках.")
        public String passwordLeakedLogin = "";
        public String passwordOnlyDigits = "";
        @ConfigComment("Плейсхолдер {digits}: сколько цифр нужно.")
        public String passwordNeedsDigits = "";
        @ConfigComment("Плейсхолдер {letters}: сколько букв нужно.")
        public String passwordNeedsLetters = "";
        public String locked = "";
    }

    public static class Broadcast {
        public String message = "";
    }

    public static class Screen {
        public Success login = new Success();
        public Success register = new Success();
        public String error = "";
        public String processing = "";
        public String processingCode = "";
        /** Только для title: кадры по кругу. */
        public List<String> processingFrames = List.of();
        public List<String> processingCodeFrames = List.of();
        /** Тиков на кадр. */

        public static class Success {
            public String success = "";
        }
    }

    public static class ConfigSection {
        public Reload reload = new Reload();

        public static class Reload {
            public String success = "";
            public String invalid = "";
            public String failed = "";
            public String restartRequired = "";
        }
    }
}
