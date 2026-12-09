package ru.privatenull.pnauth.config.texts;

import java.util.List;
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
            WARNING = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Only a bought Minecraft account will be able to join under your name</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Join with your licence within {minutes} min, otherwise this turns itself off. Type <click:suggest_command:'/premium confirm'><color:#FFC27A><underlined>/premium confirm</underlined></color></click></color>"));
            ENABLED = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Licence sign-in is on</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Rejoin with your licensed client.</color>"));
            DISABLED = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Licence sign-in is off</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Use your password again.</color>"));
            ALREADY = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Licence sign-in is already on</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Turn off: <click:suggest_command:'/premium off '><color:#FFC27A><underlined>/premium off</underlined></color></click></color>"));
            NOT_ENABLED = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Licence sign-in is not on</color>");
            NOTHING_TO_CONFIRM = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Type <click:suggest_command:'/premium '><color:#FFC27A><underlined>/premium</underlined></color></click> first</color>");
            NO_LICENSE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>There is no Minecraft licence for your name</color>");
            CHECK_FAILED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Could not check the licence. Try again later</color>");
            NEED_LINK = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Link a messenger first: <click:suggest_command:'/link '><color:#FFC27A><underlined>/link</underlined></color></click></color>");
            UNAVAILABLE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3><click:suggest_command:'/premium '><color:#FFC27A><underlined>/premium</underlined></color></click> is not available on this server</color>");
            USAGE = Message.of("<yellow>/premium, /premium confirm, /premium off</yellow>");
        }

        public Message WARNING = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Под вашим ником сможет зайти только купленный аккаунт Minecraft</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Зайдите с лицензией в течение {minutes} мин, иначе режим выключится. Введите <click:suggest_command:'/premium confirm'><color:#FFC27A><underlined>/premium confirm</underlined></color></click></color>"));
        public Message ENABLED = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Вход по лицензии включён</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Перезайдите с лицензионного клиента.</color>"));
        public Message DISABLED = Message.of(List.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Вход по лицензии выключен</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Снова входите по паролю.</color>"));
        public Message ALREADY = Message.of(List.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Вход по лицензии уже включён</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Выключить: <click:suggest_command:'/premium off '><color:#FFC27A><underlined>/premium off</underlined></color></click></color>"));
        public Message NOT_ENABLED = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Вход по лицензии не включён</color>");
        public Message NOTHING_TO_CONFIRM = Message.of("  <color:#FFB347>⚠</color>  <color:#FFF4E3>Сначала введите <click:suggest_command:'/premium '><color:#FFC27A><underlined>/premium</underlined></color></click></color>");
        public Message NO_LICENSE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>На ваш ник нет лицензии Minecraft</color>");
        public Message CHECK_FAILED = Message.of(List.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Не удалось проверить лицензию</color>",
            "     <color:#69747E>↳</color> <color:#C2CBD3>Попробуйте позже.</color>"));
        public Message NEED_LINK = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3>Сначала привяжите мессенджер: <click:suggest_command:'/link '><color:#FFC27A><underlined>/link</underlined></color></click></color>");
        public Message UNAVAILABLE = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFE3E3><click:suggest_command:'/premium '><color:#FFC27A><underlined>/premium</underlined></color></click> на этом сервере недоступна</color>");
        public Message USAGE = Message.of("<yellow>/premium, /premium confirm, /premium off</yellow>");
    }
}
