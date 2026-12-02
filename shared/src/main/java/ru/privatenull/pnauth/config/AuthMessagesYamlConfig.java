package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageCatalog;
import ru.privatenull.pnauth.message.MessageFormat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Editable YAML message schema managed by pnLibrary {@code ConfigScope}.
 *
 * <p>All auth, UI, command, and 2FA verification messages live here with {@code KEBAB_CASE} naming.
 */
public class AuthMessagesYamlConfig {
    @ConfigComment("Сообщение при вызове команды игрока из консоли.")
    public String onlyPlayer = "";

    @ConfigComment("Общая ошибка выполнения операции авторизации.")
    public String operationError = "";

    @ConfigComment("Недостаточно прав для выполнения команды.")
    public String noPermission = "";

    @ConfigComment("Указанный игрок не найден.")
    public String playerNotFound = "";

    @ConfigComment("Строки справки по командам авторизации.")
    public List<String> help = List.of();

    @ConfigComment("Шаблоны использования команд для игроков.")
    public Usage usage = new Usage();

    @ConfigComment("Подсказки статуса в ActionBar/BossBar и при входе.")
    public Prompt prompt = new Prompt();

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
        AuthMessagesYamlConfig config = new AuthMessagesYamlConfig();
        Map<String, Object> defaults = MessageCatalog.defaults(locale);
        applyFlat(config, "", defaults);
        return config;
    }

    public AuthMessages toAuthMessages(MessageFormat format) {
        Map<String, Object> flat = new LinkedHashMap<>();
        collectFlat(this, "", flat);
        return AuthMessages.of(flat, format);
    }

    private static void applyFlat(Object target, String prefix, Map<String, Object> source) {
        for (Field field : target.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            String fullKey = prefix.isEmpty()
                    ? toKebab(field.getName())
                    : prefix + "." + toKebab(field.getName());
            try {
                if (field.getType() == String.class) {
                    Object raw = lookup(source, fullKey);
                    if (raw != null) {
                        field.set(target, String.valueOf(raw));
                    }
                } else if (List.class.isAssignableFrom(field.getType())) {
                    Object raw = lookup(source, fullKey);
                    if (raw instanceof List<?> list) {
                        field.set(target, list.stream().map(String::valueOf).toList());
                    }
                } else {
                    Object nested = field.get(target);
                    if (nested == null) {
                        nested = field.getType().getDeclaredConstructor().newInstance();
                        field.set(target, nested);
                    }
                    applyFlat(nested, fullKey, source);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static void collectFlat(Object source, String prefix, Map<String, Object> out) {
        for (Field field : source.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            String fullKey = prefix.isEmpty()
                    ? toKebab(field.getName())
                    : prefix + "." + toKebab(field.getName());
            try {
                Object value = field.get(source);
                if (value == null) {
                    continue;
                }
                if (value instanceof String || value instanceof List<?>) {
                    out.put(fullKey, value);
                } else {
                    collectFlat(value, fullKey, out);
                }
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    private static Object lookup(Map<String, Object> source, String kebabKey) {
        Object direct = source.get(kebabKey);
        if (direct != null) {
            return direct;
        }
        return source.get(kebabKey.replace('-', '_'));
    }

    private static String toKebab(String camelCase) {
        StringBuilder sb = new StringBuilder(camelCase.length() + 4);
        for (int i = 0; i < camelCase.length(); i++) {
            char c = camelCase.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('-');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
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
        public String tooManyAttempts = "";
        public String lockedOut = "";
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
        public String ipRegisteredLimit = "";
        public String backendMissing = "";
        public String banned = "";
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

        public static class AdminCommands {
            public String unregister = "";
            public String changepassword = "";
            public String forcelogin = "";
            public String forceregister = "";
            public String forcepremium = "";
            public String migrate = "";
            public String broadcast = "";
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
        public String login = "";
        public String register = "";
    }

    public static class Kick {
        public String timeout = "";
    }

    public static class Display {
        public String title = "";
        public String subtitle = "";
        public String actionbar = "";
        public String bossbar = "";
    }

    public static class Captcha {
        public String prompt = "";
        public String option = "";
        public String hover = "";
        public String success = "";
        public String invalid = "";
        public String expired = "";
        public String locked = "";
        public String retry = "";
    }

    public static class Auth {
        public String success = "";
    }

    public static class Broadcast {
        public String message = "";
    }

    public static class Screen {
        public Success login = new Success();
        public Success register = new Success();
        public String error = "";
        public String processing = "";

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
