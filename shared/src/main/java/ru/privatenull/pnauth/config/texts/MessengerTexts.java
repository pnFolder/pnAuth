package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Файл {@code texts/messengers.yml}: привязка к мессенджерам в игре. Русский — в полях, английский ставит english() в том же классе. */
public final class MessengerTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        RESULT.english();
        VERIFICATION.english();
        SCREEN.english();
        LINK.english();
    }

    public Result RESULT = new Result();
    public Verification VERIFICATION = new Verification();
    public Screen SCREEN = new Screen();
    public Link LINK = new Link();

    public static final class Result {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            ADDITIONAL_VERIFICATION_REQUIRED = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFC27A>Additional verification "
                    + "required</color> <color:#69747E>↳</color> <color:#C2CBD3>check the linked "
                    + "service</color></color>"));
        }

        public Message ADDITIONAL_VERIFICATION_REQUIRED = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFC27A>Нужно дополнительное "
                + "подтверждение</color> <color:#69747E>↳</color> <color:#C2CBD3>проверьте привязанный "
                + "сервис</color></color>"));
    }

    public static final class Verification {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            APPROVED = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Login confirmed. "
                    + "<color:#A7F3D0>Welcome!</color></color>");
            DENIED = Message.of(
                "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Confirmation denied <color:#69747E>↳</color> "
                    + "<color:#C2CBD3>{reason}</color></color>");
            BAR = Message.of(
                "<color:#C4B5FD>Confirm the login in <bold>{service}</bold></color><color:#69747E>  •  "
                    + "</color><color:#A7F3D0>{time}</color>");
            HEADING = Message.of("<gradient:#67E8F9:#A78BFA><bold>Almost there</bold></gradient>");
            PASSWORD = Message.of("Password");
            STEP = Message.of("Confirm in {service}");
            HINT = Message.of("the bot has sent you a button");
            TIME = Message.of("time to answer: {time}");
            STILL_WAITING = Message.of(List.of(
                "  <color:#67E8F9>●</color>  <gradient:#67E8F9:#A78BFA><bold>Already waiting for "
                    + "{service}</bold></gradient>",
                "     <color:#69747E>↳ </color><color:#C2CBD3>the request is in the bot, no need to repeat the "
                    + "password</color>"));
            REJECTED = Message.of(List.of(
                "  <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Login rejected in "
                    + "{service}</bold></gradient>",
                "     <color:#69747E>↳ </color><color:#C2CBD3>if that was not you, change your password</color>"));
            EXPIRED = Message.of(List.of(
                "  <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Time to confirm is "
                    + "over</bold></gradient>",
                "     <color:#69747E>↳ </color><color:#C2CBD3>enter the password again to get a new "
                    + "request</color>"));
        }

        public Message APPROVED = Message.of(
            "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Вход подтверждён. <color:#A7F3D0>Добро "
                + "пожаловать!</color></color>");
        public Message DENIED = Message.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Подтверждение отклонено <color:#69747E>↳</color> "
                + "<color:#C2CBD3>{reason}</color></color>");
        public Message BAR = Message.of(
            "<color:#C4B5FD>Подтвердите вход в <bold>{service}</bold></color><color:#69747E>  •  "
                + "</color><color:#A7F3D0>{time}</color>");
        public Message HEADING = Message.of("<gradient:#67E8F9:#A78BFA><bold>Остался один шаг</bold></gradient>");
        public Message PASSWORD = Message.of("Пароль");
        public Message STEP = Message.of("Подтверждение в {service}");
        public Message HINT = Message.of("бот прислал вам кнопку");
        public Message TIME = Message.of("на ответ: {time}");
        public Message STILL_WAITING = Message.of(List.of(
            "  <color:#67E8F9>●</color>  <gradient:#67E8F9:#A78BFA><bold>Уже ждём ответ в "
                + "{service}</bold></gradient>",
            "     <color:#69747E>↳ </color><color:#C2CBD3>запрос в боте, пароль повторять не нужно</color>"));
        public Message REJECTED = Message.of(List.of(
            "  <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Вход отклонён в "
                + "{service}</bold></gradient>",
            "     <color:#69747E>↳ </color><color:#C2CBD3>если это были не вы — смените пароль</color>"));
        public Message EXPIRED = Message.of(List.of(
            "  <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Время на подтверждение "
                + "вышло</bold></gradient>",
            "     <color:#69747E>↳ </color><color:#C2CBD3>введите пароль ещё раз — придёт новый "
                + "запрос</color>"));
    }

    public static final class Screen {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            VERIFICATION.english();
        }

        public ScreenVerification VERIFICATION = new ScreenVerification();

        public static final class ScreenVerification {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Confirm your login</bold></gradient>");
                SUBTITLE = Message.of(
                    "<color:#C2CBD3>Open</color> <color:#A7F3D0><bold>{provider}</bold></color> <color:#C2CBD3>and "
                        + "press confirm</color>");
            }

            public Message TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Подтвердите вход</bold></gradient>");
            public Message SUBTITLE = Message.of(
                "<color:#C2CBD3>Откройте</color> <color:#A7F3D0><bold>{provider}</bold></color> <color:#C2CBD3>и "
                    + "нажмите «Подтвердить»</color>");
        }
    }

    public static final class Link {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            CODE = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient><color:#69747E>  "
                    + "linking</color>",
                "[message] ",
                "[message]  <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>Open the "
                    + "bot</gradient></bold>",
                "[message]     <color:#69747E>↳ </color><click:open_url:'{url}'><hover:show_text:' "
                    + "<color:#67E8F9><bold>Open the bot</bold></color><newline><newline> "
                    + "<color:#C2CBD3>{hint}</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>open</color>'><color:#69747E>[ </color><color:#67E8F9>Open the "
                    + "bot</color><color:#69747E> ]</color></hover></click>",
                "[message]  <color:#69747E>●  Send it the code</color>",
                "[message]     <color:#69747E>↳ </color><click:copy_to_clipboard:'{code}'><hover:show_text:' "
                    + "<color:#A7F3D0><bold>{code}</bold></color><newline><newline> <color:#C2CBD3>Click to "
                    + "copy</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>copy</color>'><color:#69747E>[ "
                    + "</color><color:#A7F3D0>{code}</color><color:#69747E> ]</color></hover></click>",
                "[message]  <color:#69747E>●  Confirm here</color>",
                "[message]  <color:#69747E>The code is valid for {minutes} min</color>"));
            CONFIRM = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient><color:#69747E>  "
                    + "linking</color>",
                "[message] ",
                "[message]  <color:#86EFAC>●  Code sent</color>",
                "[message]  <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>Confirm the "
                    + "link</gradient></bold>",
                "[message]     <color:#69747E>↳ </color><color:#A7F3D0>{account}</color>",
                "[message]     <click:run_command:'/link accept'><hover:show_text:' <color:#86EFAC><bold>✔ "
                    + "Link</bold></color><newline><newline> <color:#C2CBD3>This is my messenger. Every login will ask "
                    + "me there</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#86EFAC>✔ "
                    + "Link</color><color:#69747E> ]</color></hover></click>   <click:run_command:'/link "
                    + "deny'><hover:show_text:' <color:#FF8A8A><bold>✖ Reject</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Not me or a mistake. Nothing gets linked, the sender is "
                    + "told</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#FF8A8A>✖ "
                    + "Reject</color><color:#69747E> ]</color></hover></click>",
                "[message] ",
                "[message]  <color:#69747E>Not your messenger? Press Reject</color>"));
            DONE = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient><color:#69747E>  "
                    + "linking</color>",
                "[message] ",
                "[message]  <color:#86EFAC>●  Code sent</color>",
                "[message]  <color:#86EFAC>●  Link confirmed</color>",
                "[message]  <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>Logins are confirmed in "
                    + "the bot</gradient>",
                "[message]     <color:#69747E>↳ </color><color:#A7F3D0>{account}</color>"));
            WAITING = Message.of(List.of(
                "[message]   <color:#67E8F9>●</color>  <gradient:#67E8F9:#A78BFA><bold>Confirm the "
                    + "login</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>the button is already in "
                    + "{service}</color>"));
            STATUS_LINKED = Message.of(List.of(
                "[message]   <color:#86EFAC>●</color>  <color:#FFFFFF>{service}</color>  "
                    + "<color:#A7F3D0>{account}</color>   <click:run_command:'/link remove {id}'><hover:show_text:' "
                    + "<color:#FF8A8A><bold>Unlink</bold></color><newline><newline> <color:#C2CBD3>Logins will no "
                    + "longer be confirmed in the bot</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#FF8A8A>Unlink</color><color:#69747E> ]</color></hover></click>"));
            STATUS_FREE = Message.of(List.of(
                "[message]   <color:#69747E>●</color>  <color:#FFFFFF>{service}</color>  <color:#69747E>not "
                    + "linked</color>   <click:run_command:'/link {id}'><hover:show_text:' "
                    + "<color:#67E8F9><bold>Link</bold></color><newline><newline> <color:#C2CBD3>Link {service} to the "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#67E8F9>Link</color><color:#69747E> ]</color></hover></click>"));
            STATUS_LOCKED = Message.of(List.of(
                "[message]   <color:#86EFAC>●</color>  <color:#FFFFFF>{service}</color>  "
                    + "<color:#A7F3D0>{account}</color><color:#69747E>   unlink in the bot</color>"));
            UNLINK_IN_BOT = Message.of(List.of(
                "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Not from "
                    + "here</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>{service} is unlinked only in the "
                    + "bot</color>"));
            UNLINK_BY_ADMIN = Message.of(List.of(
                "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Staff "
                    + "only</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>ask the administration to unlink "
                    + "{service}</color>"));
            DISABLED = Message.of(List.of(
                "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Linking is "
                    + "off</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>this server does not use "
                    + "messengers</color>"));
            CLOSED = Message.of(List.of(
                "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>New {service} links "
                    + "are closed</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>ask an administrator</color>"));
            STARTING = Message.of(List.of(
                "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>{service} is waking "
                    + "up</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>try again in a few seconds</color>"));
            NO_PENDING = Message.of(List.of(
                "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Nothing to "
                    + "confirm</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>the request is closed or expired</color> "
                    + "  <click:run_command:'/link'><hover:show_text:' <color:#67E8F9><bold>My "
                    + "links</bold></color><newline><newline> <color:#C2CBD3>Show linked "
                    + "messengers</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#67E8F9>My "
                    + "links</color><color:#69747E> ]</color></hover></click>"));
            DENIED = Message.of(List.of(
                "[message]   <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Linking "
                    + "rejected</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>nothing was linked, your account is "
                    + "safe</color>"));
            CANCELLED = Message.of(List.of(
                "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Linking "
                    + "cancelled</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>cancelled in {service}</color>"));
            REMOVED = Message.of(List.of(
                "[message]   <color:#86EFAC>●</color>  <gradient:#86EFAC:#67E8F9><bold>{service} "
                    + "unlinked</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>logins are no longer confirmed "
                    + "there</color>"));
            REMINDER = Message.of(List.of(
                "[message] ",
                "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Your account is "
                    + "open</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>confirm logins in your messenger</color>",
                "[message]        <click:run_command:'/link'><hover:show_text:' <color:#67E8F9><bold>✦ "
                    + "Protect</bold></color><newline><newline> <color:#C2CBD3>Only you will be let in: every login "
                    + "asks you in the bot</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#67E8F9>✦ "
                    + "Protect</color><color:#69747E> ]</color></hover></click><color:#69747E>  takes a minute</color>",
                "[message] "));
            REQUIRED_SERVER = Message.of(List.of(
                "[message]   <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>{server} is closed for "
                    + "you</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>it needs a linked messenger</color>   "
                    + "<click:run_command:'/link'><hover:show_text:' "
                    + "<color:#67E8F9><bold>Link</bold></color><newline><newline> <color:#C2CBD3>Show the available "
                    + "messengers</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#67E8F9>Link</color><color:#69747E> ]</color></hover></click>"));
            NOT_LINKED = Message.of(List.of(
                "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>{service} is not "
                    + "linked</bold></gradient>",
                "[message]      <color:#69747E>↳ </color><color:#C2CBD3>there is nothing to remove</color>"));
            USAGE = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/link '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/link</bold></color><newline><newline> <color:#C2CBD3>Link a messenger to "
                    + "the account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/link</underlined></color> "
                    + "<color:#69747E>[{services} | remove <messenger>]</color></hover></click></color>"));
            KICKED = Message.of(List.of(
                "[message] <gradient:#FFB347:#FF772A><bold>You were disconnected</bold></gradient>",
                "[message] ",
                "[message] <color:#FFFFFF>This was done through the {service} bot.</color>",
                "[message] ",
                "[message] ",
                "[message] <color:#69747E>If it was not you, change the password</color>"));
        }

        public Message CODE = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient><color:#69747E>  "
                + "привязка</color>",
            "[message] ",
            "[message]  <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>Откройте "
                + "бота</gradient></bold>",
            "[message]     <color:#69747E>↳ </color><click:open_url:'{url}'><hover:show_text:' "
                + "<color:#67E8F9><bold>Открыть бота</bold></color><newline><newline> "
                + "<color:#C2CBD3>{hint}</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>открыть</color>'><color:#69747E>[ </color><color:#67E8F9>Открыть "
                + "бота</color><color:#69747E> ]</color></hover></click>",
            "[message]  <color:#69747E>●  Отправьте ему код</color>",
            "[message]     <color:#69747E>↳ </color><click:copy_to_clipboard:'{code}'><hover:show_text:' "
                + "<color:#A7F3D0><bold>{code}</bold></color><newline><newline> <color:#C2CBD3>Нажмите, чтобы "
                + "скопировать</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>скопировать</color>'><color:#69747E>[ "
                + "</color><color:#A7F3D0>{code}</color><color:#69747E> ]</color></hover></click>",
            "[message]  <color:#69747E>●  Подтвердите здесь</color>",
            "[message]  <color:#69747E>Код действует {minutes} мин.</color>"));
        public Message CONFIRM = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient><color:#69747E>  "
                + "привязка</color>",
            "[message] ",
            "[message]  <color:#86EFAC>●  Код отправлен</color>",
            "[message]  <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>Подтвердите "
                + "привязку</gradient></bold>",
            "[message]     <color:#69747E>↳ </color><color:#A7F3D0>{account}</color>",
            "[message]     <click:run_command:'/link accept'><hover:show_text:' <color:#86EFAC><bold>✔ "
                + "Привязать</bold></color><newline><newline> <color:#C2CBD3>Это мой мессенджер. Каждый вход будет "
                + "спрашивать разрешения там</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#86EFAC>✔ "
                + "Привязать</color><color:#69747E> ]</color></hover></click>   <click:run_command:'/link "
                + "deny'><hover:show_text:' <color:#FF8A8A><bold>✖ Отклонить</bold></color><newline><newline> "
                + "<color:#C2CBD3>Это не я или ошибка. Ничего не привяжется, отправитель узнает об "
                + "отказе</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#FF8A8A>✖ "
                + "Отклонить</color><color:#69747E> ]</color></hover></click>",
            "[message] ",
            "[message]  <color:#69747E>Не ваш аккаунт? Жмите «Отклонить»</color>"));
        public Message DONE = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#67E8F9:#A78BFA><bold>{service}</bold></gradient><color:#69747E>  "
                + "привязка</color>",
            "[message] ",
            "[message]  <color:#86EFAC>●  Код отправлен</color>",
            "[message]  <color:#86EFAC>●  Привязка подтверждена</color>",
            "[message]  <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>Вход подтверждается в "
                + "боте</gradient>",
            "[message]     <color:#69747E>↳ </color><color:#A7F3D0>{account}</color>"));
        public Message WAITING = Message.of(List.of(
            "[message]   <color:#67E8F9>●</color>  <gradient:#67E8F9:#A78BFA><bold>Подтвердите "
                + "вход</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>кнопка уже в {service}</color>"));
        public Message STATUS_LINKED = Message.of(List.of(
            "[message]   <color:#86EFAC>●</color>  <color:#FFFFFF>{service}</color>  "
                + "<color:#A7F3D0>{account}</color>   <click:run_command:'/link remove {id}'><hover:show_text:' "
                + "<color:#FF8A8A><bold>Отвязать</bold></color><newline><newline> <color:#C2CBD3>Вход перестанет "
                + "подтверждаться в боте</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ "
                + "</color><color:#FF8A8A>Отвязать</color><color:#69747E> ]</color></hover></click>"));
        public Message STATUS_FREE = Message.of(List.of(
            "[message]   <color:#69747E>●</color>  <color:#FFFFFF>{service}</color>  <color:#69747E>не "
                + "привязан</color>   <click:run_command:'/link {id}'><hover:show_text:' "
                + "<color:#67E8F9><bold>Привязать</bold></color><newline><newline> <color:#C2CBD3>Привязать "
                + "{service} к аккаунту</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ "
                + "</color><color:#67E8F9>Привязать</color><color:#69747E> ]</color></hover></click>"));
        public Message STATUS_LOCKED = Message.of(List.of(
            "[message]   <color:#86EFAC>●</color>  <color:#FFFFFF>{service}</color>  "
                + "<color:#A7F3D0>{account}</color><color:#69747E>   отвязать можно в боте</color>"));
        public Message UNLINK_IN_BOT = Message.of(List.of(
            "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Не "
                + "отсюда</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>{service} отвязывается только в "
                + "боте</color>"));
        public Message UNLINK_BY_ADMIN = Message.of(List.of(
            "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Только "
                + "администрация</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>попросите отвязать {service}</color>"));
        public Message DISABLED = Message.of(List.of(
            "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Привязка "
                + "выключена</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>на этом сервере нет мессенджеров</color>"));
        public Message CLOSED = Message.of(List.of(
            "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Новые привязки {service} "
                + "закрыты</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>обратитесь к администратору</color>"));
        public Message STARTING = Message.of(List.of(
            "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>{service} "
                + "просыпается</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>повторите через пару секунд</color>"));
        public Message NO_PENDING = Message.of(List.of(
            "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Подтверждать "
                + "нечего</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>запрос закрыт или устарел</color>   "
                + "<click:run_command:'/link'><hover:show_text:' <color:#67E8F9><bold>Мои "
                + "привязки</bold></color><newline><newline> <color:#C2CBD3>Посмотреть привязанные "
                + "мессенджеры</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#67E8F9>Мои "
                + "привязки</color><color:#69747E> ]</color></hover></click>"));
        public Message DENIED = Message.of(List.of(
            "[message]   <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Привязка "
                + "отклонена</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>ничего не привязано, аккаунт в "
                + "порядке</color>"));
        public Message CANCELLED = Message.of(List.of(
            "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>Привязка "
                + "отменена</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>отменили в {service}</color>"));
        public Message REMOVED = Message.of(List.of(
            "[message]   <color:#86EFAC>●</color>  <gradient:#86EFAC:#67E8F9><bold>{service} "
                + "отвязан</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>вход там больше не подтверждается</color>"));
        public Message REMINDER = Message.of(List.of(
            "[message] ",
            "[message]   <color:#FFB347>●</color>  <gradient:#FFB347:#FF772A><bold>Аккаунт "
                + "открыт</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>подтверждайте входы в мессенджере</color>",
            "[message]        <click:run_command:'/link'><hover:show_text:' <color:#67E8F9><bold>✦ "
                + "Защитить</bold></color><newline><newline> <color:#C2CBD3>Пустят только вас: каждый вход спросит "
                + "разрешения в боте</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#67E8F9>✦ "
                + "Защитить</color><color:#69747E> ]</color></hover></click><color:#69747E>  это минута</color>",
            "[message] "));
        public Message REQUIRED_SERVER = Message.of(List.of(
            "[message]   <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>{server} пока "
                + "закрыт</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>нужна привязка мессенджера</color>   "
                + "<click:run_command:'/link'><hover:show_text:' "
                + "<color:#67E8F9><bold>Привязать</bold></color><newline><newline> <color:#C2CBD3>Показать "
                + "доступные мессенджеры</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ "
                + "</color><color:#67E8F9>Привязать</color><color:#69747E> ]</color></hover></click>"));
        public Message NOT_LINKED = Message.of(List.of(
            "[message]   <color:#C2CBD3>●</color>  <gradient:#C2CBD3:#8A8F98><bold>{service} не "
                + "привязан</bold></gradient>",
            "[message]      <color:#69747E>↳ </color><color:#C2CBD3>отвязывать нечего</color>"));
        public Message USAGE = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/link '><hover:show_text:' "
                + "<color:#FFC27A><bold>/link</bold></color><newline><newline> <color:#C2CBD3>Привязать мессенджер "
                + "к аккаунту</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/link</underlined></color> "
                + "<color:#69747E>[{services} | remove <мессенджер>]</color></hover></click></color>"));
        public Message KICKED = Message.of(List.of(
            "[message] <gradient:#FFB347:#FF772A><bold>Вы отключены</bold></gradient>",
            "[message] ",
            "[message] <color:#FFFFFF>Это сделали через бота {service}.</color>",
            "[message] ",
            "[message] ",
            "[message] <color:#69747E>Если это были не вы, смените пароль</color>"));
    }
}
