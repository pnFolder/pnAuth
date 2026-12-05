package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Файл {@code texts/2fa.yml}: 2FA. Русский — в полях, английский ставит english() в том же классе. */
public final class TwoFactorTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        PROMPT.english();
        RESULT.english();
        TOTP.english();
    }

    public Prompt PROMPT = new Prompt();
    public Result RESULT = new Result();
    public Totp TOTP = new Totp();

    public static final class Prompt {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            TOTP_PENDING = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Enter your 2FA code "
                    + "<color:#69747E>↳</color> <click:suggest_command:'/totp verify '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/totp verify</bold></color><newline><newline> <color:#C2CBD3>Confirm "
                    + "two-factor code</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/totp "
                    + "verify</underlined></color> <color:#69747E><code></color></hover></click></color>"));
        }

        public Message TOTP_PENDING = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Введите код 2FA <color:#69747E>↳</color> "
                + "<click:suggest_command:'/totp verify '><hover:show_text:' <color:#FFC27A><bold>/totp "
                + "verify</bold></color><newline><newline> <color:#C2CBD3>Подтвердить код "
                + "2FA</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить "
                + "в чат</color>'><color:#FFC27A><underlined>/totp verify</underlined></color> "
                + "<color:#69747E><код></color></hover></click></color>"));
    }

    public static final class Result {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            TOTP_REQUIRED = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Enter your two-factor code "
                    + "<color:#69747E>↳</color> <click:suggest_command:'/totp verify '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/totp verify</bold></color><newline><newline> <color:#C2CBD3>Confirm "
                    + "two-factor code</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/totp "
                    + "verify</underlined></color> <color:#69747E><code></color></hover></click></color>"));
            TOTP_INVALID = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Invalid two-factor code.</color>"));
            TOTP_ALREADY_ENABLED = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Two-factor protection is already "
                    + "enabled.</color>"));
            TOTP_NOT_ENABLED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Two-factor protection is not "
                    + "enabled.</color>"));
            TOTP_ENABLED = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Two-factor protection "
                    + "<color:#9EFC65>enabled</color><color:#FFFFFF>.</color></color>"));
            TOTP_DISABLED = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Two-factor protection "
                    + "<color:#FF8A8A>disabled</color><color:#FFFFFF>.</color></color>"));
            TOTP_SETUP_REQUIRED = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Start setup first <color:#69747E>↳</color> "
                    + "<click:suggest_command:'/totp enable '><hover:show_text:' <color:#FFC27A><bold>/totp "
                    + "enable</bold></color><newline><newline> <color:#C2CBD3>Start two-factor "
                    + "setup</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                    + "into chat</color>'><color:#FFC27A><underlined>/totp enable</underlined></color> "
                    + "<color:#69747E><password></color></hover></click></color>"));
            RECOVERY_CODE_INVALID = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Invalid recovery code.</color>"));
        }

        public Message TOTP_REQUIRED = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Введите код 2FA <color:#69747E>↳</color> "
                + "<click:suggest_command:'/totp verify '><hover:show_text:' <color:#FFC27A><bold>/totp "
                + "verify</bold></color><newline><newline> <color:#C2CBD3>Подтвердить код "
                + "2FA</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить "
                + "в чат</color>'><color:#FFC27A><underlined>/totp verify</underlined></color> "
                + "<color:#69747E><код></color></hover></click></color>"));
        public Message TOTP_INVALID = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Неверный код 2FA.</color>"));
        public Message TOTP_ALREADY_ENABLED = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Двухфакторная защита уже включена.</color>"));
        public Message TOTP_NOT_ENABLED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Двухфакторная защита не включена.</color>"));
        public Message TOTP_ENABLED = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Двухфакторная защита "
                + "<color:#9EFC65>включена</color><color:#FFFFFF>.</color></color>"));
        public Message TOTP_DISABLED = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Двухфакторная защита "
                + "<color:#FF8A8A>отключена</color><color:#FFFFFF>.</color></color>"));
        public Message TOTP_SETUP_REQUIRED = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Сначала начните настройку "
                + "<color:#69747E>↳</color> <click:suggest_command:'/totp enable '><hover:show_text:' "
                + "<color:#FFC27A><bold>/totp enable</bold></color><newline><newline> <color:#C2CBD3>Начать "
                + "настройку 2FA</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/totp "
                + "enable</underlined></color> <color:#69747E><пароль></color></hover></click></color>"));
        public Message RECOVERY_CODE_INVALID = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Неверный код восстановления.</color>"));
    }

    public static final class Totp {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            SECRET = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>2FA secret</color> "
                    + "<color:#69747E>↳</color> <click:copy_to_clipboard:'{secret}'><hover:show_text:' "
                    + "<color:#A7F3D0><bold>2FA secret</bold></color><newline><newline> "
                    + "<color:#C2CBD3>{secret}</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Copy</color>'><color:#A7F3D0><underlined>{secret}</underlined></color></hover></c"
                    + "lick></color>");
            URI = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>App link</color> "
                    + "<color:#69747E>↳</color> <click:copy_to_clipboard:'{uri}'><hover:show_text:' "
                    + "<color:#FFC27A><bold>Authenticator link</bold></color><newline><newline> "
                    + "<color:#C2CBD3>{uri}</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Copy</color>'><color:#FFC27A><underlined>{uri}</underlined></color></hover></clic"
                    + "k></color>");
            RECOVERY = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Recovery codes</color> "
                    + "<color:#69747E>↳</color> <click:copy_to_clipboard:'{codes}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>Keep them somewhere safe</bold></color><newline><newline> "
                    + "<color:#C2CBD3>{codes}</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Copy</color>'><color:#FFFFFF><underlined>{codes}</underlined></color></hover></cl"
                    + "ick></color>");
            CONFIRM = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF>Confirm setup <color:#69747E>↳</color> "
                    + "<click:suggest_command:'/totp verify '><hover:show_text:' <color:#FFC27A><bold>/totp "
                    + "verify</bold></color><newline><newline> <color:#C2CBD3>Confirm two-factor "
                    + "code</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                    + "into chat</color>'><color:#FFC27A><underlined>/totp verify</underlined></color> "
                    + "<color:#69747E><code></color></hover></click></color>");
        }

        public Message SECRET = Message.of(
            "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Секрет 2FA</color> "
                + "<color:#69747E>↳</color> <click:copy_to_clipboard:'{secret}'><hover:show_text:' "
                + "<color:#A7F3D0><bold>Секрет 2FA</bold></color><newline><newline> "
                + "<color:#C2CBD3>{secret}</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Скопировать</color>'><color:#A7F3D0><underlined>{secret}</underlined></color></ho"
                + "ver></click></color>");
        public Message URI = Message.of(
            "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Ссылка для приложения</color> "
                + "<color:#69747E>↳</color> <click:copy_to_clipboard:'{uri}'><hover:show_text:' "
                + "<color:#FFC27A><bold>Ссылка для приложения</bold></color><newline><newline> "
                + "<color:#C2CBD3>{uri}</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Скопировать</color>'><color:#FFC27A><underlined>{uri}</underlined></color></hover"
                + "></click></color>");
        public Message RECOVERY = Message.of(
            "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Коды восстановления</color> "
                + "<color:#69747E>↳</color> <click:copy_to_clipboard:'{codes}'><hover:show_text:' "
                + "<color:#FFFFFF><bold>Сохраните их в надёжном месте</bold></color><newline><newline> "
                + "<color:#C2CBD3>{codes}</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Скопировать</color>'><color:#FFFFFF><underlined>{codes}</underlined></color></hov"
                + "er></click></color>");
        public Message CONFIRM = Message.of(
            "  <color:#FFB347>✦</color>  <color:#FFFFFF>Подтвердите настройку <color:#69747E>↳</color> "
                + "<click:suggest_command:'/totp verify '><hover:show_text:' <color:#FFC27A><bold>/totp "
                + "verify</bold></color><newline><newline> <color:#C2CBD3>Подтвердить код "
                + "2FA</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить "
                + "в чат</color>'><color:#FFC27A><underlined>/totp verify</underlined></color> "
                + "<color:#69747E><код></color></hover></click></color>");
    }
}
