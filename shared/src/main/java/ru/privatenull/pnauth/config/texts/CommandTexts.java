package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Файл {@code texts/commands.yml}: ответы команд, подсказки, /status. Русский — в полях, английский ставит english() в том же классе. */
public final class CommandTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        ONLY_PLAYER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>This command is available only to players.</color>");
        OPERATION_ERROR = Message.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFEDED>The authentication operation could not be "
                + "completed.</color>");
        NO_PERMISSION = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>You do not have permission.</color>");
        COMMAND_COOLDOWN = Message.of(
            "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Not so fast, try again in "
                + "<color:#A7F3D0>{duration}</color>.</color>");
        PLAYER_NOT_FOUND = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Player not found.</color>");
        HELP = Message.of(List.of(
            "", "  <gradient:#FFB347:#FF772A><bold>Account commands</bold></gradient>  <color:#69747E>click to "
                + "insert</color>",
            "  <color:#FFB347>▸</color> <click:suggest_command:'/register '><hover:show_text:' "
                + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>create an "
                + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                + "<color:#FFFFFF>Insert into "
                + "chat</color>'><color:#FFC27A><underlined>/register</underlined></color> "
                + "<color:#69747E><password> <repeat></color></hover></click>  <color:#C2CBD3>create an "
                + "account</color>",
            "  <color:#FFB347>▸</color> <click:suggest_command:'/login '><hover:show_text:' "
                + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>sign "
                + "in</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                + "into chat</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                + "<color:#69747E><password></color></hover></click>  <color:#C2CBD3>sign in</color>",
            "  <color:#FFB347>▸</color> <click:suggest_command:'/logout'><hover:show_text:' "
                + "<color:#FFC27A><bold>/logout</bold></color><newline><newline> <color:#C2CBD3>end the "
                + "session</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                + "<color:#FFFFFF>Insert into "
                + "chat</color>'><color:#FFC27A><underlined>/logout</underlined></color></hover></click>  "
                + "<color:#C2CBD3>end the session</color>",
            "  <color:#FFB347>▸</color> <click:suggest_command:'/changepassword '><hover:show_text:' "
                + "<color:#FFC27A><bold>/changepassword</bold></color><newline><newline> <color:#C2CBD3>change "
                + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                + "<color:#FFFFFF>Insert into "
                + "chat</color>'><color:#FFC27A><underlined>/changepassword</underlined></color> "
                + "<color:#69747E><old> <new></color></hover></click>  <color:#C2CBD3>change password</color>",
            "  <color:#FFB347>▸</color> <click:suggest_command:'/totp '><hover:show_text:' "
                + "<color:#FFC27A><bold>/totp</bold></color><newline><newline> <color:#C2CBD3>two-factor "
                + "protection</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/totp</underlined></color> "
                + "<color:#69747E><enable|verify|disable></color></hover></click>  <color:#C2CBD3>two-factor "
                + "protection</color>",
            "  <color:#FFB347>▸</color> <click:suggest_command:'/status'><hover:show_text:' "
                + "<color:#FFC27A><bold>/status</bold></color><newline><newline> <color:#C2CBD3>account "
                + "status</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                + "<color:#FFFFFF>Insert into "
                + "chat</color>'><color:#FFC27A><underlined>/status</underlined></color></hover></click>  "
                + "<color:#C2CBD3>account status</color>",
            "  <color:#69747E>↳</color> <color:#C2CBD3>Click a command to insert it into chat</color>"));
        USAGE.english();
        RESULT.english();
        SECURITY.english();
        STATUS.english();
        LOGOUT.english();
        UNREGISTER.english();
    }

    public Message ONLY_PLAYER = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Эта команда доступна только игрокам.</color>");
    public Message OPERATION_ERROR = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Не удалось выполнить операцию авторизации.</color>");
    public Message NO_PERMISSION = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Недостаточно прав.</color>");
    public Message COMMAND_COOLDOWN = Message.of(
        "  <color:#FFB347>⚠</color>  <color:#FFF4E3>Не так быстро, повторите через "
            + "<color:#A7F3D0>{duration}</color>.</color>");
    public Message PLAYER_NOT_FOUND = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Игрок не найден.</color>");
    public Message HELP = Message.of(List.of(
        "", "  <gradient:#FFB347:#FF772A><bold>Команды аккаунта</bold></gradient>  <color:#69747E>нажмите, "
            + "чтобы вставить</color>",
        "  <color:#FFB347>▸</color> <click:suggest_command:'/register '><hover:show_text:' "
            + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>создать "
            + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
            + "<color:#FFFFFF>Вставить в "
            + "чат</color>'><color:#FFC27A><underlined>/register</underlined></color> <color:#69747E><пароль> "
            + "<повтор></color></hover></click>  <color:#C2CBD3>создать аккаунт</color>",
        "  <color:#FFB347>▸</color> <click:suggest_command:'/login '><hover:show_text:' "
            + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>войти в "
            + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
            + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/login</underlined></color> "
            + "<color:#69747E><пароль></color></hover></click>  <color:#C2CBD3>войти в аккаунт</color>",
        "  <color:#FFB347>▸</color> <click:suggest_command:'/logout'><hover:show_text:' "
            + "<color:#FFC27A><bold>/logout</bold></color><newline><newline> <color:#C2CBD3>выйти из "
            + "сессии</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
            + "<color:#FFFFFF>Вставить в "
            + "чат</color>'><color:#FFC27A><underlined>/logout</underlined></color></hover></click>  "
            + "<color:#C2CBD3>выйти из сессии</color>",
        "  <color:#FFB347>▸</color> <click:suggest_command:'/changepassword '><hover:show_text:' "
            + "<color:#FFC27A><bold>/changepassword</bold></color><newline><newline> <color:#C2CBD3>сменить "
            + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
            + "<color:#FFFFFF>Вставить в "
            + "чат</color>'><color:#FFC27A><underlined>/changepassword</underlined></color> "
            + "<color:#69747E><старый> <новый></color></hover></click>  <color:#C2CBD3>сменить пароль</color>",
        "  <color:#FFB347>▸</color> <click:suggest_command:'/totp '><hover:show_text:' "
            + "<color:#FFC27A><bold>/totp</bold></color><newline><newline> <color:#C2CBD3>двухфакторная "
            + "защита</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
            + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/totp</underlined></color> "
            + "<color:#69747E><enable|verify|disable></color></hover></click>  <color:#C2CBD3>двухфакторная "
            + "защита</color>",
        "  <color:#FFB347>▸</color> <click:suggest_command:'/status'><hover:show_text:' "
            + "<color:#FFC27A><bold>/status</bold></color><newline><newline> <color:#C2CBD3>статус "
            + "аккаунта</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
            + "<color:#FFFFFF>Вставить в "
            + "чат</color>'><color:#FFC27A><underlined>/status</underlined></color></hover></click>  "
            + "<color:#C2CBD3>статус аккаунта</color>",
        "  <color:#69747E>↳</color> <color:#C2CBD3>Нажмите на команду, чтобы вставить её в чат</color>"));
    public Usage USAGE = new Usage();
    public Result RESULT = new Result();
    public CommandSectionTexts.Security SECURITY = new CommandSectionTexts.Security();
    public Status STATUS = new Status();
    public Logout LOGOUT = new Logout();
    public Unregister UNREGISTER = new Unregister();

    public static final class Usage {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            REGISTER = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/register '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Create an "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/register</underlined></color> "
                    + "<color:#69747E><password> <repeat></color></hover></click></color>"));
            REGISTER_SINGLE = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/register '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Create an "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/register</underlined></color> "
                    + "<color:#69747E><password></color></hover></click></color>"));
            LOGIN = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/login '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>Sign in to your "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                    + "<color:#69747E><password></color></hover></click></color>"));
            LOGOUT = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/logout'><hover:show_text:' "
                    + "<color:#FFC27A><bold>/logout</bold></color><newline><newline> <color:#C2CBD3>End the current "
                    + "session</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/logout</underlined></color></hover></click></color>"));
            CHANGEPASSWORD = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/changepassword '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/changepassword</bold></color><newline><newline> <color:#C2CBD3>Change "
                    + "your password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/changepassword</underlined></color> "
                    + "<color:#69747E><old> <new></color></hover></click></color>"));
            STATUS = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/status'><hover:show_text:' "
                    + "<color:#FFC27A><bold>/status</bold></color><newline><newline> <color:#C2CBD3>Show account "
                    + "status</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/status</underlined></color></hover></click></color>"));
            TOTP = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/totp '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/totp</bold></color><newline><newline> <color:#C2CBD3>Two-factor "
                    + "protection</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/totp</underlined></color> "
                    + "<color:#69747E>enable <password> | verify <code> | disable <password> "
                    + "<code></color></hover></click></color>"));
            UNREGISTER = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/unregister '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/unregister</bold></color><newline><newline> <color:#C2CBD3>Delete your "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/unregister</underlined></color> "
                    + "<color:#69747E><password></color></hover></click></color>"));
            PREMIUM = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/premium'><hover:show_text:' "
                    + "<color:#FFC27A><bold>/premium</bold></color><newline><newline> <color:#C2CBD3>Toggle premium "
                    + "login</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                    + "into chat</color>'><color:#FFC27A><underlined>/premium</underlined></color></hover></click></col"
                    + "or>"));
            UI = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Usage:</color> "
                    + "<click:suggest_command:'/auth ui '><hover:show_text:' <color:#FFC27A><bold>/auth "
                    + "ui</bold></color><newline><newline> <color:#C2CBD3>Login window mode</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/auth ui</underlined></color> "
                    + "<color:#69747E><auto|on|off></color></hover></click></color>"));
        }

        public Message REGISTER = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/register '><hover:show_text:' "
                + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Создать "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/register</underlined></color> <color:#69747E><пароль> "
                + "<повтор></color></hover></click></color>"));
        public Message REGISTER_SINGLE = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/register '><hover:show_text:' "
                + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Создать "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/register</underlined></color> "
                + "<color:#69747E><пароль></color></hover></click></color>"));
        public Message LOGIN = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/login '><hover:show_text:' "
                + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>Войти в "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                + "<color:#69747E><пароль></color></hover></click></color>"));
        public Message LOGOUT = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/logout'><hover:show_text:' "
                + "<color:#FFC27A><bold>/logout</bold></color><newline><newline> <color:#C2CBD3>Выйти из текущей "
                + "сессии</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/logout</underlined></color></hover></click></color>"));
        public Message CHANGEPASSWORD = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/changepassword '><hover:show_text:' "
                + "<color:#FFC27A><bold>/changepassword</bold></color><newline><newline> <color:#C2CBD3>Сменить "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/changepassword</underlined></color> "
                + "<color:#69747E><старый> <новый></color></hover></click></color>"));
        public Message STATUS = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/status'><hover:show_text:' "
                + "<color:#FFC27A><bold>/status</bold></color><newline><newline> <color:#C2CBD3>Показать статус "
                + "аккаунта</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/status</underlined></color></hover></click></color>"));
        public Message TOTP = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/totp '><hover:show_text:' "
                + "<color:#FFC27A><bold>/totp</bold></color><newline><newline> <color:#C2CBD3>Двухфакторная "
                + "защита</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/totp</underlined></color> "
                + "<color:#69747E>enable <пароль> | verify <код> | disable <пароль> "
                + "<код></color></hover></click></color>"));
        public Message UNREGISTER = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/unregister '><hover:show_text:' "
                + "<color:#FFC27A><bold>/unregister</bold></color><newline><newline> <color:#C2CBD3>Удалить свой "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/unregister</underlined></color> "
                + "<color:#69747E><пароль></color></hover></click></color>"));
        public Message PREMIUM = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/premium'><hover:show_text:' "
                + "<color:#FFC27A><bold>/premium</bold></color><newline><newline> <color:#C2CBD3>Вход по "
                + "лицензии</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/premium</underlined></color></hover></click></color>"));
        public Message UI = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Использование:</color> "
                + "<click:suggest_command:'/auth ui '><hover:show_text:' <color:#FFC27A><bold>/auth "
                + "ui</bold></color><newline><newline> <color:#C2CBD3>Режим окна входа</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/auth ui</underlined></color> "
                + "<color:#69747E><auto|on|off></color></hover></click></color>"));
    }

    public static final class Result {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            SUCCESS = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Done.</color>"));
            ALREADY_REGISTERED = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>This account is already registered.</color>"));
            NOT_REGISTERED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The account is not registered.</color>"));
            ALREADY_AUTHENTICATED = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>You are already authenticated.</color>"));
            NOT_AUTHENTICATED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Log in first.</color>"));
            NOT_JOINED = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Your profile is not loaded yet, try again "
                    + "in a moment.</color>"));
            CHECKING = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Still checking, one moment.</color>"));
            OPERATION_DENIED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>This operation was denied by a security "
                    + "policy.</color>"));
        }

        public Message SUCCESS = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Готово.</color>"));
        public Message ALREADY_REGISTERED = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Этот аккаунт уже зарегистрирован.</color>"));
        public Message NOT_REGISTERED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Аккаунт не зарегистрирован.</color>"));
        public Message ALREADY_AUTHENTICATED = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Вы уже авторизованы.</color>"));
        public Message NOT_AUTHENTICATED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Сначала войдите в аккаунт.</color>"));
        public Message NOT_JOINED = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Профиль ещё не загружен, повторите через "
                + "секунду.</color>"));
        public Message CHECKING = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Ещё проверяем, секунду.</color>"));
        public Message OPERATION_DENIED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Операция запрещена политикой "
                + "безопасности.</color>"));
    }

    public static final class Status {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            AUTHENTICATED = Message.of(List.of(
                "[message]   <color:#9EFC65>✦</color>  <color:#FFFFFF><color:#C2CBD3>Status</color> "
                    + "<color:#69747E>↳</color> <color:#9EFC65><bold>✔ authenticated</bold></color></color>"));
            UNAUTHENTICATED = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Status</color> "
                    + "<color:#69747E>↳</color> <color:#FFB347><bold>login required</bold></color></color>"));
            UNREGISTERED = Message.of(List.of(
                "[message]   <color:#FFC27A>✦</color>  <color:#FFFFFF><color:#C2CBD3>Status</color> "
                    + "<color:#69747E>↳</color> <color:#FFC27A><bold>registration required</bold></color></color>"));
            NOT_LOADED = Message.of(List.of(
                "[message]   <color:#C2CBD3>✦</color>  <color:#FFFFFF><color:#C2CBD3>Status</color> "
                    + "<color:#69747E>↳</color> <color:#C2CBD3><bold>profile is loading</bold></color></color>"));
        }

        public Message AUTHENTICATED = Message.of(List.of(
            "[message]   <color:#9EFC65>✦</color>  <color:#FFFFFF><color:#C2CBD3>Статус</color> "
                + "<color:#69747E>↳</color> <color:#9EFC65><bold>✔ авторизован</bold></color></color>"));
        public Message UNAUTHENTICATED = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF><color:#C2CBD3>Статус</color> "
                + "<color:#69747E>↳</color> <color:#FFB347><bold>нужно войти</bold></color></color>"));
        public Message UNREGISTERED = Message.of(List.of(
            "[message]   <color:#FFC27A>✦</color>  <color:#FFFFFF><color:#C2CBD3>Статус</color> "
                + "<color:#69747E>↳</color> <color:#FFC27A><bold>нужна регистрация</bold></color></color>"));
        public Message NOT_LOADED = Message.of(List.of(
            "[message]   <color:#C2CBD3>✦</color>  <color:#FFFFFF><color:#C2CBD3>Статус</color> "
                + "<color:#69747E>↳</color> <color:#C2CBD3><bold>профиль загружается</bold></color></color>"));
    }

    public static final class Logout {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            DISCONNECT = Message.of(List.of(
                "<gradient:#FFB347:#FF772A><bold>You have logged out</bold></gradient>",
                "",
                "<color:#FFFFFF>See you soon!</color>",
                "",
                "",
                "<color:#69747E>Reconnect whenever you want to play again</color>"));
        }

        public Message DISCONNECT = Message.of(List.of(
            "<gradient:#FFB347:#FF772A><bold>Вы вышли из аккаунта</bold></gradient>",
            "",
            "<color:#FFFFFF>До скорой встречи!</color>",
            "",
            "",
            "<color:#69747E>Подключитесь снова, чтобы продолжить игру</color>"));
    }

    public static final class Unregister {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            DISCONNECT = Message.of(List.of(
                "<gradient:#FFB347:#FF772A><bold>Account deleted</bold></gradient>",
                "",
                "<color:#FFFFFF>Your account data has been removed.</color>",
                "",
                "",
                "<color:#69747E>You can register again on your next join</color>"));
        }

        public Message DISCONNECT = Message.of(List.of(
            "<gradient:#FFB347:#FF772A><bold>Аккаунт удалён</bold></gradient>",
            "",
            "<color:#FFFFFF>Данные вашего профиля удалены.</color>",
            "",
            "",
            "<color:#69747E>При следующем входе можно зарегистрироваться заново</color>"));
    }
}
