package ru.privatenull.pnauth.verification.bot;

import java.util.Locale;
import org.pnfolder.pnlibrary.api.config.ConfigLines;

/**
 * Тексты бота. Плейсхолдеры: {@code {service}} — название мессенджера, {@code {command}} — команда привязки
 * в игре, {@code {player}}, {@code {ip}}, {@code {max}}, {@code {password}} и поля меню.
 */
public class BotTexts {
    public ConfigLines welcome = ConfigLines.of("👋 <b>Привет!</b> Я бот сервера.\n\n<blockquote>1. Зайдите на сервер\n2. Введите <code>{command}</code>\n3. Пришлите мне код</blockquote>");
    public ConfigLines codeUnknown = ConfigLines.of("❌ <b>Код не подошёл</b>\n<blockquote>Он устарел или введён с ошибкой.\nНовый: <code>{command}</code></blockquote>");
    public ConfigLines confirmInGame = ConfigLines.of("🔗 <b>Почти готово</b>\n<blockquote>Зайдите в игру как <b>{player}</b> и нажмите «Привязать» в чате.</blockquote>");
    public ConfigLines playerOffline = ConfigLines.of("💤 <b>{player} не в игре</b>\n<blockquote>Зайдите на сервер и введите <code>{command}</code> заново.</blockquote>");
    public ConfigLines linked = ConfigLines.of("✅ <b>{player}</b> привязан\n\n<blockquote>Теперь вход в аккаунт подтверждается здесь.</blockquote>");
    public ConfigLines tooMany = ConfigLines.of("📦 <b>Мест больше нет</b>\n<blockquote>К этому {service} привязано аккаунтов: {max}.\nОтвяжите один в меню.</blockquote>");
    public ConfigLines linkAccepted = ConfigLines.of("✅ <b>Подтверждено в игре</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines linkRejected = ConfigLines.of("⛔ <b>Привязку отклонили</b>\n<blockquote>Владелец <b>{player}</b> нажал «Отклонить» в игре.</blockquote>");
    public ConfigLines linkCancelled = ConfigLines.of("✖ <b>Привязка отменена</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines securityAlert = ConfigLines.of("🛡 <b>Кто-то подбирает пароль</b>\n<blockquote>👤 {player}\n🔁 Неверных попыток: {count}\n🌐 IP: <code>{ip}</code>\n📍 {place}\nЕсли это не вы — смените пароль.</blockquote>");
    public ConfigLines adminIncident = ConfigLines.of("🚨 <b>Сбой защиты аккаунтов</b>\n<blockquote>{kind}\n{detail}</blockquote>");
    public ConfigLines securityAcknowledged =ConfigLines.of("✔ <b>Отмечено</b>\n<blockquote>👤 {player}\nБольше не напоминаем об этих попытках.</blockquote>");
    public ConfigLines nothingToConfirm = ConfigLines.of("🌙 <b>Подтверждать нечего</b>\n<blockquote>Запрос уже закрыт или устарел.</blockquote>");
    public ConfigLines loginRequest = ConfigLines.of("🔐 <b>Вход в аккаунт {player}</b>\n\n<blockquote>🌐 IP: <code>{ip}</code>\n📍 {place}</blockquote>\nЕсли это не вы, нажмите «Не я» и смените пароль.");
    /** {methods} — способ входа, {place} — город и страна, если известны (иначе строка пропадает). */
    public ConfigLines linksClosed = ConfigLines.of("🔒 <b>Новые привязки закрыты</b>\n<blockquote>Сейчас привязать аккаунт нельзя. Попробуйте позже или спросите администратора.</blockquote>");
    public ConfigLines linkNoRole = ConfigLines.of("⛔ Привязать аккаунт через этот канал могут только игроки с нужной ролью.");
    public ConfigLines subscribeRequired =ConfigLines.of("📣 <b>Сначала подпишитесь</b>\n<blockquote>Канал: {channel}\nПотом пришлите код ещё раз.</blockquote>");
    public ConfigLines loginDone =ConfigLines.of("🔓 <b>Вход выполнен</b>\n<blockquote>👤 {player}\n🔑 Способ: {methods}\n🌐 IP: <code>{ip}</code>\n📍 {place}</blockquote>\nЕсли это не вы, смените пароль.");
    public String methodPassword = "пароль";
    public String methodTotp = "пароль и код 2FA";
    public String methodPremium = "лицензия Mojang";
    public String methodSession = "прошлая сессия";
    public ConfigLines loginApproved = ConfigLines.of("✅ <b>Вход подтверждён</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines loginDenied = ConfigLines.of("⛔ <b>Вход отклонён</b>\n<blockquote>👤 {player}\nЕсли это были не вы, смените пароль.</blockquote>");
    public ConfigLines loginExpired = ConfigLines.of("⌛ <b>Запрос устарел</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines menu = ConfigLines.of("👤 <b>{player}</b>\n\n<blockquote>{online}\n🕒 Был: <b>{last_login}</b>\n🌐 IP: <code>{ip}</code>\n🛡 Подтверждение: <b>{confirm}</b></blockquote>");
    public ConfigLines online = ConfigLines.of("🟢 в игре");
    public ConfigLines offline = ConfigLines.of("⚪ не в сети");
    public ConfigLines enabled = ConfigLines.of("включено");
    public ConfigLines disabled = ConfigLines.of("выключено");
    public ConfigLines never = ConfigLines.of("ещё не было");
    public ConfigLines select = ConfigLines.of("Выберите аккаунт:");
    public ConfigLines kicked = ConfigLines.of("🚪 <b>Отключён от сервера</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines notOnline = ConfigLines.of("💤 <b>{player} сейчас не в игре</b>");
    public ConfigLines passwordReset = ConfigLines.of("🔑 Новый пароль для <b>{player}</b>:\n<tg-spoiler>{password}</tg-spoiler>\n\n"
        + "Смените его в игре: <code>/changepassword</code>");
    public ConfigLines unlinkAsk = ConfigLines.of("Отвязать <b>{player}</b> от этого {service}?");
    public ConfigLines unlinked = ConfigLines.of("🔓 <b>Аккаунт отвязан</b>\n<blockquote>👤 {player}\nВход здесь больше не подтверждается.</blockquote>");
    public ConfigLines notLinked = ConfigLines.of("🔗 <b>Не привязан</b>\n<blockquote>Этот аккаунт не связан с вашим {service}.</blockquote>");
    public ConfigLines failed = ConfigLines.of("⚠️ <b>Не получилось</b>\n<blockquote>Попробуйте ещё раз.</blockquote>");
    public ConfigLines help = ConfigLines.of("❓ <b>Что умеет бот</b>\n\n✏️ сменить пароль\n🎲 выдать случайный пароль\n🚪 отключить аккаунт от сервера\n🛡 включить или выключить подтверждение входа\n❌ отвязать аккаунт\n\nНовый аккаунт: зайдите в игру и введите <code>{command}</code>.");
    public ConfigLines askPassword = ConfigLines.of("✏️ <b>Новый пароль для {player}</b>\n\nНапишите его следующим сообщением. Я сразу удалю это сообщение из чата.");
    public ConfigLines passwordChanged = ConfigLines.of("✅ <b>Пароль изменён</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines passwordRejected = ConfigLines.of("⛔ Такой пароль не подходит: {reason}.\nНапишите другой.");
    public ConfigLines badLength = ConfigLines.of("неподходящая длина");
    public ConfigLines badCommon = ConfigLines.of("слишком простой");
    public ConfigLines badLeaked = ConfigLines.of("он есть в базах утечек");
    public ConfigLines badContent = ConfigLines.of("не по правилам сервера (ник, цифры или буквы)");
    public ConfigLines confirmKick = ConfigLines.of("🚪 Отключить <b>{player}</b> от сервера?");
    public ConfigLines confirmReset = ConfigLines.of("🎲 Заменить пароль <b>{player}</b> на случайный? Старый перестанет работать.");
    public ConfigLines unlinkInGame = ConfigLines.of("Отвязать можно только в игре: <code>{command}</code>.");
    public ConfigLines unlinkByAdmin = ConfigLines.of("Отвязать может только администрация сервера.");
    public ConfigLines myId = ConfigLines.of("Ваш ID: <code>{id}</code>");
    public ConfigLines tooOften = ConfigLines.of("❄ <b>Слишком часто</b>\n<blockquote>Подождите несколько секунд.</blockquote>");
    public ConfigLines adminMenu = ConfigLines.of("🛠 <b>Админ-панель</b>\n<blockquote>Ваша роль: <b>{role}</b></blockquote>");
    public ConfigLines adminAskPlayer = ConfigLines.of("🔎 Напишите ник игрока.");
    public ConfigLines adminNoPlayer = ConfigLines.of("Игрока <b>{player}</b> нет.");
    public ConfigLines adminPlayer = ConfigLines.of("👤 <b>{player}</b>\n<blockquote>{online}\n🕒 Был: <b>{last_login}</b>\n🌐 IP: <code>{ip}</code></blockquote>");
    public ConfigLines adminList = ConfigLines.of("👥 <b>Администраторы</b>\n<blockquote>{list}</blockquote>");
    public ConfigLines adminAskId = ConfigLines.of("➕ Напишите ID нового администратора. Он узнаёт его командой /id.");
    public ConfigLines adminAskRole = ConfigLines.of("Какую роль дать <code>{id}</code>?");
    public ConfigLines adminDone = ConfigLines.of("✅ Готово.");
    public ConfigLines adminDenied = ConfigLines.of("⛔ На это не хватает прав.");
    public ConfigLines adminNothingLinked = ConfigLines.of("У <b>{player}</b> здесь ничего не привязано.");
    public ConfigLines roleAdmin = ConfigLines.of("админ");
    public ConfigLines roleSuper = ConfigLines.of("супер-админ");
    public ConfigLines roleOwner = ConfigLines.of("владелец");
    public ConfigLines frozen = ConfigLines.of("🧊 <b>Аккаунт {player} заморожен</b>\n<blockquote>В него не войти даже с паролем. Смените пароль, потом разморозьте.</blockquote>");
    public ConfigLines freezeAsk = ConfigLines.of("🧊 Заморозить <b>{player}</b>? Игрока выкинет с сервера, зайти будет нельзя, пока не разморозите.");
    public ConfigLines frozenMark = ConfigLines.of("🧊 <b>Заморожен: вход закрыт</b>");
    public ConfigLines newPlace = ConfigLines.of("📍 <b>Вход с нового места</b>\n<blockquote>👤 {player}\n🌐 IP: <code>{ip}</code>\n📍 {place}</blockquote>\nЕсли это не вы, нажмите «Это не я».");
    public ConfigLines placeAcknowledged = ConfigLines.of("✔ <b>Хорошо</b>\n<blockquote>👤 {player}</blockquote>");
    public ConfigLines placeRemembered = ConfigLines.of("📍 <b>Место запомнено на {days} дн.</b>\n<blockquote>👤 {player}\n🌐 IP: <code>{ip}</code>\nОтсюда вход не нужно подтверждать.</blockquote>");
    /** Карточки с таблицей (Rich Messages Telegram): разметка из заголовков, таблиц и подписи. */
    public ConfigLines menuCard = ConfigLines.of("<h3>👤 {player}</h3><table bordered striped><tr><td>📶 Статус</td><td>{online}</td></tr><tr><td>🕒 Был</td><td><b>{last_login}</b></td></tr><tr><td>🌐 IP</td><td><code>{ip}</code></td></tr><tr><td>🛡 Подтверждение</td><td><b>{confirm}</b></td></tr></table><footer>pnAuth · ваш аккаунт</footer>");
    public ConfigLines adminPlayerCard = ConfigLines.of("<h3>👤 {player}</h3><table bordered striped><tr><td>📶 Статус</td><td>{online}</td></tr><tr><td>🕒 Был</td><td><b>{last_login}</b></td></tr><tr><td>🌐 IP</td><td><code>{ip}</code></td></tr></table><footer>pnAuth · админ-панель</footer>");
    /** Подсказка на кнопке «Открыть» в игровой карточке с кодом. */
    public ConfigLines openHint = ConfigLines.of("Откроется чат с ботом, отправьте ему код");

    /** Встроенные тексты на языке сервера, переведённые в разметку мессенджера. */
    /** Название способа входа ({@code PASSWORD}, {@code TOTP}, {@code PREMIUM}, {@code SESSION}). */
    public String method(String cause) {
        return switch (cause) {
            case "TOTP" -> methodTotp;
            case "PREMIUM" -> methodPremium;
            case "SESSION" -> methodSession;
            default -> methodPassword;
        };
    }

    public static BotTexts forLocale(String locale, Markup markup) {
        String normalized = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        BotTexts t = new BotTexts();
        if ("en".equals(normalized)) {
            english(t);
        }
        t.help = t.help.map(markup::convert);
        t.linkAccepted = t.linkAccepted.map(markup::convert);
        t.linkRejected = t.linkRejected.map(markup::convert);
        t.linkCancelled = t.linkCancelled.map(markup::convert);
        t.nothingToConfirm = t.nothingToConfirm.map(markup::convert);
        t.securityAlert = t.securityAlert.map(markup::convert);
        t.adminIncident = t.adminIncident.map(markup::convert);
        t.securityAcknowledged = t.securityAcknowledged.map(markup::convert);
        t.notLinked = t.notLinked.map(markup::convert);
        t.failed = t.failed.map(markup::convert);
        t.askPassword = t.askPassword.map(markup::convert);
        t.passwordChanged = t.passwordChanged.map(markup::convert);
        t.passwordRejected = t.passwordRejected.map(markup::convert);
        t.badLength = t.badLength.map(markup::convert);
        t.badCommon = t.badCommon.map(markup::convert);
        t.badLeaked = t.badLeaked.map(markup::convert);
        t.badContent = t.badContent.map(markup::convert);
        t.confirmKick = t.confirmKick.map(markup::convert);
        t.confirmReset = t.confirmReset.map(markup::convert);
        t.unlinkInGame = t.unlinkInGame.map(markup::convert);
        t.unlinkByAdmin = t.unlinkByAdmin.map(markup::convert);
        t.myId = t.myId.map(markup::convert);
        t.tooOften = t.tooOften.map(markup::convert);
        t.adminMenu = t.adminMenu.map(markup::convert);
        t.adminAskPlayer = t.adminAskPlayer.map(markup::convert);
        t.adminNoPlayer = t.adminNoPlayer.map(markup::convert);
        t.adminPlayer = t.adminPlayer.map(markup::convert);
        t.adminList = t.adminList.map(markup::convert);
        t.adminAskId = t.adminAskId.map(markup::convert);
        t.adminAskRole = t.adminAskRole.map(markup::convert);
        t.adminDone = t.adminDone.map(markup::convert);
        t.adminDenied = t.adminDenied.map(markup::convert);
        t.adminNothingLinked = t.adminNothingLinked.map(markup::convert);
        t.roleAdmin = t.roleAdmin.map(markup::convert);
        t.roleSuper = t.roleSuper.map(markup::convert);
        t.roleOwner = t.roleOwner.map(markup::convert);
        t.welcome = t.welcome.map(markup::convert);
        t.codeUnknown = t.codeUnknown.map(markup::convert);
        t.confirmInGame = t.confirmInGame.map(markup::convert);
        t.playerOffline = t.playerOffline.map(markup::convert);
        t.linked = t.linked.map(markup::convert);
        t.tooMany = t.tooMany.map(markup::convert);
        t.loginRequest = t.loginRequest.map(markup::convert);
        t.loginDone = t.loginDone.map(markup::convert);
        t.subscribeRequired = t.subscribeRequired.map(markup::convert);
        t.linksClosed = t.linksClosed.map(markup::convert);
        t.linkNoRole = t.linkNoRole.map(markup::convert);
        t.loginApproved = t.loginApproved.map(markup::convert);
        t.loginDenied = t.loginDenied.map(markup::convert);
        t.loginExpired = t.loginExpired.map(markup::convert);
        t.menu = t.menu.map(markup::convert);
        t.kicked = t.kicked.map(markup::convert);
        t.notOnline = t.notOnline.map(markup::convert);
        t.passwordReset = t.passwordReset.map(markup::convert);
        t.unlinkAsk = t.unlinkAsk.map(markup::convert);
        t.unlinked = t.unlinked.map(markup::convert);
        t.frozen = t.frozen.map(markup::convert);
        t.freezeAsk = t.freezeAsk.map(markup::convert);
        t.frozenMark = t.frozenMark.map(markup::convert);
        t.newPlace = t.newPlace.map(markup::convert);
        t.placeAcknowledged = t.placeAcknowledged.map(markup::convert);
        t.placeRemembered = t.placeRemembered.map(markup::convert);
        return t;
    }

    private static void english(BotTexts t) {
        t.welcome = ConfigLines.of("👋 <b>Hi!</b> I am the server bot.\n\n<blockquote>1. Join the server\n2. Type <code>{command}</code>\n3. Send me the code</blockquote>");
        t.codeUnknown = ConfigLines.of("❌ <b>The code did not work</b>\n<blockquote>It expired or has a typo.\nA new one: <code>{command}</code></blockquote>");
        t.confirmInGame = ConfigLines.of("🔗 <b>Almost done</b>\n<blockquote>Join as <b>{player}</b> and press “Link” in chat.</blockquote>");
        t.playerOffline = ConfigLines.of("💤 <b>{player} is not in game</b>\n<blockquote>Join the server and type <code>{command}</code> again.</blockquote>");
        t.linked = ConfigLines.of("✅ <b>{player}</b> is linked\n\n<blockquote>Logins to it are now confirmed here.</blockquote>");
        t.tooMany = ConfigLines.of("📦 <b>No room left</b>\n<blockquote>This {service} already has {max} accounts.\nUnlink one in the menu.</blockquote>");
        t.loginRequest = ConfigLines.of("🔐 <b>Login to {player}</b>\n\n<blockquote>🌐 IP: <code>{ip}</code>\n📍 {place}</blockquote>\nIf it is not you, press “Not me” and change the password.");
        t.loginDone = ConfigLines.of("🔓 <b>Logged in</b>\n<blockquote>👤 {player}\n🔑 Method: {methods}\n🌐 IP: <code>{ip}</code>\n📍 {place}</blockquote>\nIf it is not you, change the password.");
        t.linksClosed = ConfigLines.of("🔒 <b>New links are closed</b>\n<blockquote>Linking an account is not possible right now. Try later or ask an administrator.</blockquote>");
        t.linkNoRole = ConfigLines.of("⛔ Only players with the required role can link an account through this channel.");
        t.subscribeRequired = ConfigLines.of("📣 <b>Subscribe first</b>\n<blockquote>Channel: {channel}\nThen send the code again.</blockquote>");
        t.methodPassword = "password";
        t.methodTotp = "password and 2FA code";
        t.methodPremium = "Mojang license";
        t.methodSession = "previous session";
        t.loginApproved = ConfigLines.of("✅ <b>Login confirmed</b>\n<blockquote>👤 {player}</blockquote>");
        t.loginDenied = ConfigLines.of("⛔ <b>Login denied</b>\n<blockquote>👤 {player}\nIf it was not you, change the password.</blockquote>");
        t.loginExpired = ConfigLines.of("⌛ <b>Request expired</b>\n<blockquote>👤 {player}</blockquote>");
        t.menu = ConfigLines.of("👤 <b>{player}</b>\n\n<blockquote>{online}\n🕒 Last seen: <b>{last_login}</b>\n🌐 IP: <code>{ip}</code>\n🛡 Confirmation: <b>{confirm}</b></blockquote>");
        t.online = ConfigLines.of("🟢 in game");
        t.offline = ConfigLines.of("⚪ offline");
        t.enabled = ConfigLines.of("on");
        t.disabled = ConfigLines.of("off");
        t.never = ConfigLines.of("never");
        t.select = ConfigLines.of("Choose an account:");
        t.kicked = ConfigLines.of("🚪 <b>Disconnected</b>\n<blockquote>👤 {player}</blockquote>");
        t.notOnline = ConfigLines.of("💤 <b>{player} is not in game</b>");
        t.passwordReset = ConfigLines.of("🔑 New password for <b>{player}</b>:\n<tg-spoiler>{password}</tg-spoiler>\n\nChange it in game: <code>/changepassword</code>");
        t.unlinkAsk = ConfigLines.of("Unlink <b>{player}</b> from this {service}?");
        t.unlinked = ConfigLines.of("🔓 <b>Account unlinked</b>\n<blockquote>👤 {player}\nLogins are no longer confirmed here.</blockquote>");
        t.notLinked = ConfigLines.of("🔗 <b>Not linked</b>\n<blockquote>This account is not linked to your {service}.</blockquote>");
        t.failed = ConfigLines.of("⚠️ <b>That did not work</b>\n<blockquote>Try again.</blockquote>");
        t.menuCard = ConfigLines.of("<h3>👤 {player}</h3><table bordered striped><tr><td>📶 Status</td><td>{online}</td></tr><tr><td>🕒 Last seen</td><td><b>{last_login}</b></td></tr><tr><td>🌐 IP</td><td><code>{ip}</code></td></tr><tr><td>🛡 Confirmation</td><td><b>{confirm}</b></td></tr></table><footer>pnAuth · your account</footer>");
        t.adminPlayerCard = ConfigLines.of("<h3>👤 {player}</h3><table bordered striped><tr><td>📶 Status</td><td>{online}</td></tr><tr><td>🕒 Last seen</td><td><b>{last_login}</b></td></tr><tr><td>🌐 IP</td><td><code>{ip}</code></td></tr></table><footer>pnAuth · admin panel</footer>");
        t.myId = ConfigLines.of("Your ID: <code>{id}</code>");
        t.tooOften = ConfigLines.of("❄ <b>Too often</b>\n<blockquote>Wait a few seconds.</blockquote>");
        t.adminMenu = ConfigLines.of("🛠 <b>Admin panel</b>\n<blockquote>Your role: <b>{role}</b></blockquote>");
        t.adminAskPlayer = ConfigLines.of("🔎 Send the player nickname.");
        t.adminNoPlayer = ConfigLines.of("There is no player <b>{player}</b>.");
        t.adminPlayer = ConfigLines.of("👤 <b>{player}</b>\n<blockquote>{online}\n🕒 Last seen: <b>{last_login}</b>\n🌐 IP: <code>{ip}</code></blockquote>");
        t.adminList = ConfigLines.of("👥 <b>Administrators</b>\n<blockquote>{list}</blockquote>");
        t.adminAskId = ConfigLines.of("➕ Send the ID of the new administrator. They get it with /id.");
        t.adminAskRole = ConfigLines.of("Which role for <code>{id}</code>?");
        t.adminDone = ConfigLines.of("✅ Done.");
        t.adminDenied = ConfigLines.of("⛔ You are not allowed to do that.");
        t.adminNothingLinked = ConfigLines.of("<b>{player}</b> has nothing linked here.");
        t.roleAdmin = ConfigLines.of("admin");
        t.roleSuper = ConfigLines.of("super admin");
        t.roleOwner = ConfigLines.of("owner");
        t.unlinkInGame = ConfigLines.of("Unlinking is only possible in game: <code>{command}</code>.");
        t.unlinkByAdmin = ConfigLines.of("Only the server staff can unlink.");
        t.help = ConfigLines.of("❓ <b>What the bot can do</b>\n\n✏️ change the password\n🎲 give a random password\n🚪 disconnect the account from the server\n🛡 turn login confirmation on or off\n❌ unlink the account\n\nAnother account: join the game and type <code>{command}</code>.");
        t.askPassword = ConfigLines.of("✏️ <b>New password for {player}</b>\n\nSend it as your next message. I will delete that message right away.");
        t.passwordChanged = ConfigLines.of("✅ <b>Password changed</b>\n<blockquote>👤 {player}</blockquote>");
        t.passwordRejected = ConfigLines.of("⛔ This password will not do: {reason}.\nSend another one.");
        t.badLength = ConfigLines.of("wrong length");
        t.badCommon = ConfigLines.of("too simple");
        t.badLeaked = ConfigLines.of("it is in leak databases");
        t.badContent = ConfigLines.of("against the server rules (nickname, digits or letters)");
        t.confirmKick = ConfigLines.of("🚪 Disconnect <b>{player}</b> from the server?");
        t.confirmReset = ConfigLines.of("🎲 Replace the password of <b>{player}</b> with a random one? The old one stops working.");
        t.linkAccepted = ConfigLines.of("✅ <b>Confirmed in game</b>\n<blockquote>👤 {player}</blockquote>");
        t.linkRejected = ConfigLines.of("⛔ <b>Linking rejected</b>\n<blockquote>The owner of <b>{player}</b> pressed “Reject” in game.</blockquote>");
        t.linkCancelled = ConfigLines.of("✖ <b>Linking cancelled</b>\n<blockquote>👤 {player}</blockquote>");
        t.adminIncident = ConfigLines.of("🚨 <b>Account protection incident</b>\n<blockquote>{kind}\n{detail}</blockquote>");
        t.securityAlert = ConfigLines.of("🛡 <b>Someone is guessing your password</b>\n<blockquote>👤 {player}\n🔁 Wrong attempts: {count}\n🌐 IP: <code>{ip}</code>\n📍 {place}\nIf it is not you, change the password.</blockquote>");
            t.securityAcknowledged = ConfigLines.of("✔ <b>Noted</b>\n<blockquote>👤 {player}\nNo more reminders about these attempts.</blockquote>");
            t.nothingToConfirm = ConfigLines.of("🌙 <b>Nothing to confirm</b>\n<blockquote>The request is already closed or expired.</blockquote>");
        t.frozen = ConfigLines.of("🧊 <b>{player} is frozen</b>\n<blockquote>Nobody can log in, even with the password. Change it, then unfreeze.</blockquote>");
        t.freezeAsk = ConfigLines.of("🧊 Freeze <b>{player}</b>? The player is kicked and cannot join until you unfreeze.");
        t.frozenMark = ConfigLines.of("🧊 <b>Frozen: login is closed</b>");
        t.newPlace = ConfigLines.of("📍 <b>Login from a new place</b>\n<blockquote>👤 {player}\n🌐 IP: <code>{ip}</code>\n📍 {place}</blockquote>\nIf it is not you, press “Not me”.");
        t.placeAcknowledged = ConfigLines.of("✔ <b>All right</b>\n<blockquote>👤 {player}</blockquote>");
        t.placeRemembered = ConfigLines.of("📍 <b>Place remembered for {days} days</b>\n<blockquote>👤 {player}\n🌐 IP: <code>{ip}</code>\nLogins from here need no confirmation.</blockquote>");
        t.openHint = ConfigLines.of("A chat with the bot opens, send it the code");
    }
}
