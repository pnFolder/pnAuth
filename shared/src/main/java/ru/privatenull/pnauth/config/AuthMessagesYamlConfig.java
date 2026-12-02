package ru.privatenull.pnauth.config;

import org.pnfolder.pnlibrary.api.config.ConfigComment;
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
    private static final String PREFIX =
            "<dark_gray>[<gradient:#a855f7:#38bdf8><bold>pnAuth</bold></gradient>]</dark_gray>";

    private static final Set<String> CAPTCHA_MESSAGES = Set.of(
            "captcha.prompt",
            "captcha.success",
            "captcha.invalid",
            "captcha.expired",
            "captcha.locked"
    );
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
        String normalized = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return "ru".equals(normalized) ? russian() : english();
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
                    || raw.toLowerCase(Locale.ROOT).contains("pnauth")) {
                continue;
            }
            String color;
            if (successKey(key)) {
                color = "green";
            } else if (errorKey(key)) {
                color = "red";
            } else {
                color = "gray";
            }
            values.put(key, PREFIX + " <" + color + ">" + raw + "</" + color + ">");
            changed = true;
        }
        return changed;
    }

    private static boolean chatKey(String key) {
        return "only-player".equals(key)
                || "operation-error".equals(key)
                || "no-permission".equals(key)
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
        m.put("result.too_many_attempts", result.tooManyAttempts);
        m.put("result.locked_out", result.lockedOut);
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

        m.put("verification.waiting-title", verification.waitingTitle);
        m.put("verification.waiting-subtitle", verification.waitingSubtitle);
        m.put("verification.approved", verification.approved);
        m.put("verification.denied", verification.denied);

        m.put("status.authenticated", status.authenticated);
        m.put("status.unauthenticated", status.unauthenticated);
        m.put("status.unregistered", status.unregistered);
        m.put("status.not_loaded", status.notLoaded);

        m.put("access.blocked", access.blocked);
        m.put("access.auth_server_missing", access.authServerMissing);
        m.put("access.database", access.database);
        m.put("access.ip_online_limit", access.ipOnlineLimit);
        m.put("access.ip_registered_limit", access.ipRegisteredLimit);
        m.put("access.backend_missing", access.backendMissing);
        m.put("access.banned", access.banned);

        m.put("admin.usage", admin.usage);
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

        m.put("display.title", display.title);
        m.put("display.subtitle", display.subtitle);
        m.put("display.actionbar", display.actionbar);
        m.put("display.bossbar", display.bossbar);

        m.put("captcha.prompt", captcha.prompt);
        m.put("captcha.option", captcha.option);
        m.put("captcha.hover", captcha.hover);
        m.put("captcha.success", captcha.success);
        m.put("captcha.invalid", captcha.invalid);
        m.put("captcha.expired", captcha.expired);
        m.put("captcha.locked", captcha.locked);
        m.put("captcha.retry", captcha.retry);

        m.put("auth.success", auth.success);
        m.put("broadcast.message", broadcast.message);

        m.put("title.login.success", title.login.success);
        m.put("title.register.success", title.register.success);
        m.put("title.error", title.error);
        m.put("title.processing", title.processing);

        m.put("subtitle.login.success", subtitle.login.success);
        m.put("subtitle.register.success", subtitle.register.success);
        m.put("subtitle.error", subtitle.error);
        m.put("subtitle.processing", subtitle.processing);

        m.put("config.reload.success", config.reload.success);
        m.put("config.reload.invalid", config.reload.invalid);
        m.put("config.reload.failed", config.reload.failed);
        m.put("config.reload.restart-required", config.reload.restartRequired);
        return m;
    }

    private static AuthMessagesYamlConfig english() {
        AuthMessagesYamlConfig c = new AuthMessagesYamlConfig();
        c.onlyPlayer = "This command is available only to players.";
        c.operationError = "The authentication operation could not be completed.";
        c.noPermission = "You do not have permission.";
        c.playerNotFound = "Player not found.";
        c.help = List.of(
                "&eAuthentication commands:",
                "&f/register <password> <confirmation>",
                "&f/login <password>",
                "&f/logout",
                "&f/changepassword <old> <new>",
                "&f/totp enable <password> | verify <code> | disable <password> <code>",
                "&f/status"
        );

        c.usage.register = "Usage: /register <password> <confirmation>";
        c.usage.registerSingle = "Usage: /register <password>";
        c.usage.login = "Usage: /login <password>";
        c.usage.logout = "Usage: /logout";
        c.usage.changepassword = "Usage: /changepassword <old> <new>";
        c.usage.status = "Usage: /status";
        c.usage.totp = "Usage: /totp enable <password> | verify <code> | disable <password> <code>";
        c.usage.unregister = "Usage: /unregister <password>";
        c.usage.premium = "Usage: /premium";
        c.usage.ui = "Usage: /auth ui <auto|on|off>";

        c.prompt.unregistered = "Account is not registered. Use /register <password> <confirmation>.";
        c.prompt.unauthenticated = "Enter your password with /login <password>.";
        c.prompt.authenticated = "You are authenticated.";
        c.prompt.notLoaded = "Your profile is still loading; try again in a moment.";
        c.prompt.totpPending = "Enter your 2FA code with /totp verify <code>.";

        c.result.success = "Done.";
        c.result.alreadyRegistered = "This account is already registered.";
        c.result.usernameTaken = "This username is already taken.";
        c.result.invalidUsername = "The username is invalid.";
        c.result.notRegistered = "The account is not registered.";
        c.result.alreadyAuthenticated = "You are already authenticated.";
        c.result.notAuthenticated = "Log in first.";
        c.result.notJoined = "Your profile is not loaded yet; try again in a moment.";
        c.result.invalidPassword = "Invalid password.";
        c.result.passwordsDoNotMatch = "Passwords do not match.";
        c.result.invalidPasswordFormat = "The password length is invalid.";
        c.result.tooManyAttempts = "Too many login attempts.";
        c.result.lockedOut = "Login is temporarily locked. Try again later.";
        c.result.totpRequired = "Enter your two-factor code: /totp verify <code>.";
        c.result.totpInvalid = "Invalid two-factor code.";
        c.result.totpAlreadyEnabled = "Two-factor authentication is already enabled.";
        c.result.totpNotEnabled = "Two-factor authentication is not enabled.";
        c.result.totpEnabled = "Two-factor authentication enabled.";
        c.result.totpDisabled = "Two-factor authentication disabled.";
        c.result.totpSetupRequired = "Start setup with /totp enable first.";
        c.result.recoveryCodeInvalid = "Invalid recovery code.";
        c.result.dialogPreferenceUpdated = "Dialog UI preference updated.";
        c.result.dialogPreferenceDisabled = "Players cannot change the dialog UI preference.";
        c.result.operationDenied = "This operation was denied by a security policy.";
        c.result.additionalVerificationRequired = "Additional verification is required. Check the linked service.";

        c.verification.waitingTitle = "<aqua>Confirm your login</aqua>";
        c.verification.waitingSubtitle = "<gray>Check {provider}</gray>";
        c.verification.approved = "<green>Verification approved!</green>";
        c.verification.denied = "<red>Verification denied: {reason}</red>";

        c.status.authenticated = "Status: authenticated.";
        c.status.unauthenticated = "Status: login required.";
        c.status.unregistered = "Status: registration required.";
        c.status.notLoaded = "Status: profile is loading.";

        c.access.blocked = "Authenticate first.";
        c.access.authServerMissing = "&cAuthentication server was not found: {server}";
        c.access.database = "&cThe database could not verify this connection.";
        c.access.ipOnlineLimit = "Too many accounts are already connected from this IP.";
        c.access.ipRegisteredLimit = "Too many accounts are registered from this IP.";
        c.access.backendMissing = "The backend server is unavailable.";
        c.access.banned = "This connection is temporarily blocked.";

        c.admin.usage = "Usage: /auth <unregister|changepassword|forcelogin|forceregister|forcepremium|broadcast|migrate>";
        c.admin.commands.unregister = "Usage: /auth unregister <player>";
        c.admin.commands.changepassword = "Usage: /auth changepassword <player> <password>";
        c.admin.commands.forcelogin = "Usage: /auth forcelogin <player>";
        c.admin.commands.forceregister = "Usage: /auth forceregister <player> <password>";
        c.admin.commands.forcepremium = "Usage: /auth forcepremium <player>";
        c.admin.commands.migrate = "Usage: /auth migrate <TIAUTH|AUTHME|MCAUTH|LIMBOAUTH|NLOGIN> <JDBC URL> [user] [password]";
        c.admin.commands.broadcast = "Usage: /auth broadcast <message>";
        c.admin.unregister.success = "Account {player} was deleted.";
        c.admin.changepassword.success = "Password for {player} was changed.";
        c.admin.forcelogin.success = "Player {player} was force-authenticated.";
        c.admin.forceregister.success = "Account for {player} was registered.";
        c.admin.forcepremium.success = "Premium mode for {player} was changed.";
        c.admin.migrate.success = "Imported accounts: {count}.";
        c.admin.migrate.error = "Database migration failed.";
        c.admin.broadcast.success = "Announcement sent to all players.";

        c.logout.disconnect = "You have logged out.";
        c.unregister.disconnect = "Your account was deleted.";

        c.totp.secret = "2FA secret: {secret}";
        c.totp.uri = "Authenticator URI: {uri}";
        c.totp.recovery = "Recovery codes: {codes}";
        c.totp.confirm = "Confirm setup with /totp verify <code>";

        c.dialog.register.title = "Registration";
        c.dialog.register.description = "Create a password for this account.";
        c.dialog.register.password = "Password";
        c.dialog.register.repeat = "Repeat password";
        c.dialog.register.button = "Register";
        c.dialog.login.title = "Login";
        c.dialog.login.description = "Enter your password to continue.";
        c.dialog.login.password = "Password";
        c.dialog.login.button = "Log in";
        c.dialog.error = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>{error}</red> <gray>The dialog was closed.</gray> <auth:open_dialog><hover:show_text:'<gray>Click to reopen the dialog</gray>'><gradient:#a855f7:#38bdf8><bold>[Try again]</bold></gradient></hover></auth>";

        c.reminder.login = "Log in with /login <password>.";
        c.reminder.register = "Register with /register <password> <confirmation>.";
        c.kick.timeout = "You did not authenticate in time.";

        c.display.title = "Authentication";
        c.display.subtitle = "Enter your login command";
        c.display.actionbar = "Authenticate to continue";
        c.display.bossbar = "Waiting for authentication";

        c.captcha.prompt = "&8[&d&lpnAuth&8] &fSecurity check: click number &d{answer}&f:";
        c.captcha.option = "&8[&d{value}&8]";
        c.captcha.hover = "&7Click to confirm";
        c.captcha.success = "&aSecurity check passed.";
        c.captcha.invalid = "&cWrong option. Try again.";
        c.captcha.expired = "&cThe challenge expired. Request a new one.";
        c.captcha.locked = "&cToo many incorrect attempts.";
        c.captcha.retry = "&d[New challenge]";

        c.auth.success = "&8[&d&lpnAuth&8] &aYou have successfully logged in. Welcome!";
        c.broadcast.message = "&8[&d&lAnnouncement&8] &f{message}";

        c.title.login.success = "<gradient:#55FF55:#00AA00><bold>WELCOME BACK</bold></gradient>";
        c.subtitle.login.success = "<gradient:#AAFFAA:#FFFFFF>Successfully authenticated!</gradient>";
        c.title.register.success = "<gradient:#55FFFF:#00AAFF><bold>REGISTRATION SUCCESS</bold></gradient>";
        c.subtitle.register.success = "<gradient:#AAFFFF:#FFFFFF>Welcome to the server!</gradient>";
        c.title.error = "<gradient:#FF5555:#AA0000><bold>AUTHENTICATION ERROR</bold></gradient>";
        c.subtitle.error = "<gradient:#FFAAAA:#FFFFFF>{error}</gradient>";
        c.title.processing = "VERIFYING PASSWORD...";
        c.subtitle.processing = "<gradient:#8b5cf6:#38bdf8>Please wait a moment...</gradient>";

        c.config.reload.success = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <green>Configuration reloaded successfully.</green>";
        c.config.reload.invalid = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>Configuration was not reloaded:</red> <gray>{error}</gray>";
        c.config.reload.failed = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>Could not apply configuration:</red> <gray>{error}</gray>";
        c.config.reload.restartRequired = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <yellow>Changes in {section} require a proxy restart.</yellow>";
        return c;
    }

    private static AuthMessagesYamlConfig russian() {
        AuthMessagesYamlConfig c = new AuthMessagesYamlConfig();
        c.onlyPlayer = "Эта команда доступна только игрокам.";
        c.operationError = "Не удалось выполнить операцию авторизации.";
        c.noPermission = "Недостаточно прав.";
        c.playerNotFound = "Игрок не найден.";
        c.help = List.of(
                "&eКоманды авторизации:",
                "&f/register <пароль> <повтор>",
                "&f/login <пароль>",
                "&f/logout",
                "&f/changepassword <старый> <новый>",
                "&f/totp enable <пароль> | verify <код> | disable <пароль> <код>",
                "&f/status"
        );

        c.usage.register = "Использование: /register <пароль> <повтор>";
        c.usage.registerSingle = "Использование: /register <пароль>";
        c.usage.login = "Использование: /login <пароль>";
        c.usage.logout = "Использование: /logout";
        c.usage.changepassword = "Использование: /changepassword <старый> <новый>";
        c.usage.status = "Использование: /status";
        c.usage.totp = "Использование: /totp enable <пароль> | verify <код> | disable <пароль> <код>";
        c.usage.unregister = "Использование: /unregister <пароль>";
        c.usage.premium = "Использование: /premium";
        c.usage.ui = "Использование: /auth ui <auto|on|off>";

        c.prompt.unregistered = "Аккаунт не зарегистрирован. Используйте /register <пароль> <повтор>.";
        c.prompt.unauthenticated = "Введите пароль: /login <пароль>.";
        c.prompt.authenticated = "Вы авторизованы.";
        c.prompt.notLoaded = "Профиль загружается, повторите попытку через секунду.";
        c.prompt.totpPending = "Введите код 2FA: /totp verify <код>.";

        c.result.success = "Готово.";
        c.result.alreadyRegistered = "Этот аккаунт уже зарегистрирован.";
        c.result.usernameTaken = "Это имя уже занято.";
        c.result.invalidUsername = "Недопустимое имя игрока.";
        c.result.notRegistered = "Аккаунт не зарегистрирован.";
        c.result.alreadyAuthenticated = "Вы уже авторизованы.";
        c.result.notAuthenticated = "Сначала войдите в аккаунт.";
        c.result.notJoined = "Профиль ещё не загружен, повторите попытку через секунду.";
        c.result.invalidPassword = "Неверный пароль.";
        c.result.passwordsDoNotMatch = "Пароли не совпадают.";
        c.result.invalidPasswordFormat = "Недопустимая длина пароля.";
        c.result.tooManyAttempts = "Слишком много попыток входа.";
        c.result.lockedOut = "Вход временно заблокирован. Попробуйте позже.";
        c.result.totpRequired = "Введите код двухфакторной аутентификации: /totp verify <код>.";
        c.result.totpInvalid = "Неверный двухфакторный код.";
        c.result.totpAlreadyEnabled = "Двухфакторная аутентификация уже включена.";
        c.result.totpNotEnabled = "Двухфакторная аутентификация не включена.";
        c.result.totpEnabled = "Двухфакторная аутентификация включена.";
        c.result.totpDisabled = "Двухфакторная аутентификация отключена.";
        c.result.totpSetupRequired = "Сначала начните настройку командой /totp enable.";
        c.result.recoveryCodeInvalid = "Неверный код восстановления.";
        c.result.dialogPreferenceUpdated = "Настройка dialog UI изменена.";
        c.result.dialogPreferenceDisabled = "Игрокам запрещено менять настройку dialog UI.";
        c.result.operationDenied = "Операция запрещена дополнительной политикой безопасности.";
        c.result.additionalVerificationRequired = "Требуется дополнительное подтверждение. Проверьте привязанный сервис.";

        c.verification.waitingTitle = "<aqua>Подтвердите вход</aqua>";
        c.verification.waitingSubtitle = "<gray>Проверьте {provider}</gray>";
        c.verification.approved = "<green>Вход подтверждён!</green>";
        c.verification.denied = "<red>Подтверждение отклонено: {reason}</red>";

        c.status.authenticated = "Статус: авторизован.";
        c.status.unauthenticated = "Статус: требуется вход.";
        c.status.unregistered = "Статус: требуется регистрация.";
        c.status.notLoaded = "Статус: профиль загружается.";

        c.access.blocked = "Сначала авторизуйтесь.";
        c.access.authServerMissing = "&cСервер авторизации не найден: {server}";
        c.access.database = "&cНе удалось проверить подключение к базе данных.";
        c.access.ipOnlineLimit = "С этого IP уже подключено слишком много аккаунтов.";
        c.access.ipRegisteredLimit = "С этого IP уже зарегистрировано слишком много аккаунтов.";
        c.access.backendMissing = "Игровой сервер недоступен.";
        c.access.banned = "Это подключение временно заблокировано.";

        c.admin.usage = "Использование: /auth <unregister|changepassword|forcelogin|forceregister|forcepremium|broadcast|migrate>";
        c.admin.commands.unregister = "Использование: /auth unregister <игрок>";
        c.admin.commands.changepassword = "Использование: /auth changepassword <игрок> <пароль>";
        c.admin.commands.forcelogin = "Использование: /auth forcelogin <игрок>";
        c.admin.commands.forceregister = "Использование: /auth forceregister <игрок> <пароль>";
        c.admin.commands.forcepremium = "Использование: /auth forcepremium <игрок>";
        c.admin.commands.migrate = "Использование: /auth migrate <TIAUTH|AUTHME|MCAUTH|LIMBOAUTH|NLOGIN> <JDBC URL> [user] [password]";
        c.admin.commands.broadcast = "Использование: /auth broadcast <сообщение>";
        c.admin.unregister.success = "Аккаунт игрока {player} удалён.";
        c.admin.changepassword.success = "Пароль игрока {player} изменён.";
        c.admin.forcelogin.success = "Игрок {player} принудительно авторизован.";
        c.admin.forceregister.success = "Аккаунт игрока {player} зарегистрирован.";
        c.admin.forcepremium.success = "Premium-режим игрока {player} изменён.";
        c.admin.migrate.success = "Импортировано аккаунтов: {count}.";
        c.admin.migrate.error = "Не удалось выполнить миграцию базы данных.";
        c.admin.broadcast.success = "Сообщение отправлено всем игрокам.";

        c.logout.disconnect = "Вы вышли из аккаунта.";
        c.unregister.disconnect = "Ваш аккаунт удалён.";

        c.totp.secret = "Секрет 2FA: {secret}";
        c.totp.uri = "Ссылка для приложения: {uri}";
        c.totp.recovery = "Коды восстановления: {codes}";
        c.totp.confirm = "Подтвердите настройку: /totp verify <код>";

        c.dialog.register.title = "Регистрация";
        c.dialog.register.description = "Создайте пароль для этого аккаунта.";
        c.dialog.register.password = "Пароль";
        c.dialog.register.repeat = "Повторите пароль";
        c.dialog.register.button = "Зарегистрироваться";
        c.dialog.login.title = "Авторизация";
        c.dialog.login.description = "Введите пароль, чтобы продолжить.";
        c.dialog.login.password = "Пароль";
        c.dialog.login.button = "Войти";
        c.dialog.error = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>{error}</red> <gray>Окно закрыто.</gray> <auth:open_dialog><hover:show_text:'<gray>Нажмите, чтобы снова открыть окно</gray>'><gradient:#a855f7:#38bdf8><bold>[Повторить вход]</bold></gradient></hover></auth>";

        c.reminder.login = "Войдите: /login <пароль>.";
        c.reminder.register = "Зарегистрируйтесь: /register <пароль> <повтор>.";
        c.kick.timeout = "Время на авторизацию истекло.";

        c.display.title = "Авторизация";
        c.display.subtitle = "Введите команду входа";
        c.display.actionbar = "Авторизуйтесь, чтобы продолжить";
        c.display.bossbar = "Ожидание авторизации";

        c.captcha.prompt = "&8[&d&lpnAuth&8] &fПроверка безопасности: нажмите число &d{answer}&f:";
        c.captcha.option = "&8[&d{value}&8]";
        c.captcha.hover = "&7Нажмите, чтобы подтвердить";
        c.captcha.success = "&aПроверка пройдена.";
        c.captcha.invalid = "&cНеверный вариант. Попробуйте ещё раз.";
        c.captcha.expired = "&cПроверка устарела. Получите новую.";
        c.captcha.locked = "&cСлишком много неверных попыток.";
        c.captcha.retry = "&d[Пройти проверку]";

        c.auth.success = "&8[&d&lpnAuth&8] &aВы успешно авторизовались. Добро пожаловать!";
        c.broadcast.message = "&8[&d&lОбъявление&8] &f{message}";

        c.title.login.success = "<gradient:#55FF55:#00AA00><bold>УСПЕШНЫЙ ВХОД</bold></gradient>";
        c.subtitle.login.success = "<gradient:#AAFFAA:#FFFFFF>Вы успешно авторизовались!</gradient>";
        c.title.register.success = "<gradient:#55FFFF:#00AAFF><bold>РЕГИСТРАЦИЯ ЗАВЕРШЕНА</bold></gradient>";
        c.subtitle.register.success = "<gradient:#AAFFFF:#FFFFFF>Вы успешно зарегистрировались!</gradient>";
        c.title.error = "<gradient:#FF5555:#AA0000><bold>ОШИБКА ВХОДА</bold></gradient>";
        c.subtitle.error = "<gradient:#FFAAAA:#FFFFFF>{error}</gradient>";
        c.title.processing = "ПРОВЕРКА ПАРОЛЯ...";
        c.subtitle.processing = "<gradient:#8b5cf6:#38bdf8>Пожалуйста, подождите...</gradient>";

        c.config.reload.success = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <green>Конфигурация успешно перезагружена.</green>";
        c.config.reload.invalid = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>Конфигурация не перезагружена:</red> <gray>{error}</gray>";
        c.config.reload.failed = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>Не удалось применить конфигурацию:</red> <gray>{error}</gray>";
        c.config.reload.restartRequired = "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <yellow>Изменения раздела {section} требуют перезапуска прокси.</yellow>";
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
