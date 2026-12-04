package ru.privatenull.pnauth.config;

import java.util.List;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigKey;

/** Разделы текстов: по классу на раздел, у каждого ключа комментарий. */
class MessageSections {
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
