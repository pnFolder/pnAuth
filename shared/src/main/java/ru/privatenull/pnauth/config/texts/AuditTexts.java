package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

/** Тексты /auth history, /auth sessionreset и /auth forcelink, подпись страниц у /auth ip. */
public final class AuditTexts {
    /** Английский вместо русского, объявленного в полях. */
    void english() {
        HISTORY_USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth history <player> [page]</color>");
        HISTORY_HEADER = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Logins of <color:#A7F3D0>{player}</color> "
            + "<color:#69747E>page {page}/{pages}, total {count}</color></color>");
        HISTORY_ROW = Message.of("    <color:#C2CBD3>{time}</color> <color:#69747E>↳</color> <color:#A7F3D0>{method}</color> "
            + "<color:#69747E>{ip}</color>");
        HISTORY_EMPTY = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>No logins recorded for "
            + "<color:#A7F3D0>{player}</color> yet.</color>");
        PAGE_FOOTER = Message.of("    <color:#69747E>page {page}/{pages}, next: {command} {next}</color>");
        METHOD_PASSWORD = Message.of("password");
        METHOD_TOTP = Message.of("password and 2FA");
        METHOD_PREMIUM = Message.of("Mojang licence");
        METHOD_SESSION = Message.of("previous session");
        METHOD_REGISTER = Message.of("registration");
        METHOD_ADMIN = Message.of("by an admin");
        METHOD_BYPASS = Message.of("trusted addon");
        SESSION_USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth sessionreset <player></color>");
        SESSION_DONE = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF> must enter the "
            + "password on the next join; if online, they are logged out now.</color>");
        FORCELINK_USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth forcelink <player> <telegram|vk|discord> "
            + "<chat id> [account name]</color>");
        FORCELINK_DONE = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF> is linked to "
            + "{service} ({chat}).</color>");
        FORCELINK_BAD_SERVICE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>No such messenger. Enabled: {list}.</color>");
        FORCELINK_REMOTE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>This bot runs in the Hub: link from the Hub "
            + "or let the player use /link.</color>");
        FORCELINK_BAD_CHAT = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>The chat id must be one word without spaces.</color>");
        DISABLED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Accounts are not available on this server.</color>");
    }

    public Message HISTORY_USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth history <игрок> [страница]</color>");
    public Message HISTORY_HEADER = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Входы <color:#A7F3D0>{player}</color> "
        + "<color:#69747E>страница {page}/{pages}, всего {count}</color></color>");
    public Message HISTORY_ROW = Message.of("    <color:#C2CBD3>{time}</color> <color:#69747E>↳</color> <color:#A7F3D0>{method}</color> "
        + "<color:#69747E>{ip}</color>");
    public Message HISTORY_EMPTY = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Входов <color:#A7F3D0>{player}</color> "
        + "ещё не записано.</color>");
    public Message PAGE_FOOTER = Message.of("    <color:#69747E>страница {page}/{pages}, дальше: {command} {next}</color>");
    public Message METHOD_PASSWORD = Message.of("пароль");
    public Message METHOD_TOTP = Message.of("пароль и 2FA");
    public Message METHOD_PREMIUM = Message.of("лицензия Mojang");
    public Message METHOD_SESSION = Message.of("прошлая сессия");
    public Message METHOD_REGISTER = Message.of("регистрация");
    public Message METHOD_ADMIN = Message.of("админом");
    public Message METHOD_BYPASS = Message.of("доверенный аддон");
    public Message SESSION_USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth sessionreset <игрок></color>");
    public Message SESSION_DONE = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF> при следующем "
        + "входе введёт пароль; если игрок в сети, его выводит из аккаунта сейчас.</color>");
    public Message FORCELINK_USAGE = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/pnauth forcelink <игрок> "
        + "<telegram|vk|discord> <id чата> [имя аккаунта]</color>");
    public Message FORCELINK_DONE = Message.of("  <color:#9EFC65>✔</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF> привязан к "
        + "{service} ({chat}).</color>");
    public Message FORCELINK_BAD_SERVICE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>Такого мессенджера нет. Включены: {list}.</color>");
    public Message FORCELINK_REMOTE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>Этот бот работает в Hub: привяжите оттуда "
        + "или пусть игрок введёт /link.</color>");
    public Message FORCELINK_BAD_CHAT = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>Id чата — одно слово без пробелов.</color>");
    public Message DISABLED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Аккаунты на этом сервере недоступны.</color>");

    /** Название способа входа ({@code PASSWORD}, {@code TOTP}, {@code PREMIUM}, {@code SESSION}, {@code REGISTER}, {@code ADMIN}). */
    public String method(String cause) {
        return switch (cause) {
            case "TOTP" -> METHOD_TOTP.text();
            case "PREMIUM" -> METHOD_PREMIUM.text();
            case "SESSION" -> METHOD_SESSION.text();
            case "REGISTER" -> METHOD_REGISTER.text();
            case "ADMIN" -> METHOD_ADMIN.text();
            case "BYPASS" -> METHOD_BYPASS.text();
            default -> METHOD_PASSWORD.text();
        };
    }
}
