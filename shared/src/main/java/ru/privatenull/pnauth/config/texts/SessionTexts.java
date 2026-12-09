package ru.privatenull.pnauth.config.texts;

import java.util.List;
import ru.privatenull.pnauth.message.Message;

/** Файл {@code texts/session.yml}: вход без пароля. В поле — встроенный русский текст, английский ставит english(). */
public final class SessionTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        SESSION.english();
    }

    public Session SESSION = new Session();

    public static final class Session {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            RESTORED = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Signed in without a password</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>same address and client.</color>"));
            CLIENT_CHANGED = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Your client settings changed</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Enter your password.</color>"));
            CLIENT_TOTP = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Client recognised</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Enter your 2FA code: <click:suggest_command:'/totp '><color:#FFC27A><underlined>/totp</underlined></color></click> [code]</color>"));
        }

        public Message RESTORED = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Вход без пароля: тот же адрес и клиент</color>");
        public Message CLIENT_CHANGED = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Настройки клиента изменились. Введите пароль</color>");
        public Message CLIENT_TOTP = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Клиент узнан. Введите код 2FA: <click:suggest_command:'/totp '><color:#FFC27A><underlined>/totp</underlined></color></click> [код]</color>");
    }
}
