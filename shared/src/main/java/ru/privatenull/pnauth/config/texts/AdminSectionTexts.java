package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Часть разделов {@link AdminTexts}. */
public final class AdminSectionTexts {
        public static final class AdminCommands {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                UNLINK = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth unlink '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "unlink</bold></color><newline><newline> <color:#C2CBD3>Show or unlink "
                        + "messengers</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "unlink</underlined></color> <color:#69747E><player> [messenger | "
                        + "all]</color></hover></click></color>");
                UNREGISTER = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth unregister '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "unregister</bold></color><newline><newline> <color:#C2CBD3>Delete a player "
                        + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "unregister</underlined></color> <color:#69747E><player></color></hover></click></color>");
                CHANGEPASSWORD = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth changepassword '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "changepassword</bold></color><newline><newline> <color:#C2CBD3>Set a new "
                        + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "changepassword</underlined></color> <color:#69747E><player> "
                        + "<password></color></hover></click></color>");
                FORCELOGIN = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth forcelogin '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "forcelogin</bold></color><newline><newline> <color:#C2CBD3>Authenticate a "
                        + "player</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "forcelogin</underlined></color> <color:#69747E><player></color></hover></click></color>");
                FORCEREGISTER = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth forceregister '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "forceregister</bold></color><newline><newline> <color:#C2CBD3>Register a "
                        + "player</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "forceregister</underlined></color> <color:#69747E><player> "
                        + "<password></color></hover></click></color>");
                FORCEPREMIUM = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth forcepremium '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "forcepremium</bold></color><newline><newline> <color:#C2CBD3>Toggle premium "
                        + "login</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                        + "into chat</color>'><color:#FFC27A><underlined>/auth forcepremium</underlined></color> "
                        + "<color:#69747E><player></color></hover></click></color>");
                MIGRATE = Message.of(List.of(
                "  <gradient:#FFB347:#FF772A><bold>Account import</bold></gradient>  <color:#69747E>click a plugin</color>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate baronessauth '><color:#FFC27A><underlined>BaronessAuth</underlined></color></click>  <color:#C2CBD3>passwords, premium, logins</color>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate authme '><color:#FFC27A><underlined>AuthMe</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate limboauth '><color:#FFC27A><underlined>LimboAuth</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate nlogin '><color:#FFC27A><underlined>nLogin</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate jpremium '><color:#FFC27A><underlined>JPremium</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate librelogin '><color:#FFC27A><underlined>LibreLogin</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate tiauth '><color:#FFC27A><underlined>TiAuth</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate mcauth '><color:#FFC27A><underlined>McAuth</underlined></color></click>",
                "     <color:#69747E>↳</color> <color:#A7F3D0>/auth migrate plugin jdbc-url [user] [password]</color>",
                "     <color:#69747E>↳</color> <color:#C2CBD3>add <color:#A7F3D0>--check</color> to count only, nothing is written</color>",
                "     <color:#69747E>↳</color> <color:#C2CBD3>url: jdbc:h2:file:..., jdbc:sqlite:..., jdbc:mysql://..., jdbc:postgresql://...</color>"));
                BROADCAST = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth broadcast '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "broadcast</bold></color><newline><newline> <color:#C2CBD3>Announce to all "
                        + "players</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "broadcast</underlined></color> <color:#69747E><message></color></hover></click></color>");
                INFO = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth info '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "info</bold></color><newline><newline> <color:#C2CBD3>Everything about a player "
                        + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "info</underlined></color> <color:#69747E><player></color></hover></click></color>");
                IP = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth ip '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "ip</bold></color><newline><newline> <color:#C2CBD3>Accounts from one "
                        + "IP</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                        + "into chat</color>'><color:#FFC27A><underlined>/auth ip</underlined></color> <color:#69747E><IP "
                        + "| player></color></hover></click></color>");
                BACKUP = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth backup '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "backup</bold></color><newline><newline> <color:#C2CBD3>Database "
                        + "backups</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/auth "
                        + "backup</underlined></color> <color:#69747E>[create | list | info | restore "
                        + "<file> [--force]]</color></hover></click></color>");
                UNLOCK = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth unlock '><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "unlock</bold></color><newline><newline> <color:#C2CBD3>Lift rejoin delay, login lockout and IP "
                        + "ban</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                        + "into chat</color>'><color:#FFC27A><underlined>/auth unlock</underlined></color> "
                        + "<color:#69747E><player | IP></color></hover></click></color>");
                LIMBO = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                        + "<click:suggest_command:'/auth limbo'><hover:show_text:' <color:#FFC27A><bold>/auth "
                        + "limbo</bold></color><newline><newline> <color:#C2CBD3>Embedded server</color><newline><newline> "
                        + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert into "
                        + "chat</color>'><color:#FFC27A><underlined>/auth limbo</underlined></color> "
                        + "<color:#69747E>[restart]</color></hover></click></color>");
            }

            public Message UNLINK = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth unlink '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "unlink</bold></color><newline><newline> <color:#C2CBD3>Посмотреть или отвязать "
                    + "мессенджеры</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "unlink</underlined></color> <color:#69747E><игрок> [мессенджер | "
                    + "all]</color></hover></click></color>");
            public Message UNREGISTER = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth unregister '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "unregister</bold></color><newline><newline> <color:#C2CBD3>Удалить аккаунт "
                    + "игрока</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "unregister</underlined></color> <color:#69747E><игрок></color></hover></click></color>");
            public Message CHANGEPASSWORD = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth changepassword '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "changepassword</bold></color><newline><newline> <color:#C2CBD3>Задать новый "
                    + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "changepassword</underlined></color> <color:#69747E><игрок> "
                    + "<пароль></color></hover></click></color>");
            public Message FORCELOGIN = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth forcelogin '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "forcelogin</bold></color><newline><newline> <color:#C2CBD3>Авторизовать "
                    + "игрока</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "forcelogin</underlined></color> <color:#69747E><игрок></color></hover></click></color>");
            public Message FORCEREGISTER = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth forceregister '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "forceregister</bold></color><newline><newline> <color:#C2CBD3>Зарегистрировать "
                    + "игрока</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "forceregister</underlined></color> <color:#69747E><игрок> "
                    + "<пароль></color></hover></click></color>");
            public Message FORCEPREMIUM = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth forcepremium '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "forcepremium</bold></color><newline><newline> <color:#C2CBD3>Вход по лицензии для "
                    + "игрока</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "forcepremium</underlined></color> <color:#69747E><игрок></color></hover></click></color>");
            public Message MIGRATE = Message.of(List.of(
                "  <gradient:#FFB347:#FF772A><bold>Перенос аккаунтов</bold></gradient>  <color:#69747E>нажмите на плагин</color>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate baronessauth '><color:#FFC27A><underlined>BaronessAuth</underlined></color></click>  <color:#C2CBD3>пароли, лицензия, входы</color>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate authme '><color:#FFC27A><underlined>AuthMe</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate limboauth '><color:#FFC27A><underlined>LimboAuth</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate nlogin '><color:#FFC27A><underlined>nLogin</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate jpremium '><color:#FFC27A><underlined>JPremium</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate librelogin '><color:#FFC27A><underlined>LibreLogin</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate tiauth '><color:#FFC27A><underlined>TiAuth</underlined></color></click>",
                "  <color:#FFB347>▸</color> <click:suggest_command:'/auth migrate mcauth '><color:#FFC27A><underlined>McAuth</underlined></color></click>",
                "     <color:#69747E>↳</color> <color:#A7F3D0>/auth migrate плагин адрес-базы [логин] [пароль]</color>",
                "     <color:#69747E>↳</color> <color:#C2CBD3>добавьте <color:#A7F3D0>--check</color> и ничего не запишется: только подсчёт</color>",
                "     <color:#69747E>↳</color> <color:#C2CBD3>адрес: jdbc:h2:file:..., jdbc:sqlite:..., jdbc:mysql://..., jdbc:postgresql://...</color>"));
            public Message BROADCAST = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth broadcast '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "broadcast</bold></color><newline><newline> <color:#C2CBD3>Объявление всем "
                    + "игрокам</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "broadcast</underlined></color> <color:#69747E><сообщение></color></hover></click></color>");
            public Message INFO = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth info '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "info</bold></color><newline><newline> <color:#C2CBD3>Всё об аккаунте "
                    + "игрока</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "info</underlined></color> <color:#69747E><игрок></color></hover></click></color>");
            public Message IP = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth ip '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "ip</bold></color><newline><newline> <color:#C2CBD3>Аккаунты с одного "
                    + "IP</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить "
                    + "в чат</color>'><color:#FFC27A><underlined>/auth ip</underlined></color> <color:#69747E><IP | "
                    + "игрок></color></hover></click></color>");
            public Message BACKUP = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth backup '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "backup</bold></color><newline><newline> <color:#C2CBD3>Резервные копии "
                    + "базы</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "backup</underlined></color> <color:#69747E>[create | list | info | restore "
                    + "<файл> [--force]]</color></hover></click></color>");
            public Message UNLOCK = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth unlock '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "unlock</bold></color><newline><newline> <color:#C2CBD3>Снять задержку перезахода, блокировку "
                    + "входа и бан IP</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "unlock</underlined></color> <color:#69747E><игрок | IP></color></hover></click></color>");
            public Message LIMBO = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                    + "<click:suggest_command:'/auth limbo'><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "limbo</bold></color><newline><newline> <color:#C2CBD3>Встроенный "
                    + "сервер</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/auth "
                    + "limbo</underlined></color> <color:#69747E>[restart]</color></hover></click></color>");
        }

        public static final class AdminInfo {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                HEADER = Message.of(List.of(
                    "",
                    "  <gradient:#FFB347:#FF772A><bold>{player}</bold></gradient>  {state}"));
                STATE_AUTHENTICATED = Message.of("<color:#9EFC65>● in game, logged in</color>");
                STATE_WAITING = Message.of("<color:#FFB347>● in game, not logged in</color>");
                STATE_OFFLINE = Message.of("<color:#69747E>○ offline</color>");
                UUID = Message.of(
                    "  <color:#C2CBD3>UUID</color> <color:#69747E>↳</color> "
                        + "<click:copy_to_clipboard:'{uuid}'><hover:show_text:' "
                        + "<color:#A7F3D0><bold>UUID</bold></color><newline><newline> "
                        + "<color:#C2CBD3>{uuid}</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Copy</color>'><color:#A7F3D0><underlined>{uuid}</underlined></color></hover></cli"
                        + "ck>");
                REGISTERED = Message.of(
                    "  <color:#C2CBD3>Registered</color> <color:#69747E>↳</color> "
                        + "<color:#A7F3D0>{registered_at}</color><color:#69747E> · IP </color><click:run_command:'/pnauth "
                        + "ip {registered_ip}'><hover:show_text:' "
                        + "<color:#FFFFFF><bold>{registered_ip}</bold></color><newline><newline> <color:#C2CBD3>All "
                        + "accounts from this IP</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>{registered_ip}</underlined></color></ho"
                        + "ver></click>");
                LAST_LOGIN = Message.of(
                    "  <color:#C2CBD3>Last login</color> <color:#69747E>↳</color> "
                        + "<color:#A7F3D0>{last_login}</color><color:#69747E> · IP </color><click:run_command:'/pnauth ip "
                        + "{last_ip}'><hover:show_text:' <color:#FFFFFF><bold>{last_ip}</bold></color><newline><newline> "
                        + "<color:#C2CBD3>All accounts from this IP</color><newline><newline> "
                        + "<gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>{last_ip}</underlined></color></hover></"
                        + "click>");
                PROTECTION = Message.of(
                    "  <color:#C2CBD3>Protection</color> <color:#69747E>↳</color> <color:#C2CBD3>2FA "
                        + "</color><color:#A7F3D0>{totp}</color><color:#69747E> · </color><color:#C2CBD3>premium "
                        + "</color><color:#A7F3D0>{premium}</color>");
                LINKS = Message.of("  <color:#C2CBD3>Linked</color> <color:#69747E>↳</color> <color:#A7F3D0>{links}</color>");
                SAME_IP = Message.of(
                    "  <color:#C2CBD3>Same IP</color> <color:#69747E>↳</color> <color:#A7F3D0>{count}</color> "
                        + "<color:#69747E>accounts</color>  <click:run_command:'/pnauth ip {last_ip}'><hover:show_text:' "
                        + "<color:#FFFFFF><bold>show</bold></color><newline><newline> <color:#C2CBD3>All accounts from "
                        + "this IP</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>show</underlined></color></hover></click"
                        + ">");
                BLOCKS = Message.of(
                    "  <color:#C2CBD3>Blocked</color> <color:#69747E>↳</color> <color:#FFB347>{blocks}</color>  "
                        + "<click:run_command:'/pnauth unlock {player}'><hover:show_text:' "
                        + "<color:#FFFFFF><bold>lift</bold></color><newline><newline> <color:#C2CBD3>Lift all "
                        + "blocks</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Run</color>'><color:#FFC27A><underlined>lift</underlined></color></hover></click>");
                ACTIONS = Message.of(
                    "  <click:suggest_command:'/pnauth changepassword {player} '><hover:show_text:' "
                        + "<color:#FFFFFF><bold>New password</bold></color><newline><newline> <color:#C2CBD3>Set a new "
                        + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>New "
                        + "password</underlined></color></hover></click>   <click:run_command:'/pnauth forcelogin "
                        + "{player}'><hover:show_text:' <color:#FFFFFF><bold>Log in</bold></color><newline><newline> "
                        + "<color:#C2CBD3>Let the player in without a password</color><newline><newline> "
                        + "<gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Run</color>'><color:#FFC27A><underlined>Log "
                        + "in</underlined></color></hover></click>   <click:suggest_command:'/pnauth forcepremium "
                        + "{player}'><hover:show_text:' <color:#FFFFFF><bold>Premium</bold></color><newline><newline> "
                        + "<color:#C2CBD3>Toggle premium login</color><newline><newline> "
                        + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert into "
                        + "chat</color>'><color:#FFC27A><underlined>Premium</underlined></color></hover></click>   "
                        + "<click:suggest_command:'/pnauth unregister {player}'><hover:show_text:' "
                        + "<color:#FFFFFF><bold>Delete</bold></color><newline><newline> <color:#C2CBD3>Delete the account. "
                        + "A backup can bring it back.</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into "
                        + "chat</color>'><color:#FFC27A><underlined>Delete</underlined></color></hover></click>");
                YES = Message.of("yes");
                NO = Message.of("no");
                ON = Message.of("on");
                OFF = Message.of("off");
                NEVER = Message.of("never");
                NONE = Message.of("none");
            }

            public Message HEADER = Message.of(List.of(
                "",
                "  <gradient:#FFB347:#FF772A><bold>{player}</bold></gradient>  {state}"));
            public Message STATE_AUTHENTICATED = Message.of("<color:#9EFC65>● в игре, вошёл</color>");
            public Message STATE_WAITING = Message.of("<color:#FFB347>● в игре, не вошёл</color>");
            public Message STATE_OFFLINE = Message.of("<color:#69747E>○ не в сети</color>");
            public Message UUID = Message.of(
                "  <color:#C2CBD3>UUID</color> <color:#69747E>↳</color> "
                    + "<click:copy_to_clipboard:'{uuid}'><hover:show_text:' "
                    + "<color:#A7F3D0><bold>UUID</bold></color><newline><newline> "
                    + "<color:#C2CBD3>{uuid}</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Скопировать</color>'><color:#A7F3D0><underlined>{uuid}</underlined></color></hove"
                    + "r></click>");
            public Message REGISTERED = Message.of(
                "  <color:#C2CBD3>Регистрация</color> <color:#69747E>↳</color> "
                    + "<color:#A7F3D0>{registered_at}</color><color:#69747E> · IP </color><click:run_command:'/pnauth "
                    + "ip {registered_ip}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>{registered_ip}</bold></color><newline><newline> <color:#C2CBD3>Все "
                    + "аккаунты с этого IP</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>{registered_ip}</underlined></color>"
                    + "</hover></click>");
            public Message LAST_LOGIN = Message.of(
                "  <color:#C2CBD3>Последний вход</color> <color:#69747E>↳</color> "
                    + "<color:#A7F3D0>{last_login}</color><color:#69747E> · IP </color><click:run_command:'/pnauth ip "
                    + "{last_ip}'><hover:show_text:' <color:#FFFFFF><bold>{last_ip}</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Все аккаунты с этого IP</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>{last_ip}</underlined></color></hove"
                    + "r></click>");
            public Message PROTECTION = Message.of(
                "  <color:#C2CBD3>Защита</color> <color:#69747E>↳</color> <color:#C2CBD3>2FA "
                    + "</color><color:#A7F3D0>{totp}</color><color:#69747E> · </color><color:#C2CBD3>лицензия "
                    + "</color><color:#A7F3D0>{premium}</color>");
            public Message LINKS = Message.of("  <color:#C2CBD3>Привязки</color> <color:#69747E>↳</color> <color:#A7F3D0>{links}</color>");
            public Message SAME_IP = Message.of(
                "  <color:#C2CBD3>Тот же IP</color> <color:#69747E>↳</color> <color:#A7F3D0>{count}</color> "
                    + "<color:#69747E>аккаунтов</color>  <click:run_command:'/pnauth ip {last_ip}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>показать</bold></color><newline><newline> <color:#C2CBD3>Все аккаунты с "
                    + "этого IP</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>показать</underlined></color></hover"
                    + "></click>");
            public Message BLOCKS = Message.of(
                "  <color:#C2CBD3>Блокировки</color> <color:#69747E>↳</color> <color:#FFB347>{blocks}</color>  "
                    + "<click:run_command:'/pnauth unlock {player}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>снять</bold></color><newline><newline> <color:#C2CBD3>Снять все "
                    + "блокировки</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Выполнить</color>'><color:#FFC27A><underlined>снять</underlined></color></hover><"
                    + "/click>");
            public Message ACTIONS = Message.of(
                "  <click:suggest_command:'/pnauth changepassword {player} '><hover:show_text:' "
                    + "<color:#FFFFFF><bold>Новый пароль</bold></color><newline><newline> <color:#C2CBD3>Задать игроку "
                    + "новый пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>Новый "
                    + "пароль</underlined></color></hover></click>   <click:run_command:'/pnauth forcelogin "
                    + "{player}'><hover:show_text:' <color:#FFFFFF><bold>Авторизовать</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Пустить игрока без пароля</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Выполнить</color>'><color:#FFC27A><underlined>Авторизовать</underlined></color></"
                    + "hover></click>   <click:suggest_command:'/pnauth forcepremium {player}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>Лицензия</bold></color><newline><newline> <color:#C2CBD3>Включить или "
                    + "выключить вход по лицензии</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в "
                    + "чат</color>'><color:#FFC27A><underlined>Лицензия</underlined></color></hover></click>   "
                    + "<click:suggest_command:'/pnauth unregister {player}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>Удалить</bold></color><newline><newline> <color:#C2CBD3>Удалить аккаунт. "
                    + "Копия базы поможет вернуть его.</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить в "
                    + "чат</color>'><color:#FFC27A><underlined>Удалить</underlined></color></hover></click>");
            public Message YES = Message.of("да");
            public Message NO = Message.of("нет");
            public Message ON = Message.of("вкл");
            public Message OFF = Message.of("выкл");
            public Message NEVER = Message.of("ещё не было");
            public Message NONE = Message.of("нет");
        }

        public static final class AdminIp {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                HEADER = Message.of(List.of(
                    "",
                    "  <gradient:#FFB347:#FF772A><bold>IP {ip}</bold></gradient>  <color:#69747E>accounts: "
                        + "{count}</color>"));
                ENTRY = Message.of(
                    "  <color:#FFB347>▸</color> <click:run_command:'/pnauth info {player}'><hover:show_text:' "
                        + "<color:#FFFFFF><bold>{player}</bold></color><newline><newline> <color:#C2CBD3>Account "
                        + "details</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>{player}</underlined></color></hover></c"
                        + "lick>  <color:#69747E>{how} · {last_login}</color>");
                REGISTERED_HERE = Message.of("registered");
                LOGGED_HERE = Message.of("login");
                BOTH = Message.of("registered and login");
                EMPTY = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3>No accounts from "
                        + "<color:#A7F3D0>{ip}</color><color:#FFFFFF>.</color></color>");
            }

            public Message HEADER = Message.of(List.of(
                "",
                "  <gradient:#FFB347:#FF772A><bold>IP {ip}</bold></gradient>  <color:#69747E>аккаунтов: "
                    + "{count}</color>"));
            public Message ENTRY = Message.of(
                "  <color:#FFB347>▸</color> <click:run_command:'/pnauth info {player}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>{player}</bold></color><newline><newline> <color:#C2CBD3>Всё об "
                    + "аккаунте</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>{player}</underlined></color></hover"
                    + "></click>  <color:#69747E>{how} · {last_login}</color>");
            public Message REGISTERED_HERE = Message.of("регистрация");
            public Message LOGGED_HERE = Message.of("вход");
            public Message BOTH = Message.of("регистрация и вход");
            public Message EMPTY = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3>С IP <color:#A7F3D0>{ip}</color><color:#FFFFFF> "
                    + "аккаунтов нет.</color></color>");
        }

        public static final class AdminAlts {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                REGISTERED = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3><color:#A7F3D0>{player}</color><color:#FFFFFF> "
                        + "registered from IP </color><click:run_command:'/pnauth ip {ip}'><hover:show_text:' "
                        + "<color:#FFFFFF><bold>{ip}</bold></color><newline><newline> <color:#C2CBD3>All accounts from "
                        + "this IP</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>{ip}</underlined></color></hover></click"
                        + "><color:#69747E> · {count} acc.</color> <color:#69747E>↳</color> "
                        + "<color:#A7F3D0>{accounts}</color></color>");
                BLOCKED = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3><color:#A7F3D0>{player}</color><color:#FFFFFF> was "
                        + "not let in: registration limit on IP </color><click:run_command:'/pnauth ip "
                        + "{ip}'><hover:show_text:' <color:#FFFFFF><bold>{ip}</bold></color><newline><newline> "
                        + "<color:#C2CBD3>All accounts from this IP</color><newline><newline> "
                        + "<gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>{ip}</underlined></color></hover></click"
                        + "> <color:#69747E>↳</color> <color:#A7F3D0>{accounts}</color></color>");
                ON = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Multi-account alerts <color:#69747E>↳</color> "
                        + "<color:#9EFC65><bold>on</bold></color></color>");
                OFF = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF>Multi-account alerts <color:#69747E>↳</color> "
                        + "<color:#69747E><bold>off</bold></color></color>");
            }

            public Message REGISTERED = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3><color:#A7F3D0>{player}</color><color:#FFFFFF> "
                    + "зарегистрировался с IP </color><click:run_command:'/pnauth ip {ip}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>{ip}</bold></color><newline><newline> <color:#C2CBD3>Все аккаунты с этого "
                    + "IP</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>{ip}</underlined></color></hover></c"
                    + "lick><color:#69747E> · аккаунтов: {count}</color> <color:#69747E>↳</color> "
                    + "<color:#A7F3D0>{accounts}</color></color>");
            public Message BLOCKED = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3><color:#A7F3D0>{player}</color><color:#FFFFFF> не "
                    + "пущен: лимит регистраций с IP </color><click:run_command:'/pnauth ip {ip}'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>{ip}</bold></color><newline><newline> <color:#C2CBD3>Все аккаунты с этого "
                    + "IP</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>{ip}</underlined></color></hover></c"
                    + "lick> <color:#69747E>↳</color> <color:#A7F3D0>{accounts}</color></color>");
            public Message ON = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Уведомления о мультиаккаунтах "
                    + "<color:#69747E>↳</color> <color:#9EFC65><bold>включены</bold></color></color>");
            public Message OFF = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF>Уведомления о мультиаккаунтах "
                    + "<color:#69747E>↳</color> <color:#69747E><bold>выключены</bold></color></color>");
        }

        public static final class AdminUnlock {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                DONE = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#A7F3D0>{target}</color><color:#FFFFFF> "
                        + "unblocked</color> <color:#69747E>↳</color> <color:#69747E>{blocks}</color></color>");
                NOTHING = Message.of(
                    "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#A7F3D0>{target}</color><color:#FFFFFF> has "
                        + "no blocks.</color></color>");
                REJOIN = Message.of("rejoin {duration}");
                LOCKOUT = Message.of("login {duration}");
                BAN = Message.of("IP {duration}");
                CAPTCHA = Message.of("captcha");
                CAPTCHA_ENTRY = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3><color:#A7F3D0>{player}</color><color:#69747E> "
                        + "{ip}</color><color:#FFFFFF> captcha block, {seconds} s</color></color>");
            }

            public Message DONE = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2><color:#A7F3D0>{target}</color><color:#FFFFFF> "
                    + "разблокирован</color> <color:#69747E>↳</color> <color:#69747E>{blocks}</color></color>");
            public Message NOTHING = Message.of(
                "  <color:#FFB347>✦</color>  <color:#FFFFFF><color:#FFFFFF>У "
                    + "</color><color:#A7F3D0>{target}</color><color:#FFFFFF> блокировок нет.</color></color>");
            public Message REJOIN = Message.of("перезаход {duration}");
            public Message LOCKOUT = Message.of("вход {duration}");
            public Message BAN = Message.of("IP {duration}");
            public Message CAPTCHA = Message.of("капча");
            public Message CAPTCHA_ENTRY = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3><color:#A7F3D0>{player}</color><color:#69747E> "
                    + "{ip}</color><color:#FFFFFF> блок за капчу, {seconds} с</color></color>");
        }

        public static final class AdminBackup {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                CREATED = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Backup created <color:#69747E>↳</color> "
                        + "<color:#A7F3D0>{file}</color><color:#69747E> · {accounts} acc. · {size}</color></color>");
                HEADER = Message.of(List.of(
                    "",
                    "  <gradient:#FFB347:#FF772A><bold>Backups</bold></gradient>  <color:#69747E>{folder} · total "
                        + "{count}</color>"));
                ENTRY = Message.of(
                    "  <color:#FFB347>▸</color> <click:suggest_command:'/pnauth backup restore "
                        + "{file}'><hover:show_text:' <color:#FFFFFF><bold>{file}</bold></color><newline><newline> "
                        + "<color:#C2CBD3>Bring back deleted accounts from this backup. Existing ones are not "
                        + "changed.</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Insert into "
                        + "chat</color>'><color:#FFC27A><underlined>{file}</underlined></color></hover></click>  "
                        + "<color:#69747E>{date} · {size}</color>");
                EMPTY = Message.of(
                    "  <color:#FFB347>⚠</color>  <color:#FFF4E3>No backups yet. <color:#69747E>↳</color> "
                        + "<click:run_command:'/pnauth backup'><hover:show_text:' <color:#FFFFFF><bold>Create "
                        + "now</bold></color><newline><newline> <color:#C2CBD3>Back up the "
                        + "database</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Run</color>'><color:#FFC27A><underlined>Create "
                        + "now</underlined></color></hover></click></color>");
                RESTORED = Message.of(
                    "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Restored accounts <color:#69747E>↳</color> "
                        + "<color:#A7F3D0>{accounts}</color><color:#69747E> · already present {skipped} · bot data "
                        + "{data}</color></color>");
                INFO = Message.of(List.of(
                    "",
                    "  <color:#FFB347>▸</color> <color:#FFC27A>{file}</color>",
                    "    <color:#C2CBD3>{date} · {size} · accounts: {accounts} · bot data: {data}</color>",
                    "    <color:#69747E>Comment: {comment}</color>"));
                NOT_FOUND = Message.of(
                    "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Backup not found <color:#69747E>↳</color> "
                        + "<click:run_command:'/pnauth backup list'><hover:show_text:' <color:#FFFFFF><bold>list "
                        + "backups</bold></color><newline><newline> <color:#C2CBD3>Show all "
                        + "backups</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                        + "<color:#FFFFFF>Show</color>'><color:#FFC27A><underlined>list "
                        + "backups</underlined></color></hover></click></color>");
                ERROR = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Backup failed, see the console.</color>");
                DISABLED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Backups are unavailable on this platform.</color>");
            }

            public Message CREATED = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Копия готова <color:#69747E>↳</color> "
                    + "<color:#A7F3D0>{file}</color><color:#69747E> · {accounts} акк. · {size}</color></color>");
            public Message HEADER = Message.of(List.of(
                "",
                "  <gradient:#FFB347:#FF772A><bold>Резервные копии</bold></gradient>  <color:#69747E>{folder} · "
                    + "всего {count}</color>"));
            public Message ENTRY = Message.of(
                "  <color:#FFB347>▸</color> <click:suggest_command:'/pnauth backup restore "
                    + "{file}'><hover:show_text:' <color:#FFFFFF><bold>{file}</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Вернуть удалённые аккаунты из этой копии. Существующие не "
                    + "меняются.</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Вставить в "
                    + "чат</color>'><color:#FFC27A><underlined>{file}</underlined></color></hover></click>  "
                    + "<color:#69747E>{date} · {size}</color>");
            public Message EMPTY = Message.of(
                "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Копий пока нет. <color:#69747E>↳</color> "
                    + "<click:run_command:'/pnauth backup'><hover:show_text:' <color:#FFFFFF><bold>Сделать "
                    + "сейчас</bold></color><newline><newline> <color:#C2CBD3>Сделать копию "
                    + "базы</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Выполнить</color>'><color:#FFC27A><underlined>Сделать "
                    + "сейчас</underlined></color></hover></click></color>");
            public Message RESTORED = Message.of(
                "  <color:#9EFC65>✔</color>  <color:#EFFFF2>Восстановлено аккаунтов <color:#69747E>↳</color> "
                    + "<color:#A7F3D0>{accounts}</color><color:#69747E> · уже были {skipped} · данных ботов "
                    + "{data}</color></color>");
            public Message INFO = Message.of(List.of(
                "",
                "  <color:#FFB347>▸</color> <color:#FFC27A>{file}</color>",
                "    <color:#C2CBD3>{date} · {size} · аккаунтов: {accounts} · данных ботов: {data}</color>",
                "    <color:#69747E>Комментарий: {comment}</color>"));
            public Message NOT_FOUND = Message.of(
                "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Копия не найдена <color:#69747E>↳</color> "
                    + "<click:run_command:'/pnauth backup list'><hover:show_text:' <color:#FFFFFF><bold>список "
                    + "копий</bold></color><newline><newline> <color:#C2CBD3>Показать все "
                    + "копии</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                    + "<color:#FFFFFF>Показать</color>'><color:#FFC27A><underlined>список "
                    + "копий</underlined></color></hover></click></color>");
            public Message ERROR = Message.of(
                "  <color:#FF8A8A>✖</color>  <color:#FFEDED>Не удалось сделать копию, подробности в "
                    + "консоли.</color>");
            public Message DISABLED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Резервные копии недоступны на этой платформе.</color>");
        }
}
