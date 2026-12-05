package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Часть разделов {@link CommandTexts}. */
public final class CommandSectionTexts {
    public static final class Security {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            ALERT = Message.of(List.of(
                "",
                "  <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Someone tried to get into your "
                    + "account</bold></gradient>",
                "     <color:#C2CBD3>wrong attempts: {count}  •  last: {date}</color>",
                "     <color:#69747E>↳ IP </color><color:#A7F3D0>{ip}</color>  <click:run_command:'/pnauth "
                    + "security hide'><hover:show_text:' <color:#94A3B8><bold>🔒 Hide</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Date and IP show on hover only. Remembered</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#94A3B8>🔒 Hide</color><color:#69747E> ]</color></hover></click>",
                "",
                "     <click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFB347><bold>✎ Change "
                    + "password</bold></color><newline><newline> <color:#C2CBD3>Type your old and new "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>put "
                    + "into chat</color>'><color:#69747E>[ </color><color:#FFB347>✎ Change "
                    + "password</color><color:#69747E> ]</color></hover></click> <click:run_command:'/pnauth "
                    + "security'><hover:show_text:' <color:#67E8F9><bold>☰ History</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Who tried and when</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#67E8F9>☰ History</color><color:#69747E> ]</color></hover></click> "
                    + "<click:run_command:'/pnauth security ok'><hover:show_text:' <color:#86EFAC><bold>✔ That was "
                    + "me</bold></color><newline><newline> <color:#C2CBD3>Stop reminding about these "
                    + "attempts</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#86EFAC>✔ That was "
                    + "me</color><color:#69747E> ]</color></hover></click>",
                ""));
            ALERT_HIDDEN = Message.of(List.of(
                "",
                "  <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Someone tried to get into your "
                    + "account</bold></gradient>",
                "     <color:#C2CBD3>wrong attempts: {count}  •  last: </color><hover:show_text:' "
                    + "<color:#C2CBD3>When</color><newline><newline> "
                    + "<color:#A7F3D0>{date}</color>'><color:#69747E>••.•• ••:••</color></hover>",
                "     <color:#69747E>↳ IP </color><hover:show_text:' <color:#C2CBD3>From "
                    + "where</color><newline><newline> "
                    + "<color:#A7F3D0>{ip}</color>'><color:#69747E>•••.•••.•••</color></hover>  "
                    + "<click:run_command:'/pnauth security show'><hover:show_text:' <color:#C4B5FD><bold>👁 "
                    + "Show</bold></color><newline><newline> <color:#C2CBD3>Date and IP stay visible. "
                    + "Remembered</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#C4B5FD>👁 "
                    + "Show</color><color:#69747E> ]</color></hover></click>",
                "",
                "     <click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFB347><bold>✎ Change "
                    + "password</bold></color><newline><newline> <color:#C2CBD3>Type your old and new "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>put "
                    + "into chat</color>'><color:#69747E>[ </color><color:#FFB347>✎ Change "
                    + "password</color><color:#69747E> ]</color></hover></click> <click:run_command:'/pnauth "
                    + "security'><hover:show_text:' <color:#67E8F9><bold>☰ History</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Who tried and when</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#67E8F9>☰ History</color><color:#69747E> ]</color></hover></click> "
                    + "<click:run_command:'/pnauth security ok'><hover:show_text:' <color:#86EFAC><bold>✔ That was "
                    + "me</bold></color><newline><newline> <color:#C2CBD3>Stop reminding about these "
                    + "attempts</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#86EFAC>✔ That was "
                    + "me</color><color:#69747E> ]</color></hover></click>",
                ""));
            LINE_HIDDEN = Message.of(
                "  <color:#FF8A8A>●</color> <hover:show_text:' <color:#C2CBD3>When</color><newline><newline> "
                    + "<color:#A7F3D0>{date}</color>'><color:#69747E>••.•• ••:••</color></hover><color:#69747E>  "
                    + "</color><color:#C2CBD3>{what} ×{count}</color><color:#69747E>  IP </color><hover:show_text:' "
                    + "<color:#C2CBD3>From where</color><newline><newline> "
                    + "<color:#A7F3D0>{ip}</color>'><color:#69747E>•••.•••</color></hover>");
            LINE_SEEN_HIDDEN = Message.of(
                "  <color:#69747E>• </color><hover:show_text:' <color:#C2CBD3>When</color><newline><newline> "
                    + "<color:#A7F3D0>{date}</color>'><color:#69747E>••.•• ••:••</color></hover><color:#69747E>  "
                    + "{what} ×{count}  IP </color><hover:show_text:' <color:#C2CBD3>From "
                    + "where</color><newline><newline> "
                    + "<color:#A7F3D0>{ip}</color>'><color:#69747E>•••.•••</color></hover>");
            REVEAL = Message.of(
                "     <click:run_command:'/pnauth security show'><hover:show_text:' <color:#C4B5FD><bold>👁 "
                    + "Show</bold></color><newline><newline> <color:#C2CBD3>Date and IP stay visible. "
                    + "Remembered</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#C4B5FD>👁 "
                    + "Show</color><color:#69747E> ]</color></hover></click>");
            CONCEAL = Message.of(
                "     <click:run_command:'/pnauth security hide'><hover:show_text:' <color:#94A3B8><bold>🔒 "
                    + "Hide</bold></color><newline><newline> <color:#C2CBD3>Date and IP show on hover only. "
                    + "Remembered</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>click</color>'><color:#69747E>[ </color><color:#94A3B8>🔒 "
                    + "Hide</color><color:#69747E> ]</color></hover></click>");
            SHOWN = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Date and IP are now always visible.</color>");
            HIDDEN = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Date and IP are hidden, hover to see them.</color>");
            HEADER = Message.of(List.of(
                "",
                "  <gradient:#FFB347:#FF772A><bold>Login attempts</bold></gradient>"));
            LINE = Message.of(
                "  <color:#FF8A8A>●</color> <color:#A7F3D0>{date}</color><color:#69747E>  "
                    + "</color><color:#C2CBD3>{what} ×{count}</color><color:#69747E>  IP {ip}</color>");
            LINE_SEEN = Message.of("  <color:#69747E>• {date}  {what} ×{count}  IP {ip}</color>");
            ACTIONS = Message.of(List.of(
                "",
                "     <click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFB347><bold>✎ Change "
                    + "password</bold></color><newline><newline> <color:#C2CBD3>Type your old and new "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>put "
                    + "into chat</color>'><color:#69747E>[ </color><color:#FFB347>✎ Change "
                    + "password</color><color:#69747E> ]</color></hover></click> <click:run_command:'/pnauth security "
                    + "ok'><hover:show_text:' <color:#86EFAC><bold>✔ That was me</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Stop reminding about these attempts</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>click</color>'><color:#69747E>[ "
                    + "</color><color:#86EFAC>✔ That was me</color><color:#69747E> ]</color></hover></click>"));
            EMPTY = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>No failed attempts. Your account is calm.</color>");
            ACKNOWLEDGED = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Noted. No more reminders.</color>");
            UNKNOWN_PLAYER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>No such account.</color>");
            PASSWORD = Message.of("wrong password");
            CODE = Message.of("wrong 2FA code");
            DENIED = Message.of("rejected in messenger");
        }

