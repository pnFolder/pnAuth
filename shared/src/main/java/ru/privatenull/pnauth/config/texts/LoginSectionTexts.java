package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Часть разделов {@link LoginTexts}. */
public final class LoginSectionTexts {
    public static final class Access {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            BLOCKED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Authenticate first.</color>");
            AUTH_SERVER_MISSING = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Authentication unavailable</bold></gradient>",
                "",
                "<color:#FFFFFF>Authentication server not found: <color:#A7F3D0>{server}</color></color>",
                "",
                "",
                "<color:#69747E>Please contact a server administrator</color>"));
            DATABASE = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Database error</bold></gradient>",
                "",
                "<color:#FFFFFF>The database could not verify this connection.</color>",
                "",
                "",
                "<color:#69747E>Try reconnecting in a moment</color>"));
            ALREADY_ONLINE = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Already playing</bold></gradient>",
                "",
                "<color:#FFFFFF>This account is online through another proxy of the network.</color>",
                "",
                "",
                "<color:#69747E>Just left? Wait half a minute and join again. Not you? Change your "
                    + "password.</color>"));
            BACKEND_MISSING = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Server unavailable</bold></gradient>",
                "",
                "<color:#FFFFFF>The game server is not responding right now.</color>",
                "",
                "",
                "<color:#69747E>Try again in a few moments</color>"));
            BACKEND_OLD_CLIENT = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Update your game</bold></gradient>",
                "",
                "<color:#FFFFFF>The server runs <color:#A7F3D0>{server}</color>, you have "
                    + "<color:#A7F3D0>{client}</color>.</color>",
                "",
                "",
                "<color:#69747E>Pick a newer version in your launcher</color>"));
            BACKEND_NEW_CLIENT = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Your version is too new</bold></gradient>",
                "",
                "<color:#FFFFFF>The server runs <color:#A7F3D0>{server}</color>, you have "
                    + "<color:#A7F3D0>{client}</color>.</color>",
                "",
                "",
                "<color:#69747E>Pick an older version in your launcher</color>"));
            BACKEND_FULL = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Server is full</bold></gradient>",
                "",
                "<color:#FFFFFF><color:#A7F3D0>{online}</color> of <color:#A7F3D0>{max}</color> players.</color>",
                "",
                "",
                "<color:#69747E>Try again in a little while</color>"));
            BACKEND_REFUSED = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>The server refused you</bold></gradient>",
                "",
                "<color:#FFFFFF><color:#A7F3D0>{reason}</color></color>",
                "",
                "",
                "<color:#69747E>If this is a mistake, contact the staff</color>"));
            LOCKED = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Login locked</bold></gradient>",
                "",
                "<color:#FFFFFF>The password was entered wrong too many times.</color>",
                "",
                "",
                "<color:#69747E>Join again in <color:#A7F3D0>{duration}</color>.</color>"));
            FROZEN = Message.of(List.of(
                "<gradient:#FF8A8A:#EB4646><bold>Account frozen</bold></gradient>",
                "",
                "<color:#FFFFFF>The owner froze this account in a messenger.</color>",
                "",
                "",
                "<color:#69747E>Unfreeze it in the bot or ask the staff.</color>"));
        }

        public Message BLOCKED = Message.of("  <color:#FF8A8A>✖</color>  <color:#FFEDED>Сначала авторизуйтесь.</color>");
        public Message AUTH_SERVER_MISSING = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Авторизация недоступна</bold></gradient>",
            "",
            "<color:#FFFFFF>Сервер авторизации не найден: <color:#A7F3D0>{server}</color></color>",
            "",
            "",
            "<color:#69747E>Обратитесь к администратору сервера</color>"));
        public Message DATABASE = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Ошибка базы данных</bold></gradient>",
            "",
            "<color:#FFFFFF>Не удалось проверить подключение.</color>",
            "",
            "",
            "<color:#69747E>Повторите вход через несколько секунд</color>"));
        public Message ALREADY_ONLINE = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Аккаунт уже в игре</bold></gradient>",
            "",
            "<color:#FFFFFF>С этим ником сейчас играют через другой прокси сети.</color>",
            "",
            "",
            "<color:#69747E>Только что вышли — подождите полминуты и зайдите снова. Это не вы — смените "
                + "пароль.</color>"));
        public Message BACKEND_MISSING = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Сервер недоступен</bold></gradient>",
            "",
            "<color:#FFFFFF>Игровой сервер сейчас не отвечает.</color>",
            "",
            "",
            "<color:#69747E>Попробуйте подключиться чуть позже</color>"));
        public Message BACKEND_OLD_CLIENT = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Обновите игру</bold></gradient>",
            "",
            "<color:#FFFFFF>На сервере <color:#A7F3D0>{server}</color>, а у вас "
                + "<color:#A7F3D0>{client}</color>.</color>",
            "",
            "",
            "<color:#69747E>Выберите версию новее в лаунчере</color>"));
        public Message BACKEND_NEW_CLIENT = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Слишком новая версия</bold></gradient>",
            "",
            "<color:#FFFFFF>На сервере <color:#A7F3D0>{server}</color>, а у вас "
                + "<color:#A7F3D0>{client}</color>.</color>",
            "",
            "",
            "<color:#69747E>Выберите версию старее в лаунчере</color>"));
        public Message BACKEND_FULL = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Сервер заполнен</bold></gradient>",
            "",
            "<color:#FFFFFF>Игроков <color:#A7F3D0>{online}</color> из <color:#A7F3D0>{max}</color>.</color>",
            "",
            "",
            "<color:#69747E>Попробуйте зайти чуть позже</color>"));
        public Message BACKEND_REFUSED = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Сервер не пустил</bold></gradient>",
            "",
            "<color:#FFFFFF><color:#A7F3D0>{reason}</color></color>",
            "",
            "",
            "<color:#69747E>Если это ошибка, напишите администрации</color>"));
        public Message LOCKED = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Вход заблокирован</bold></gradient>",
            "",
            "<color:#FFFFFF>Пароль слишком много раз ввели неверно.</color>",
            "",
            "",
            "<color:#69747E>Зайдите снова через <color:#A7F3D0>{duration}</color>.</color>"));
        public Message FROZEN = Message.of(List.of(
            "<gradient:#FF8A8A:#EB4646><bold>Аккаунт заморожен</bold></gradient>",
            "",
            "<color:#FFFFFF>Владелец заморозил этот аккаунт в мессенджере.</color>",
            "",
            "",
            "<color:#69747E>Разморозьте его в боте или напишите администрации.</color>"));
    }

    public static final class Screen {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            PROCESSING.english();
            PROCESSING_CODE.english();
            LOGIN_SUCCESS.english();
            REGISTER_SUCCESS.english();
            OFFER.english();
            ERROR.english();
            WAITING.english();
        }

        public ScreenProcessing PROCESSING = new ScreenProcessing();
        public ScreenProcessingCode PROCESSING_CODE = new ScreenProcessingCode();
        public ScreenLoginSuccess LOGIN_SUCCESS = new ScreenLoginSuccess();
        public ScreenRegisterSuccess REGISTER_SUCCESS = new ScreenRegisterSuccess();
        public ScreenOffer OFFER = new ScreenOffer();
        public ScreenError ERROR = new ScreenError();
        public ScreenWaiting WAITING = new ScreenWaiting();

        public static final class ScreenProcessing {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SPEED = Message.of(2);
                TITLE = Message.of(List.of(
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-1.0><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.8><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.6><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.4><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.2><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.0><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.2><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.4><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.6><bold>Checking the password</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.8><bold>Checking the password</bold></gradient>"));
                SUBTITLE_SPEED = Message.of(8);
                SUBTITLE = Message.of(List.of(
                    "<color:#C2CBD3>Please wait a moment.</color>",
                    "<color:#C2CBD3>Please wait a moment..</color>",
                    "<color:#C2CBD3>Please wait a moment...</color>"));
            }

            public Message SPEED = Message.of(2);
            public Message TITLE = Message.of(List.of(
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-1.0><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.8><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.6><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.4><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.2><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.0><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.2><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.4><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.6><bold>Проверяем пароль</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.8><bold>Проверяем пароль</bold></gradient>"));
            public Message SUBTITLE_SPEED = Message.of(8);
            public Message SUBTITLE = Message.of(List.of(
                "<color:#C2CBD3>Секунду, проверяем.</color>",
                "<color:#C2CBD3>Секунду, проверяем..</color>",
                "<color:#C2CBD3>Секунду, проверяем...</color>"));
        }

        public static final class ScreenProcessingCode {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                SPEED = Message.of(2);
                TITLE = Message.of(List.of(
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-1.0><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.8><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.6><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.4><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.2><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.0><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.2><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.4><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.6><bold>Checking the 2FA code</bold></gradient>",
                    "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.8><bold>Checking the 2FA code</bold></gradient>"));
                SUBTITLE_SPEED = Message.of(8);
                SUBTITLE = Message.of(List.of(
                    "<color:#C2CBD3>Two-factor protection.</color>",
                    "<color:#C2CBD3>Two-factor protection..</color>",
                    "<color:#C2CBD3>Two-factor protection...</color>"));
            }

            public Message SPEED = Message.of(2);
            public Message TITLE = Message.of(List.of(
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-1.0><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.8><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.6><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.4><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:-0.2><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.0><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.2><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.4><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.6><bold>Проверяем код 2FA</bold></gradient>",
                "<gradient:#FFB347:#FF772A:#FFE0A3:#FFB347:0.8><bold>Проверяем код 2FA</bold></gradient>"));
            public Message SUBTITLE_SPEED = Message.of(8);
            public Message SUBTITLE = Message.of(List.of(
                "<color:#C2CBD3>Двухэтапная защита.</color>",
                "<color:#C2CBD3>Двухэтапная защита..</color>",
                "<color:#C2CBD3>Двухэтапная защита...</color>"));
        }

        public static final class ScreenLoginSuccess {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#9EFC65:#A7F3D0><bold>Welcome back</bold></gradient>");
                SUBTITLE = Message.of("<color:#C2CBD3>Have a good game!</color>");
            }

            public Message TITLE = Message.of("<gradient:#9EFC65:#A7F3D0><bold>С возвращением</bold></gradient>");
            public Message SUBTITLE = Message.of("<color:#C2CBD3>Приятной игры!</color>");
        }

        public static final class ScreenRegisterSuccess {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Account created</bold></gradient>");
                SUBTITLE = Message.of("<color:#C2CBD3>Welcome to the server!</color>");
            }

            public Message TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Аккаунт создан</bold></gradient>");
            public Message SUBTITLE = Message.of("<color:#C2CBD3>Добро пожаловать на сервер!</color>");
        }

        /** Надпись, пока игрок решает про защиту аккаунта (login/2fa.yml → totp.offer). */
        public static final class ScreenOffer {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#9EFC65:#5EEAD4><bold>Account created</bold></gradient>");
                SUBTITLE = Message.of("<color:#C2CBD3>Next step: protect your account</color>");
            }

            public Message TITLE = Message.of("<gradient:#9EFC65:#5EEAD4><bold>Аккаунт создан</bold></gradient>");
            public Message SUBTITLE = Message.of("<color:#C2CBD3>Следующий шаг: защита аккаунта</color>");
        }

        public static final class ScreenError {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FF8A8A:#EB4646><bold>Login failed</bold></gradient>");
                SUBTITLE = Message.of("<color:#FFFFFF>{error}</color>");
            }

            public Message TITLE = Message.of("<gradient:#FF8A8A:#EB4646><bold>Не получилось войти</bold></gradient>");
            public Message SUBTITLE = Message.of("<color:#FFFFFF>{error}</color>");
        }

        public static final class ScreenWaiting {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Authentication</bold></gradient>");
                SUBTITLE = Message.of("<color:#C2CBD3>Sign in to enter the server</color>");
            }

            public Message TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Авторизация</bold></gradient>");
            public Message SUBTITLE = Message.of("<color:#C2CBD3>Войдите, чтобы играть на сервере</color>");
        }
    }
}
