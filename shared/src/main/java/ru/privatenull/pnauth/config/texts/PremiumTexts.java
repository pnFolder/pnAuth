package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

/** Тексты {@code login/premium.yml}. В поле — встроенный русский текст, английский ставит english(). */
public final class PremiumTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        PREMIUM.english();
    }

    public Premium PREMIUM = new Premium();

    public static final class Premium {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            WARNING = Message.of("<yellow>Only a bought Minecraft account will be able to join under your name. "
                + "Join with your licence within {minutes} min, otherwise this turns itself off. Type /premium confirm</yellow>");
            ENABLED = Message.of("<green>Licence sign-in is on. Rejoin with your licensed client.</green>");
            DISABLED = Message.of("<green>Licence sign-in is off. Use your password again.</green>");
            ALREADY = Message.of("<yellow>Licence sign-in is already on. Turn off: /premium off</yellow>");
            NOT_ENABLED = Message.of("<yellow>Licence sign-in is not on.</yellow>");
            NOTHING_TO_CONFIRM = Message.of("<yellow>Type /premium first.</yellow>");
            NO_LICENSE = Message.of("<red>There is no Minecraft licence for your name.</red>");
            CHECK_FAILED = Message.of("<red>Could not check the licence. Try again later.</red>");
            NEED_LINK = Message.of("<red>Link a messenger first: /link</red>");
            UNAVAILABLE = Message.of("<red>/premium is not available on this server.</red>");
            USAGE = Message.of("<yellow>/premium, /premium confirm, /premium off</yellow>");
        }

        public Message WARNING = Message.of("<yellow>Под вашим ником сможет зайти только купленный аккаунт Minecraft. "
            + "Зайдите с лицензией в течение {minutes} мин, иначе режим выключится. Введите /premium confirm</yellow>");
        public Message ENABLED = Message.of("<green>Вход по лицензии включён. Перезайдите с лицензионного клиента.</green>");
        public Message DISABLED = Message.of("<green>Вход по лицензии выключен. Снова входите по паролю.</green>");
        public Message ALREADY = Message.of("<yellow>Вход по лицензии уже включён. Выключить: /premium off</yellow>");
        public Message NOT_ENABLED = Message.of("<yellow>Вход по лицензии не включён.</yellow>");
        public Message NOTHING_TO_CONFIRM = Message.of("<yellow>Сначала введите /premium.</yellow>");
        public Message NO_LICENSE = Message.of("<red>На ваш ник нет лицензии Minecraft.</red>");
        public Message CHECK_FAILED = Message.of("<red>Не удалось проверить лицензию. Попробуйте позже.</red>");
        public Message NEED_LINK = Message.of("<red>Сначала привяжите мессенджер: /link</red>");
        public Message UNAVAILABLE = Message.of("<red>/premium на этом сервере недоступна.</red>");
        public Message USAGE = Message.of("<yellow>/premium, /premium confirm, /premium off</yellow>");
    }
}
