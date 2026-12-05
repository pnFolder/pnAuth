package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/**
 * Файл {@code texts/login.yml}: экран входа: приветствие, подсказки, напоминания, title, окно входа, кик.
 * Русский — в полях, английский ставит english() в том же классе.
 */
public final class LoginTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        PROMPT.english();
        STEPS.english();
        WELCOME.english();
        RESULT.english();
        ACCESS.english();
        DIALOG.english();
        REMINDER.english();
        KICK.english();
        SCREEN.english();
        DISPLAY.english();
        AUTH.english();
        VIEW.english();
    }

    public Prompt PROMPT = new Prompt();
    public LoginStepTexts.Steps STEPS = new LoginStepTexts.Steps();
    public Welcome WELCOME = new Welcome();
    public Result RESULT = new Result();
    public LoginSectionTexts.Access ACCESS = new LoginSectionTexts.Access();
    public Dialog DIALOG = new Dialog();
    public Reminder REMINDER = new Reminder();
    public Kick KICK = new Kick();
    public LoginSectionTexts.Screen SCREEN = new LoginSectionTexts.Screen();
    public Display DISPLAY = new Display();
    public Auth AUTH = new Auth();
    public View VIEW = new View();

    public static final class Prompt {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            UNREGISTERED = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Account is not registered "
                    + "<color:#69747E>↳</color> <click:suggest_command:'/register '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Create an "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/register</underlined></color> "
                    + "<color:#69747E><password> <repeat></color></hover></click></color>"));
            UNAUTHENTICATED = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Enter your password "
                    + "<color:#69747E>↳</color> <click:suggest_command:'/login '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>Sign in to your "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                    + "<color:#69747E><password></color></hover></click></color>"));
            AUTHENTICATED = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>You are authenticated.</color>"));
            NOT_LOADED = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Your profile is still loading, try again "
                    + "in a moment.</color>"));
            HOW_CHAT_REGISTER = Message.of(List.of(
                "[message] <color:#FFB347>▶</color> <color:#FFFFFF>Just type the password in chat</color>"));
            HOW_CHAT_LOGIN = Message.of(List.of(
                "[message] <color:#FFB347>▶</color> <color:#FFFFFF>Just type the password in chat</color>"));
            HOW_COMMAND_REGISTER = Message.of(List.of(
                "[message] <click:suggest_command:'/register '><hover:show_text:'Click to "
                    + "insert'><color:#FFB347>▶</color> <color:#FFFFFF>Type</color> "
                    + "<color:#A7F3D0><underlined>/register</underlined></color></hover></click>"));
            HOW_COMMAND_LOGIN = Message.of(List.of(
                "[message] <click:suggest_command:'/login '><hover:show_text:'Click to "
                    + "insert'><color:#FFB347>▶</color> <color:#FFFFFF>Type</color> "
                    + "<color:#A7F3D0><underlined>/login</underlined></color></hover></click>"));
            REPEAT_PASSWORD = Message.of(List.of(
                "[message] <color:#FFB347>▶</color> <color:#FFFFFF>Type the same password again</color>"));
        }

        public Message UNREGISTERED = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Аккаунт не зарегистрирован "
                + "<color:#69747E>↳</color> <click:suggest_command:'/register '><hover:show_text:' "
                + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Создать "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/register</underlined></color> <color:#69747E><пароль> "
                + "<повтор></color></hover></click></color>"));
        public Message UNAUTHENTICATED = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Введите пароль <color:#69747E>↳</color> "
                + "<click:suggest_command:'/login '><hover:show_text:' "
                + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>Войти в "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                + "<color:#69747E><пароль></color></hover></click></color>"));
        public Message AUTHENTICATED = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Вы авторизованы.</color>"));
        public Message NOT_LOADED = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Профиль загружается, повторите через "
                + "секунду.</color>"));
        public Message HOW_CHAT_REGISTER = Message.of(List.of(
            "[message] <color:#FFB347>▶</color> <color:#FFFFFF>Напишите пароль прямо в чат</color>"));
        public Message HOW_CHAT_LOGIN = Message.of(List.of(
            "[message] <color:#FFB347>▶</color> <color:#FFFFFF>Напишите пароль прямо в чат</color>"));
        public Message HOW_COMMAND_REGISTER = Message.of(List.of(
            "[message] <click:suggest_command:'/register '><hover:show_text:'Нажмите, чтобы вставить в "
                + "чат'><color:#FFB347>▶</color> <color:#FFFFFF>Напишите</color> "
                + "<color:#A7F3D0><underlined>/register</underlined></color></hover></click>"));
        public Message HOW_COMMAND_LOGIN = Message.of(List.of(
            "[message] <click:suggest_command:'/login '><hover:show_text:'Нажмите, чтобы вставить в "
                + "чат'><color:#FFB347>▶</color> <color:#FFFFFF>Напишите</color> "
                + "<color:#A7F3D0><underlined>/login</underlined></color></hover></click>"));
        public Message REPEAT_PASSWORD = Message.of(List.of(
            "[message] <color:#FFB347>▶</color> <color:#FFFFFF>Напишите тот же пароль ещё раз</color>"));
    }

    public static final class Welcome {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            UNREGISTERED = Message.of(List.of(
                "[ghast] idle",
                "[message]  <color:#E8ECF2>Welcome, "
                    + "<gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Make up a password</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>{min} to {max} characters</color>",
                "[message]  <color:#69747E>Time left:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "[message] ",
                "[message]  {how}"));
            UNAUTHENTICATED = Message.of(List.of(
                "[ghast] idle",
                "[message]  <color:#E8ECF2>Welcome back, "
                    + "<gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Type your password</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>the one you registered with</color>",
                "[message]  <color:#69747E>Time left:</color> <color:#A7F3D0>{timeout_duration}</color>",
                "[message] ",
                "[message]  {how}"));
        }

        public Message UNREGISTERED = Message.of(List.of(
            "[ghast] idle",
            "[message]  <color:#E8ECF2>Добро пожаловать, "
                + "<gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Придумайте пароль</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>от {min} до {max} символов</color>",
            "[message]  <color:#69747E>Осталось:</color> <color:#A7F3D0>{timeout_duration}</color>",
            "[message] ",
            "[message]  {how}"));
        public Message UNAUTHENTICATED = Message.of(List.of(
            "[ghast] idle",
            "[message]  <color:#E8ECF2>С возвращением, "
                + "<gradient:#FF5F6D:#FFC371:#47E891:#4FACFE:#B26BFF>{player}</gradient></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Введите свой пароль</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>тот, что задали при регистрации</color>",
            "[message]  <color:#69747E>Осталось:</color> <color:#A7F3D0>{timeout_duration}</color>",
            "[message] ",
            "[message]  {how}"));
    }

    public static final class Result {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            DIALOG_PREFERENCE_UPDATED = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Login window preference updated.</color>"));
            DIALOG_PREFERENCE_DISABLED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Players cannot change the login window "
                    + "preference.</color>"));
        }

        public Message DIALOG_PREFERENCE_UPDATED = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Режим окна входа изменён.</color>"));
        public Message DIALOG_PREFERENCE_DISABLED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Игрокам нельзя менять режим окна "
                + "входа.</color>"));
    }

    public static final class Dialog {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            ERROR = Message.of(
                "  <color:#FF8A8A>✖</color>  <color:#FFEDED>{error}</color><color:#69747E>  window closed  "
                    + "</color><auth:open_dialog><hover:show_text:' <color:#FFC27A><bold>Login "
                    + "window</bold></color><newline><newline> <color:#C2CBD3>Bring it back</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Open</color>'><color:#FFC27A><underlined>Open "
                    + "again</underlined></color></hover></auth>");
            REGISTER.english();
            LOGIN.english();
        }

        public Message ERROR = Message.of(
            "  <color:#FF8A8A>✖</color>  <color:#FFEDED>{error}</color><color:#69747E>  окно закрыто  "
                + "</color><auth:open_dialog><hover:show_text:' <color:#FFC27A><bold>Окно "
                + "входа</bold></color><newline><newline> <color:#C2CBD3>Открыть его "
                + "снова</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Открыть</color>'><color:#FFC27A><underlined>Открыть "
                + "снова</underlined></color></hover></auth>");
        public DialogRegister REGISTER = new DialogRegister();
        public DialogLogin LOGIN = new DialogLogin();

        public static final class DialogRegister {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Registration</bold></gradient>");
                DESCRIPTION = Message.of("<color:#C2CBD3>Create a strong password to protect your account.</color>");
                PASSWORD = Message.of("<color:#C2CBD3>Password</color>");
                REPEAT = Message.of("<color:#C2CBD3>Repeat password</color>");
                BUTTON = Message.of("<gradient:#FFB347:#FF772A><bold>Register</bold></gradient>");
            }

            public Message TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Регистрация</bold></gradient>");
            public Message DESCRIPTION = Message.of("<color:#C2CBD3>Придумайте надёжный пароль для защиты аккаунта.</color>");
            public Message PASSWORD = Message.of("<color:#C2CBD3>Пароль</color>");
            public Message REPEAT = Message.of("<color:#C2CBD3>Повторите пароль</color>");
            public Message BUTTON = Message.of("<gradient:#FFB347:#FF772A><bold>Зарегистрироваться</bold></gradient>");
        }

        public static final class DialogLogin {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Login</bold></gradient>");
                DESCRIPTION = Message.of("<color:#C2CBD3>Enter your password to continue.</color>");
                PASSWORD = Message.of("<color:#C2CBD3>Password</color>");
                BUTTON = Message.of("<gradient:#FFB347:#FF772A><bold>Log in</bold></gradient>");
            }

            public Message TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Авторизация</bold></gradient>");
            public Message DESCRIPTION = Message.of("<color:#C2CBD3>Введите пароль, чтобы продолжить.</color>");
            public Message PASSWORD = Message.of("<color:#C2CBD3>Пароль</color>");
            public Message BUTTON = Message.of("<gradient:#FFB347:#FF772A><bold>Войти</bold></gradient>");
        }
    }

    public static final class Reminder {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            LOGIN = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Log in to keep playing "
                    + "<color:#69747E>↳</color> <click:suggest_command:'/login '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>Sign in to your "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                    + "<color:#69747E><password></color></hover></click></color>"));
            REGISTER = Message.of(List.of(
                "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Register to start playing "
                    + "<color:#69747E>↳</color> <click:suggest_command:'/register '><hover:show_text:' "
                    + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Create an "
                    + "account</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into "
                    + "chat</color>'><color:#FFC27A><underlined>/register</underlined></color> "
                    + "<color:#69747E><password> <repeat></color></hover></click></color>"));
            URGENT = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Hurry up</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Disconnecting soon</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>enter the password to stay</color>"));
        }

        public Message LOGIN = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Войдите, чтобы продолжить игру "
                + "<color:#69747E>↳</color> <click:suggest_command:'/login '><hover:show_text:' "
                + "<color:#FFC27A><bold>/login</bold></color><newline><newline> <color:#C2CBD3>Войти в "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FFC27A><underlined>/login</underlined></color> "
                + "<color:#69747E><пароль></color></hover></click></color>"));
        public Message REGISTER = Message.of(List.of(
            "[message]   <color:#FFB347>✦</color>  <color:#FFFFFF>Зарегистрируйтесь, чтобы начать игру "
                + "<color:#69747E>↳</color> <click:suggest_command:'/register '><hover:show_text:' "
                + "<color:#FFC27A><bold>/register</bold></color><newline><newline> <color:#C2CBD3>Создать "
                + "аккаунт</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в "
                + "чат</color>'><color:#FFC27A><underlined>/register</underlined></color> <color:#69747E><пароль> "
                + "<повтор></color></hover></click></color>"));
        public Message URGENT = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Поторопитесь</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Скоро отключение</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>введите пароль, чтобы остаться</color>"));
    }

    public static final class Kick {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            TIMEOUT = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Time is up</bold></gradient>",
                "",
                "<color:#FFFFFF>You did not authenticate in time.</color>",
                "",
                "",
                "<color:#69747E>Reconnect and try again</color>"));
            LOCKED = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Too many attempts</bold></gradient>",
                "",
                "<color:#FFFFFF>The password was entered wrong too many times.</color>",
                "",
                "",
                "<color:#69747E>Join again in <color:#A7F3D0>{duration}</color>.</color>"));
            FROZEN = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Account frozen</bold></gradient>",
                "",
                "<color:#FFFFFF>The account was frozen in <color:#A7F3D0>{service}</color>.</color>",
                "",
                "",
                "<color:#69747E>Unfreeze it in the bot.</color>"));
            DENIED = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Login denied</bold></gradient>",
                "",
                "<color:#FFFFFF>The login was denied in <color:#A7F3D0>{service}</color>.</color>",
                "",
                "",
                "<color:#69747E>If it was not you, change your password.</color>"));
            EXPIRED = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Not confirmed</bold></gradient>",
                "",
                "<color:#FFFFFF>The login was not confirmed in <color:#A7F3D0>{service}</color> in time.</color>",
                "",
                "",
                "<color:#69747E>Join again and press the button sooner.</color>"));
        }

        public Message TIMEOUT = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Время вышло</bold></gradient>",
            "",
            "<color:#FFFFFF>Вы не успели авторизоваться.</color>",
            "",
            "",
            "<color:#69747E>Перезайдите на сервер и попробуйте снова</color>"));
        public Message LOCKED = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Слишком много попыток</bold></gradient>",
            "",
            "<color:#FFFFFF>Пароль слишком много раз ввели неверно.</color>",
            "",
            "",
            "<color:#69747E>Зайдите снова через <color:#A7F3D0>{duration}</color>.</color>"));
        public Message FROZEN = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Аккаунт заморожен</bold></gradient>",
            "",
            "<color:#FFFFFF>Аккаунт заморозили в <color:#A7F3D0>{service}</color>.</color>",
            "",
            "",
            "<color:#69747E>Разморозить можно в боте.</color>"));
        public Message DENIED = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Вход отклонён</bold></gradient>",
            "",
            "<color:#FFFFFF>Вход отклонили в <color:#A7F3D0>{service}</color>.</color>",
            "",
            "",
            "<color:#69747E>Если это были не вы — смените пароль.</color>"));
        public Message EXPIRED = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Вход не подтверждён</bold></gradient>",
            "",
            "<color:#FFFFFF>Вход не подтвердили в <color:#A7F3D0>{service}</color> вовремя.</color>",
            "",
            "",
            "<color:#69747E>Зайдите снова и нажмите кнопку быстрее.</color>"));
    }

    public static final class Display {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            ACTIONBAR = Message.of("<gradient:#FFB347:#FF772A>Authenticate to continue</gradient>");
            BOSSBAR = Message.of("<color:#FFFFFF>{action}</color><color:#69747E> » </color><color:#A7F3D0>{seconds} sec</color>");
            BOSSBAR_REGISTER = Message.of("Registration");
            BOSSBAR_LOGIN = Message.of("Authentication");
        }

        public Message ACTIONBAR = Message.of("<gradient:#FFB347:#FF772A>Авторизуйтесь, чтобы продолжить</gradient>");
        public Message BOSSBAR = Message.of("<color:#FFFFFF>{action}</color><color:#69747E> » </color><color:#A7F3D0>{seconds} сек.</color>");
        public Message BOSSBAR_REGISTER = Message.of("Регистрация");
        public Message BOSSBAR_LOGIN = Message.of("Авторизация");
    }

    public static final class Auth {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            SUCCESS = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>You are logged in. "
                    + "<color:#A7F3D0>Welcome!</color></color>"));
            REGISTERED = Message.of(List.of(
                "[ghast] success",
                "[message]  <color:#9EFC65><bold>Account created, {player}</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Password</color>",
                "[message]  <color:#69747E>↳ </color><hover:show_text:' <color:#FFFFFF><bold>Your "
                    + "password</bold></color><newline><newline> <color:#69747E>↳ "
                    + "</color><color:#A7F3D0><bold>{password}</bold></color><newline><newline> <color:#FFB347>Do not "
                    + "show it on stream</color>'><color:#A7F3D0><underlined>hover to see</underlined></color></hover>",
                "[message] ",
                "[message] ",
                "[message] <click:suggest_command:'/changepassword '><hover:show_text:' "
                    + "<color:#FFFFFF><bold>Change password</bold></color><newline><newline> <color:#C2CBD3>Type the "
                    + "old and the new password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Change password</color></hover></click>"));
        }

        public Message SUCCESS = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Вы вошли в аккаунт. <color:#A7F3D0>Добро "
                + "пожаловать!</color></color>"));
        public Message REGISTERED = Message.of(List.of(
            "[ghast] success",
            "[message]  <color:#9EFC65><bold>Аккаунт создан, {player}</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Пароль</color>",
            "[message]  <color:#69747E>↳ </color><hover:show_text:' <color:#FFFFFF><bold>Ваш "
                + "пароль</bold></color><newline><newline> <color:#69747E>↳ "
                + "</color><color:#A7F3D0><bold>{password}</bold></color><newline><newline> <color:#FFB347>Не "
                + "показывайте на стриме</color>'><color:#A7F3D0><underlined>наведите, чтобы "
                + "увидеть</underlined></color></hover>",
            "[message] ",
            "[message] ",
            "[message] <click:suggest_command:'/changepassword '><hover:show_text:' "
                + "<color:#FFFFFF><bold>Сменить пароль</bold></color><newline><newline> <color:#C2CBD3>Впишите "
                + "старый и новый пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Сменить пароль</color></hover></click>"));
    }

    public static final class View {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            TO_COMPACT = Message.of(
                " <color:#69747E>Does not fit?</color> <click:run_command:'/pnauthmenu view'><hover:show_text:' "
                    + "<color:#FFFFFF><bold>Compact view</bold></color><newline><newline> <color:#C2CBD3>Text only, no "
                    + "picture</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Switch</color>'><color:#C2CBD3><underlined>Compact "
                    + "view</underlined></color></hover></click>");
            TO_FULL = Message.of(
                "<click:run_command:'/pnauthmenu view'><hover:show_text:' <color:#FFFFFF><bold>Full "
                    + "view</bold></color><newline><newline> <color:#C2CBD3>Card with the "
                    + "picture</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Switch</color>'><color:#C2CBD3><underlined>Full "
                    + "view</underlined></color></hover></click>");
            SAVED = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>View saved.</color>");
        }

        public Message TO_COMPACT = Message.of(
            " <color:#69747E>Не помещается?</color> <click:run_command:'/pnauthmenu view'><hover:show_text:' "
                + "<color:#FFFFFF><bold>Краткий вид</bold></color><newline><newline> <color:#C2CBD3>Только текст, "
                + "без картинки</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Переключить</color>'><color:#C2CBD3><underlined>Краткий "
                + "вид</underlined></color></hover></click>");
        public Message TO_FULL = Message.of(
            "<click:run_command:'/pnauthmenu view'><hover:show_text:' <color:#FFFFFF><bold>Полный "
                + "вид</bold></color><newline><newline> <color:#C2CBD3>Карточка с "
                + "картинкой</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Переключить</color>'><color:#C2CBD3><underlined>Полный "
                + "вид</underlined></color></hover></click>");
        public Message SAVED = Message.of("  <color:#9EFC65>✔</color>  <color:#EFFFF2>Вид сохранён.</color>");
    }
}
