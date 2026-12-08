package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

/** Тексты /auth session и /auth notices: личные переключатели игрока. */
public final class PrefsTexts {
    /** Английский вместо русского, объявленного в полях. */
    void english() {
        USAGE_SESSION = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/auth session [player] [on|off]</color>");
        USAGE_NOTICES = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/auth notices [player] [on|off]</color>");
        SESSION_STATE = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF>: join without a "
            + "password from the same IP is <color:#A7F3D0>{state}</color>.</color>");
        NOTICES_STATE = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF>: bot notices about new "
            + "places and logins are <color:#A7F3D0>{state}</color>.</color>");
        ON = Message.of("on");
        OFF = Message.of("off");
        SESSION_DISABLED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Sessions are turned off on this server: "
            + "a password is always required.</color>");
        NOT_ALLOWED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>The server does not let players change this.</color>");
        UNKNOWN_PLAYER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>No such player. Name a player or run it in game.</color>");
    }

    public Message USAGE_SESSION = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/auth session [игрок] [on|off]</color>");
    public Message USAGE_NOTICES = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>/auth notices [игрок] [on|off]</color>");
    public Message SESSION_STATE = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF>: вход без "
        + "пароля с прежнего IP — <color:#A7F3D0>{state}</color>.</color>");
    public Message NOTICES_STATE = Message.of("  <color:#FFB347>✦</color>  <color:#A7F3D0>{player}</color><color:#FFFFFF>: сообщения "
        + "бота о новом месте и о входе — <color:#A7F3D0>{state}</color>.</color>");
    public Message ON = Message.of("включён");
    public Message OFF = Message.of("выключен");
    public Message SESSION_DISABLED = Message.of("  <color:#FFB347>✦</color>  <color:#FFFFFF>Сессии на этом сервере выключены: "
        + "пароль нужен всегда.</color>");
    public Message NOT_ALLOWED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>Сервер не даёт игрокам менять это.</color>");
    public Message UNKNOWN_PLAYER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFFFFF>Такого игрока нет. Назовите игрока или "
        + "выполните в игре.</color>");
}
