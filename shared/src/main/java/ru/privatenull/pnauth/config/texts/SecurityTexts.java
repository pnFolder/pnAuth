package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/**
 * Файл {@code texts/security.yml}: пароль, неверные попытки, ник, аккаунты на один IP.
 * Русский — в полях, английский ставит english() в том же классе.
 */
public final class SecurityTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        RESULT.english();
        ACCESS.english();
        AUTH.english();
    }

    public Result RESULT = new Result();
    public Access ACCESS = new Access();
    public Auth AUTH = new Auth();

    public static final class Result {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            USERNAME_TAKEN = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>This username is already taken.</color>"));
            INVALID_USERNAME = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The username is invalid.</color>"));
            INVALID_PASSWORD = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Invalid password.</color>"));
            PASSWORDS_DO_NOT_MATCH = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Passwords do not match.</color>"));
            INVALID_PASSWORD_FORMAT = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The password length is invalid.</color>"));
            PASSWORD_CONTAINS_USERNAME = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The password must not contain your "
                    + "name.</color>"));
            PASSWORD_TOO_COMMON = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The password is too simple, choose a "
                    + "harder one.</color>"));
            PASSWORD_LEAKED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>This password is in public breach lists, "
                    + "choose another one.</color>"));
            PASSWORD_ONLY_DIGITS = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The password can't be digits only, add "
                    + "letters.</color>"));
            PASSWORD_NEEDS_DIGITS = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The password needs more digits.</color>"));
            PASSWORD_NEEDS_LETTERS = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The password needs more letters.</color>"));
            TOO_MANY_ATTEMPTS = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Too many login attempts.</color>"));
            LOCKED_OUT = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Login is temporarily locked. Try again "
                    + "later.</color>"));
        }

        public Message USERNAME_TAKEN = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Это имя уже занято.</color>"));
        public Message INVALID_USERNAME = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Недопустимое имя игрока.</color>"));
        public Message INVALID_PASSWORD = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Неверный пароль.</color>"));
        public Message PASSWORDS_DO_NOT_MATCH = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Пароли не совпадают.</color>"));
        public Message INVALID_PASSWORD_FORMAT = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Недопустимая длина пароля.</color>"));
        public Message PASSWORD_CONTAINS_USERNAME = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>В пароле не должно быть ника.</color>"));
        public Message PASSWORD_TOO_COMMON = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Пароль слишком простой, придумайте "
                + "сложнее.</color>"));
        public Message PASSWORD_LEAKED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Этот пароль есть в базах утечек, выберите "
                + "другой.</color>"));
        public Message PASSWORD_ONLY_DIGITS = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Пароль не может быть только из цифр, "
                + "добавьте буквы.</color>"));
        public Message PASSWORD_NEEDS_DIGITS = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>В пароле мало цифр, добавьте ещё.</color>"));
        public Message PASSWORD_NEEDS_LETTERS = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>В пароле мало букв, добавьте ещё.</color>"));
        public Message TOO_MANY_ATTEMPTS = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Слишком много попыток входа.</color>"));
        public Message LOCKED_OUT = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Вход временно заблокирован. Попробуйте "
                + "позже.</color>"));
    }

    public static final class Access {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            IP_ONLINE_LIMIT = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Connection limit</bold></gradient>",
                "",
                "<color:#FFFFFF>Too many accounts are already online from this IP.</color>",
                "",
                "",
                "<color:#69747E>Disconnect another session before joining</color>"));
            IP_REGISTERED_LIMIT = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Registration limit</bold></gradient>",
                "",
                "<color:#FFFFFF>Too many accounts are registered from this IP.</color>",
                "",
                "",
                "<color:#69747E>Contact support if you share this network</color>"));
            IP_REGISTERED_LIMIT_ACCOUNTS = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Registration limit</bold></gradient>",
                "",
                "<color:#FFFFFF>Accounts already registered from this IP: "
                    + "<color:#A7F3D0>{accounts}</color></color>",
                "",
                "",
                "<color:#69747E>Join with one of them or contact support</color>"));
            BANNED = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Connection blocked</bold></gradient>",
                "",
                "<color:#FFFFFF>This connection is temporarily blocked.</color>",
                "",
                "",
                "<color:#69747E>Too many failed attempts, try again later</color>"));
            REJOIN_DELAY = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Too fast</bold></gradient>",
                "",
                "<color:#FFFFFF>You just left the server.</color>",
                "",
                "",
                "<color:#69747E>Join again in <color:#A7F3D0>{duration}</color></color>"));
            INVALID_NAME = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Invalid nickname</bold></gradient>",
                "",
                "<color:#FFFFFF>You are joining as <color:#A7F3D0>{name}</color>.</color>",
                "",
                "",
                "<color:#69747E>Use 3–16 characters: Latin letters, digits and _.</color>"));
            WRONG_NAME_CASE = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Check the nickname</bold></gradient>",
                "",
                "<color:#FFFFFF>You are joining as <color:#A7F3D0>{name}</color>.</color>",
                "",
                "",
                "<color:#69747E>Your account is <color:#A7F3D0>{correct_name}</color>, join with exactly this "
                    + "nickname.</color>"));
        }

        public Message IP_ONLINE_LIMIT = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Лимит подключений</bold></gradient>",
            "",
            "<color:#FFFFFF>С этого IP уже играет слишком много аккаунтов.</color>",
            "",
            "",
            "<color:#69747E>Отключите одну из активных сессий</color>"));
        public Message IP_REGISTERED_LIMIT = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Лимит регистраций</bold></gradient>",
            "",
            "<color:#FFFFFF>С этого IP зарегистрировано слишком много аккаунтов.</color>",
            "",
            "",
            "<color:#69747E>Если у вас общая сеть, напишите в поддержку</color>"));
        public Message IP_REGISTERED_LIMIT_ACCOUNTS = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Лимит регистраций</bold></gradient>",
            "",
            "<color:#FFFFFF>С этого IP уже зарегистрированы: <color:#A7F3D0>{accounts}</color></color>",
            "",
            "",
            "<color:#69747E>Зайдите под одним из них или напишите в поддержку</color>"));
        public Message BANNED = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Подключение заблокировано</bold></gradient>",
            "",
            "<color:#FFFFFF>Это подключение временно заблокировано.</color>",
            "",
            "",
            "<color:#69747E>Слишком много неудачных попыток, попробуйте позже</color>"));
        public Message REJOIN_DELAY = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Слишком быстро</bold></gradient>",
            "",
            "<color:#FFFFFF>Вы только что вышли с сервера.</color>",
            "",
            "",
            "<color:#69747E>Зайдите снова через <color:#A7F3D0>{duration}</color>.</color>"));
        public Message INVALID_NAME = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Неподходящий ник</bold></gradient>",
            "",
            "<color:#FFFFFF>Вы входите с ником <color:#A7F3D0>{name}</color>.</color>",
            "",
            "",
            "<color:#69747E>Нужно 3–16 символов: латинские буквы, цифры и _.</color>"));
        public Message WRONG_NAME_CASE = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Проверьте ник</bold></gradient>",
            "",
            "<color:#FFFFFF>Вы входите с ником <color:#A7F3D0>{name}</color>.</color>",
            "",
            "",
            "<color:#69747E>Ваш аккаунт <color:#A7F3D0>{correct_name}</color>, заходите именно с таким "
                + "ником.</color>"));
    }

    public static final class Auth {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            WRONG_PASSWORD = Message.of(List.of(
                "[ghast] error",
                "[message]  <color:#FF8A8A><bold>Wrong password</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Check</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>layout and Caps Lock</color>",
                "[message] ",
                "[message] ",
                "[message] <click:suggest_command:'/login '><hover:show_text:' <color:#FFFFFF><bold>Try "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Type your "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Try again</color></hover></click>"));
            PASSWORDS_MISMATCH = Message.of(List.of(
                "[ghast] error",
                "[message]  <color:#FF8A8A><bold>Passwords differ</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>What to do</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>type the same password twice</color>",
                "[message] ",
                "[message] ",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Type the password "
                    + "twice</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                    + "into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Type "
                    + "again</color></hover></click>"));
            PASSWORD_NAME = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Name in the password</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Why not</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>every player sees the name</color>",
                "[message]  <color:#C2CBD3>Tip</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>two words and digits</color>",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Choose another "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Type again</color></hover></click>"));
            PASSWORD_COMMON = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Password is too simple</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Why not</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>such passwords are guessed first</color>",
                "[message]  <color:#C2CBD3>Tip</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>two words and digits</color>",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Choose another "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Type again</color></hover></click>"));
            PASSWORD_LEAKED = Message.of(List.of(
                "[ghast] error",
                "[message]  <color:#FF8A8A><bold>Password has leaked</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Where</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>in public breach lists</color>",
                "[message]  <color:#C2CBD3>Tip</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>change it on other sites too</color>",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Choose another "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Type again</color></hover></click>"));
            PASSWORD_LEAKED_LOGIN = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Your password has leaked</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Where</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>in public breach lists</color>",
                "[message]  <color:#C2CBD3>What to do</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>/changepassword old new</color>"));
            PASSWORD_ONLY_DIGITS = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Digits only</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Why not</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>digit passwords are guessed fast</color>",
                "[message]  <color:#C2CBD3>Tip</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>add a word</color>",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Choose another "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Type again</color></hover></click>"));
            PASSWORD_NEEDS_DIGITS = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Add digits</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Digits needed</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>at least {digits}</color>",
                "[message]  <color:#C2CBD3>Tip</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>a word and a year</color>",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Choose another "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Type again</color></hover></click>"));
            PASSWORD_NEEDS_LETTERS = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Add letters</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Letters needed</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>at least {letters}</color>",
                "[message]  <color:#C2CBD3>Tip</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>a word and digits</color>",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Choose another "
                    + "password</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Insert into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  "
                    + "<color:#FFFFFF>Type again</color></hover></click>"));
            PASSWORD_FORMAT = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Wrong password length</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Needed</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>{min} to {max} characters</color>",
                "[message] ",
                "[message] ",
                "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Type "
                    + "again</bold></color><newline><newline> <color:#C2CBD3>Type the password "
                    + "twice</color><newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert "
                    + "into chat</color>'> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Type "
                    + "again</color></hover></click>"));
            LOCKED = Message.of(List.of(
                "[ghast] urgent",
                "[message]  <color:#FFB347><bold>Too many attempts</bold></color>",
                "[message] ",
                "[message]  <color:#C2CBD3>Login is closed</color>",
                "[message]  <color:#69747E>↳ </color><color:#A7F3D0>wait and join again</color>"));
        }

        public Message WRONG_PASSWORD = Message.of(List.of(
            "[ghast] error",
            "[message]  <color:#FF8A8A><bold>Неверный пароль</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Проверьте</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>раскладку и Caps Lock</color>",
            "[message] ",
            "[message] ",
            "[message] <click:suggest_command:'/login '><hover:show_text:' <color:#FFFFFF><bold>Попробовать "
                + "снова</bold></color><newline><newline> <color:#C2CBD3>Впишите свой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Попробовать снова</color></hover></click>"));
        public Message PASSWORDS_MISMATCH = Message.of(List.of(
            "[ghast] error",
            "[message]  <color:#FF8A8A><bold>Пароли не совпали</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Что сделать</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>ввести один пароль два раза</color>",
            "[message] ",
            "[message] ",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Впишите пароль два "
                + "раза</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_NAME = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Ник в пароле</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Почему нельзя</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>ник видят все игроки</color>",
            "[message]  <color:#C2CBD3>Совет</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>пара слов и цифры</color>",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Придумайте другой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_COMMON = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Слишком простой пароль</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Почему нельзя</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>такие подбирают первыми</color>",
            "[message]  <color:#C2CBD3>Совет</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>пара слов и цифры</color>",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Придумайте другой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_LEAKED = Message.of(List.of(
            "[ghast] error",
            "[message]  <color:#FF8A8A><bold>Пароль уже утёк</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Где</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>в открытых базах утечек</color>",
            "[message]  <color:#C2CBD3>Совет</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>смените его и на других сайтах</color>",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Придумайте другой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_LEAKED_LOGIN = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Ваш пароль утёк</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Где</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>в открытых базах утечек</color>",
            "[message]  <color:#C2CBD3>Что сделать</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>/changepassword старый новый</color>"));
        public Message PASSWORD_ONLY_DIGITS = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Только цифры</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Почему нельзя</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>цифровые пароли подбирают быстро</color>",
            "[message]  <color:#C2CBD3>Совет</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>добавьте слово</color>",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Придумайте другой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_NEEDS_DIGITS = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Добавьте цифры</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Нужно цифр</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>хотя бы {digits}</color>",
            "[message]  <color:#C2CBD3>Совет</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>слово и год</color>",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Придумайте другой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_NEEDS_LETTERS = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Добавьте буквы</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Нужно букв</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>хотя бы {letters}</color>",
            "[message]  <color:#C2CBD3>Совет</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>слово и цифры</color>",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Придумайте другой "
                + "пароль</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message PASSWORD_FORMAT = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Не та длина пароля</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Нужно</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>от {min} до {max} символов</color>",
            "[message] ",
            "[message] ",
            "[message] <click:suggest_command:'/register '><hover:show_text:' <color:#FFFFFF><bold>Ввести "
                + "заново</bold></color><newline><newline> <color:#C2CBD3>Впишите пароль два "
                + "раза</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Ввести заново</color></hover></click>"));
        public Message LOCKED = Message.of(List.of(
            "[ghast] urgent",
            "[message]  <color:#FFB347><bold>Слишком много попыток</bold></color>",
            "[message] ",
            "[message]  <color:#C2CBD3>Вход закрыт</color>",
            "[message]  <color:#69747E>↳ </color><color:#A7F3D0>подождите и зайдите снова</color>"));
    }
}
