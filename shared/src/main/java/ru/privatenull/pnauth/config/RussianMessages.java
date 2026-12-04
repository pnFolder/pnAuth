package ru.privatenull.pnauth.config;

import static ru.privatenull.pnauth.config.MessageStyle.*;

import java.util.List;

/** Встроенные тексты на русском. */
final class RussianMessages {
    private RussianMessages() {
    }

    static AuthMessagesYamlConfig create() {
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
}