        public Message ALERT = Message.of(List.of(
            "",
            "  <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Кто-то пытался войти в ваш "
                + "аккаунт</bold></gradient>",
            "     <color:#C2CBD3>неудачных попыток: {count}  •  последняя: {date}</color>",
            "     <color:#69747E>↳ IP </color><color:#A7F3D0>{ip}</color>  <click:run_command:'/pnauth "
                + "security hide'><hover:show_text:' <color:#94A3B8><bold>🔒 "
                + "Скрывать</bold></color><newline><newline> <color:#C2CBD3>Дата и IP будут видны только при "
                + "наведении. Запомнится</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#94A3B8>🔒 "
                + "Скрывать</color><color:#69747E> ]</color></hover></click>",
            "",
            "     <click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFB347><bold>✎ "
                + "Сменить пароль</bold></color><newline><newline> <color:#C2CBD3>Впишите старый и новый "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>вставить в чат</color>'><color:#69747E>[ </color><color:#FFB347>✎ Сменить "
                + "пароль</color><color:#69747E> ]</color></hover></click> <click:run_command:'/pnauth "
                + "security'><hover:show_text:' <color:#67E8F9><bold>☰ История</bold></color><newline><newline> "
                + "<color:#C2CBD3>Кто пытался и когда</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>нажать</color>'><color:#69747E>[ "
                + "</color><color:#67E8F9>☰ История</color><color:#69747E> ]</color></hover></click> "
                + "<click:run_command:'/pnauth security ok'><hover:show_text:' <color:#86EFAC><bold>✔ Это был "
                + "я</bold></color><newline><newline> <color:#C2CBD3>Больше не напоминать об этих "
                + "попытках</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#86EFAC>✔ Это был "
                + "я</color><color:#69747E> ]</color></hover></click>",
            ""));
        public Message ALERT_HIDDEN = Message.of(List.of(
            "",
            "  <color:#FF8A8A>●</color>  <gradient:#FF8A8A:#FF5C7A><bold>Кто-то пытался войти в ваш "
                + "аккаунт</bold></gradient>",
            "     <color:#C2CBD3>неудачных попыток: {count}  •  последняя: </color><hover:show_text:' "
                + "<color:#C2CBD3>Когда</color><newline><newline> "
                + "<color:#A7F3D0>{date}</color>'><color:#69747E>••.•• ••:••</color></hover>",
            "     <color:#69747E>↳ IP </color><hover:show_text:' "
                + "<color:#C2CBD3>Откуда</color><newline><newline> "
                + "<color:#A7F3D0>{ip}</color>'><color:#69747E>•••.•••.•••</color></hover>  "
                + "<click:run_command:'/pnauth security show'><hover:show_text:' <color:#C4B5FD><bold>👁 "
                + "Показывать</bold></color><newline><newline> <color:#C2CBD3>Дата и IP будут видны всегда. "
                + "Запомнится</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#C4B5FD>👁 "
                + "Показывать</color><color:#69747E> ]</color></hover></click>",
            "",
            "     <click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFB347><bold>✎ "
                + "Сменить пароль</bold></color><newline><newline> <color:#C2CBD3>Впишите старый и новый "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>вставить в чат</color>'><color:#69747E>[ </color><color:#FFB347>✎ Сменить "
                + "пароль</color><color:#69747E> ]</color></hover></click> <click:run_command:'/pnauth "
                + "security'><hover:show_text:' <color:#67E8F9><bold>☰ История</bold></color><newline><newline> "
                + "<color:#C2CBD3>Кто пытался и когда</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>нажать</color>'><color:#69747E>[ "
                + "</color><color:#67E8F9>☰ История</color><color:#69747E> ]</color></hover></click> "
                + "<click:run_command:'/pnauth security ok'><hover:show_text:' <color:#86EFAC><bold>✔ Это был "
                + "я</bold></color><newline><newline> <color:#C2CBD3>Больше не напоминать об этих "
                + "попытках</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#86EFAC>✔ Это был "
                + "я</color><color:#69747E> ]</color></hover></click>",
            ""));
        public Message LINE_HIDDEN = Message.of(
            "  <color:#FF8A8A>●</color> <hover:show_text:' <color:#C2CBD3>Когда</color><newline><newline> "
                + "<color:#A7F3D0>{date}</color>'><color:#69747E>••.•• ••:••</color></hover><color:#69747E>  "
                + "</color><color:#C2CBD3>{what} ×{count}</color><color:#69747E>  IP </color><hover:show_text:' "
                + "<color:#C2CBD3>Откуда</color><newline><newline> "
                + "<color:#A7F3D0>{ip}</color>'><color:#69747E>•••.•••</color></hover>");
        public Message LINE_SEEN_HIDDEN = Message.of(
            "  <color:#69747E>• </color><hover:show_text:' <color:#C2CBD3>Когда</color><newline><newline> "
                + "<color:#A7F3D0>{date}</color>'><color:#69747E>••.•• ••:••</color></hover><color:#69747E>  "
                + "{what} ×{count}  IP </color><hover:show_text:' <color:#C2CBD3>Откуда</color><newline><newline> "
                + "<color:#A7F3D0>{ip}</color>'><color:#69747E>•••.•••</color></hover>");
        public Message REVEAL = Message.of(
            "     <click:run_command:'/pnauth security show'><hover:show_text:' <color:#C4B5FD><bold>👁 "
                + "Показывать</bold></color><newline><newline> <color:#C2CBD3>Дата и IP будут видны всегда. "
                + "Запомнится</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#C4B5FD>👁 "
                + "Показывать</color><color:#69747E> ]</color></hover></click>");
        public Message CONCEAL = Message.of(
            "     <click:run_command:'/pnauth security hide'><hover:show_text:' <color:#94A3B8><bold>🔒 "
                + "Скрывать</bold></color><newline><newline> <color:#C2CBD3>Дата и IP будут видны только при "
                + "наведении. Запомнится</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>нажать</color>'><color:#69747E>[ </color><color:#94A3B8>🔒 "
                + "Скрывать</color><color:#69747E> ]</color></hover></click>");
        public Message SHOWN = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Дата и IP теперь видны всегда.</color>");
        public Message HIDDEN = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Дата и IP скрыты, наведите, чтобы увидеть.</color>");
        public Message HEADER = Message.of(List.of(
            "",
            "  <gradient:#FFB347:#FF772A><bold>Попытки входа</bold></gradient>"));
        public Message LINE = Message.of(
            "  <color:#FF8A8A>●</color> <color:#A7F3D0>{date}</color><color:#69747E>  "
                + "</color><color:#C2CBD3>{what} ×{count}</color><color:#69747E>  IP {ip}</color>");
        public Message LINE_SEEN = Message.of("  <color:#69747E>• {date}  {what} ×{count}  IP {ip}</color>");
        public Message ACTIONS = Message.of(List.of(
            "",
            "     <click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFB347><bold>✎ "
                + "Сменить пароль</bold></color><newline><newline> <color:#C2CBD3>Впишите старый и новый "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>вставить в чат</color>'><color:#69747E>[ </color><color:#FFB347>✎ Сменить "
                + "пароль</color><color:#69747E> ]</color></hover></click> <click:run_command:'/pnauth security "
                + "ok'><hover:show_text:' <color:#86EFAC><bold>✔ Это был я</bold></color><newline><newline> "
                + "<color:#C2CBD3>Больше не напоминать об этих попытках</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>нажать</color>'><color:#69747E>[ "
                + "</color><color:#86EFAC>✔ Это был я</color><color:#69747E> ]</color></hover></click>"));
        public Message EMPTY = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Неудачных попыток не было. Всё спокойно.</color>");
        public Message ACKNOWLEDGED = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Отметили. Напоминать не будем.</color>");
        public Message UNKNOWN_PLAYER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Такого аккаунта нет.</color>");
        public Message PASSWORD = Message.of("неверный пароль");
        public Message CODE = Message.of("неверный код 2FA");
        public Message DENIED = Message.of("отклонён в мессенджере");
    }
}
