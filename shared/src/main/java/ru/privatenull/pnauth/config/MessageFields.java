package ru.privatenull.pnauth.config;

import static ru.privatenull.pnauth.config.MessageStyle.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.pnfolder.pnlibrary.api.config.ConfigComment;

/** Все тексты pnAuth и их список «ключ → значение». */
class MessageFields extends MessageSections {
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
}
