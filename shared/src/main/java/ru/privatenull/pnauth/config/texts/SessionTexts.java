package ru.privatenull.pnauth.config.texts;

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
            RESTORED = Message.of("<green>Signed in without a password: same address and client.</green>");
            CLIENT_CHANGED = Message.of("<yellow>Your client settings changed. Enter your password.</yellow>");
            CLIENT_TOTP = Message.of("<yellow>Client recognised. Enter your 2FA code: /totp [code]</yellow>");
        }

        public Message RESTORED = Message.of("<green>Вход без пароля: тот же адрес и клиент.</green>");
        public Message CLIENT_CHANGED = Message.of("<yellow>Настройки клиента изменились. Введите пароль.</yellow>");
        public Message CLIENT_TOTP = Message.of("<yellow>Клиент узнан. Введите код 2FA: /totp [код]</yellow>");
    }
}
