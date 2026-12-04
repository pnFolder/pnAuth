package ru.privatenull.pnauth.verification.bot;

import java.util.Locale;

/** Подписи кнопок бота. В VK подпись не длиннее 40 символов, в Discord — 80. */
public class BotButtons {
    public String approve = "✅ Это я";
    public String wasMe = "✔ Это был я";
    public String cancelLink = "✖ Отменить привязку";
    public String deny = "⛔ Не я";
    public String refresh = "🔄 Обновить";
    public String confirmOn = "🔐 Подтверждение: вкл";
    public String confirmOff = "🔓 Подтверждение: выкл";
    public String kick = "🚪 Кикнуть";
    public String reset = "🔑 Новый пароль";
    public String unlink = "❌ Отвязать";
    public String unlinkYes = "Да, отвязать";
    public String back = "← Назад";
    public String accounts = "👥 Все аккаунты";

    public String change = "✏️ Сменить пароль";
    public String help = "❓ Помощь";
    public String home = "👤 Мой аккаунт";
    public String yes = "✅ Да";
    public String cancel = "✖ Отмена";

    public String admin = "🛠 Админ-панель";
    public String find = "🔎 Найти игрока";
    public String admins = "👥 Администраторы";
    public String addAdmin = "➕ Добавить";
    public String app = "📱 Открыть приложение";
    public String freeze = "🧊 Заморозить";
    public String freezeYes = "🧊 Да, заморозить";
    public String unfreeze = "🔥 Разморозить";
    public String notMe = "⛔ Это не я";
    public String remember = "📍 Запомнить место на {days} дн.";
    public String forgetPlaces = "🗑 Забыть места";

    public static BotButtons forLocale(String locale) {
        BotButtons b = new BotButtons();
        String normalized = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        if ("en".equals(normalized)) {
            b.approve = "✅ It is me";
            b.wasMe = "✔ That was me";
            b.cancelLink = "✖ Cancel linking";
            b.deny = "⛔ Not me";
            b.refresh = "🔄 Refresh";
            b.confirmOn = "🔐 Confirmation: on";
            b.confirmOff = "🔓 Confirmation: off";
            b.kick = "🚪 Kick";
            b.reset = "🔑 New password";
            b.unlink = "❌ Unlink";
            b.unlinkYes = "Yes, unlink";
            b.back = "← Back";
            b.accounts = "👥 All accounts";
            b.admin = "🛠 Admin panel";
            b.find = "🔎 Find a player";
            b.admins = "👥 Administrators";
            b.addAdmin = "➕ Add";
            b.app = "📱 Open the app";
            b.change = "✏️ Change password";
            b.help = "❓ Help";
            b.home = "👤 My account";
            b.yes = "✅ Yes";
            b.cancel = "✖ Cancel";
            b.freeze = "🧊 Freeze";
            b.freezeYes = "🧊 Yes, freeze";
            b.unfreeze = "🔥 Unfreeze";
            b.notMe = "⛔ Not me";
            b.remember = "📍 Remember this place for {days} days";
            b.forgetPlaces = "🗑 Forget places";
        }
        return b;
    }
}
