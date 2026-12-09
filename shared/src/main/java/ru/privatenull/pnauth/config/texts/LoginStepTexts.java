package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

/** Раздел {@code steps} файла {@code texts/login.yml}: этапы входа. */
public final class LoginStepTexts {
    public static final class Steps {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            GREETING = Message.of("<white>Hi, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
            TIME = Message.of("Time left: {timeout_duration}");
            WELCOME_NEW = Message.of("<color:#9EFC65><italic>Account created,</italic></color> <gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
            WELCOME_BACK = Message.of("<white>Welcome back, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
            ERROR.english();
            BAR.english();
            CARD.english();
            SCREEN.english();
            CAPTCHA.english();
            REGISTER.english();
            REPEAT.english();
            LOGIN.english();
            TOTP.english();
            JOIN.english();
            OFFER.english();
        }

        public Message GREETING = Message.of("<white>Привет, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
        public Message TIME = Message.of("Осталось: {timeout_duration}");
        public Message WELCOME_NEW = Message.of("<color:#9EFC65><italic>Аккаунт создан,</italic></color> "
            + "<gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
        public Message WELCOME_BACK = Message.of("<white>С возвращением, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
        public StepsError ERROR = new StepsError();
        public StepsBar BAR = new StepsBar();
        public StepsCard CARD = new StepsCard();
        public StepsScreen SCREEN = new StepsScreen();
        public StepsCaptcha CAPTCHA = new StepsCaptcha();
        public StepsRegister REGISTER = new StepsRegister();
        public StepsRepeat REPEAT = new StepsRepeat();
        public StepsLogin LOGIN = new StepsLogin();
        public StepsTotp TOTP = new StepsTotp();
        public StepsJoin JOIN = new StepsJoin();
        public StepsOffer OFFER = new StepsOffer();

        public static final class StepsError {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                WRONG_PASSWORD.TEXT = Message.of("Wrong password");
                WRONG_PASSWORD.ADVICE = Message.of("check the layout and Caps Lock");
                LOCKED.TEXT = Message.of("Too many attempts");
                LOCKED.ADVICE = Message.of("wait and join again");
                PASSWORDS_MISMATCH.TEXT = Message.of("Passwords differ");
                PASSWORDS_MISMATCH.ADVICE = Message.of("create the password again");
                PASSWORD_FORMAT.TEXT = Message.of("Wrong length");
                PASSWORD_FORMAT.ADVICE = Message.of("use {min} to {max} characters");
                PASSWORD_NAME.TEXT = Message.of("Your nickname is in it");
                PASSWORD_NAME.ADVICE = Message.of("choose another one");
                PASSWORD_COMMON.TEXT = Message.of("Too simple");
                PASSWORD_COMMON.ADVICE = Message.of("try two words and digits");
                PASSWORD_LEAKED.TEXT = Message.of("This password has leaked");
                PASSWORD_LEAKED.ADVICE = Message.of("choose another one");
                PASSWORD_ONLY_DIGITS.TEXT = Message.of("Digits only");
                PASSWORD_ONLY_DIGITS.ADVICE = Message.of("add a word");
                PASSWORD_NEEDS_DIGITS.TEXT = Message.of("Not enough digits");
                PASSWORD_NEEDS_DIGITS.ADVICE = Message.of("at least {digits}");
                PASSWORD_NEEDS_LETTERS.TEXT = Message.of("Not enough letters");
                PASSWORD_NEEDS_LETTERS.ADVICE = Message.of("at least {letters}");
                TOTP_INVALID.TEXT = Message.of("Wrong code");
                TOTP_INVALID.ADVICE = Message.of("take a fresh one from the app");
            }

            public Problem WRONG_PASSWORD = new Problem(
                Message.of("Неверный пароль"),
                Message.of("проверьте раскладку и Caps Lock"));
            public Problem LOCKED = new Problem(
                Message.of("Слишком много попыток"),
                Message.of("подождите и зайдите снова"));
            public Problem PASSWORDS_MISMATCH = new Problem(
                Message.of("Пароли не совпали"),
                Message.of("придумайте пароль ещё раз"));
            public Problem PASSWORD_FORMAT = new Problem(
                Message.of("Не та длина пароля"),
                Message.of("нужно от {min} до {max} символов"));
            public Problem PASSWORD_NAME = new Problem(
                Message.of("В пароле есть ваш ник"),
                Message.of("придумайте другой"));
            public Problem PASSWORD_COMMON = new Problem(
                Message.of("Слишком простой пароль"),
                Message.of("возьмите пару слов и цифры"));
            public Problem PASSWORD_LEAKED = new Problem(
                Message.of("Этот пароль уже утёк"),
                Message.of("придумайте другой"));
            public Problem PASSWORD_ONLY_DIGITS = new Problem(
                Message.of("Одни цифры"),
                Message.of("добавьте слово"));
            public Problem PASSWORD_NEEDS_DIGITS = new Problem(
                Message.of("Мало цифр"),
                Message.of("нужно хотя бы {digits}"));
            public Problem PASSWORD_NEEDS_LETTERS = new Problem(
                Message.of("Мало букв"),
                Message.of("нужно хотя бы {letters}"));
            public Problem TOTP_INVALID = new Problem(
                Message.of("Неверный код"),
                Message.of("возьмите свежий из приложения"));
        }

        public static final class StepsBar {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TEXT = Message.of("{steps}<color:#4B5563>   ┃   </color>{time}");
                PARTS.english();
                COMPACT = Message.of("<gradient:#FFFFFF:#FFE0B5>{task}</gradient>  {time}");
                COMPACT_TIME = Message.of("<color:#AAAAAA><italic>[{seconds}s]</italic></color>");
                COMPACT_HURRY = Message.of("<color:#FF9B9B><italic>[{seconds}s]</italic></color>");
                COMPACT_OR = Message.of("or {hint}");
                COMPACT_ERROR = Message.of("<color:#FFD0D0>{error}</color>  {time}");
                ERROR = Message.of("<bold><gradient:#FF5E7E:#FFB199>{error}</gradient></bold><color:#6B7682>   |   </color>{time}");
            }

            public Message TEXT = Message.of("{steps}<color:#4B5563>   ┃   </color>{time}");
            public StepsBarParts PARTS = new StepsBarParts();
            public Message COMPACT = Message.of("<gradient:#FFFFFF:#FFE0B5>{task}</gradient>  {time}");
            public Message COMPACT_TIME = Message.of("<color:#AAAAAA><italic>[{seconds} сек.]</italic></color>");
            public Message COMPACT_HURRY = Message.of("<color:#FF9B9B><italic>[{seconds} сек.]</italic></color>");
            public Message COMPACT_OR = Message.of("или {hint}");
            public Message COMPACT_ERROR = Message.of("<color:#FFD0D0>{error}</color>  {time}");
            public Message ERROR = Message.of("<bold><gradient:#FF5E7E:#FFB199>{error}</gradient></bold><color:#6B7682>   |   </color>{time}");

            public static final class StepsBarParts {
                /** Английский вместо русского, объявленного в полях. */
                void english() {
                    DONE = Message.of("<color:#86EFAC>✔ {step}</color>");
                    CURRENT = Message.of("<bold><gradient:#FFD36E:#FF772A>● {step}</gradient></bold>");
                    LATER = Message.of("<color:#8B95A1>○ {step}</color>");
                    SEPARATOR = Message.of("<color:#4B5563> ━ </color>");
                    TIME = Message.of("<bold><color:#67E8F9>⌚ {time}</color></bold>");
                    TIME_HURRY = Message.of("<bold><color:#FF8A8A>⌚ {time}</color></bold>");
                }

                public Message DONE = Message.of("<color:#86EFAC>✔ {step}</color>");
                public Message CURRENT = Message.of("<bold><gradient:#FFD36E:#FF772A>● {step}</gradient></bold>");
                public Message LATER = Message.of("<color:#8B95A1>○ {step}</color>");
                public Message SEPARATOR = Message.of("<color:#4B5563> ━ </color>");
                public Message TIME = Message.of("<bold><color:#67E8F9>⌚ {time}</color></bold>");
                public Message TIME_HURRY = Message.of("<bold><color:#FF8A8A>⌚ {time}</color></bold>");
            }
        }

        public static final class StepsCard {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                DONE = Message.of(" <color:#86EFAC>●  {step}</color>");
                CURRENT = Message.of(" <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>");
                FAILED = Message.of(" <color:#FF8A8A>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>");
                LATER = Message.of(" <color:#6B7682>●  {step}</color>");
                HINT = Message.of("    <color:#AEB8C2>↳ <italic>{hint}</italic></color>");
                ERROR = Message.of("    <bold><gradient:#FF5E7E:#FFB199>{error}</gradient></bold>");
                ADVICE = Message.of("    <color:#FFD9A8>↳ {advice}</color>");
                RESULT = Message.of(" <color:#9EFC65>✔</color>  <color:#9EFC65>{step}</color>");
                RESULT_HINT = Message.of("    <color:#AEB8C2>↳ {hint}</color>");
                TIME = Message.of(" <color:#6B7682>{text}</color>");
                TIME_HURRY = Message.of(" <color:#FFB347>{text}</color>");
            }

            public Message DONE = Message.of(" <color:#86EFAC>●  {step}</color>");
            public Message CURRENT = Message.of(" <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>");
            public Message FAILED = Message.of(" <color:#FF8A8A>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>");
            public Message LATER = Message.of(" <color:#6B7682>●  {step}</color>");
            public Message HINT = Message.of("    <color:#AEB8C2>↳ <italic>{hint}</italic></color>");
            public Message ERROR = Message.of("    <bold><gradient:#FF5E7E:#FFB199>{error}</gradient></bold>");
            public Message ADVICE = Message.of("    <color:#FFD9A8>↳ {advice}</color>");
            public Message RESULT = Message.of(" <color:#9EFC65>✔</color>  <color:#9EFC65>{step}</color>");
            public Message RESULT_HINT = Message.of("    <color:#AEB8C2>↳ {hint}</color>");
            public Message TIME = Message.of(" <color:#6B7682>{text}</color>");
            public Message TIME_HURRY = Message.of(" <color:#FFB347>{text}</color>");
        }

        public static final class StepsScreen {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>");
                SUBTITLE = Message.of("<color:#AEB8C2>{hint}</color>");
                ERROR_TITLE = Message.of("<bold><gradient:#FF5E7E:#FFB199>{error}</gradient></bold>");
                ERROR_SUBTITLE = Message.of("<color:#FFD9A8>{advice}</color>");
                SHORT_TITLE = Message.of("<gradient:#FFF1DC:#FFC27A>{short}</gradient>");
                SHORT_SUBTITLE = Message.of("<color:#C2CBD3>{hint}</color>");
                SHORT_ERROR_TITLE = Message.of("<color:#FF8A8A>{short}</color>");
                SHORT_ERROR_SUBTITLE = Message.of("<color:#FFD0D0>{error}</color>");
            }

            public Message TITLE = Message.of("<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>");
            public Message SUBTITLE = Message.of("<color:#AEB8C2>{hint}</color>");
            public Message ERROR_TITLE = Message.of("<bold><gradient:#FF5E7E:#FFB199>{error}</gradient></bold>");
            public Message ERROR_SUBTITLE = Message.of("<color:#FFD9A8>{advice}</color>");
            /** Вид compact: крупно одно слово, чтобы не обрезалось, мелко — что сделать. */
            public Message SHORT_TITLE = Message.of("<gradient:#FFF1DC:#FFC27A>{short}</gradient>");
            public Message SHORT_SUBTITLE = Message.of("<color:#C2CBD3>{hint}</color>");
            public Message SHORT_ERROR_TITLE = Message.of("<color:#FF8A8A>{short}</color>");
            public Message SHORT_ERROR_SUBTITLE = Message.of("<color:#FFD0D0>{error}</color>");
        }

        public static final class StepsCaptcha {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Pass the check");
                DONE = Message.of("Check passed");
                SHORT = Message.of("Check");
                HINT = Message.of("type the answer <color:#FFE29A>in chat</color>");
                HINT_COMMAND = Message.of("<color:#FFE29A>/captcha</color> ANSWER");
                WRONG = Message.of("<gradient:#FF5E7E:#FFB199>Wrong answer</gradient>");
                WRONG_ADVICE = Message.of("the task has changed");
                NEW = Message.of("<gradient:#7CFFC4:#5EEAD4>New task</gradient>");
                NEW_ADVICE = Message.of("look at the map");
                TASK_CODE = Message.of("copy the code from the map");
                TASK_MATH = Message.of("solve the sum on the map");
                AGAIN = Message.of(" <color:#FFC27A>↻ <underlined>Another one</underlined></color>");
                TASK_DIGITS = Message.of("rewrite the digits");
                TASK_MAP_SEQUENCE = Message.of("continue the row");
                TASK_MAP_LARGEST = Message.of("the biggest number");
                TASK_MAP_SMALLEST = Message.of("the smallest number");
                TASK_MAP_DIGIT_SUM = Message.of("add up the digits");
                TASK_MAP_DOUBLE = Message.of("double the number");
                TASK_MAP_REVERSE = Message.of("the code backwards");
                TASK_EXAMPLE = Message.of("solve the example");
                TASK_SEQUENCE = Message.of("what number comes next?");
                HEADER = Message.of(" <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>  "
                    + "<color:#AEB8C2>{task}</color>");
                RULE = Message.of(" <color:#4B5563>━━━━━━━━━━━━━━━━━━━━━━━━━━━━</color>");
                FOOTER = Message.of(" <color:#AEB8C2>↳ {hint}</color>  ");
            }

            public Message NAME = Message.of("Пройдите проверку");
            public Message DONE = Message.of("Проверка пройдена");
            public Message SHORT = Message.of("Проверка");
            public Message HINT = Message.of("напишите ответ <color:#FFE29A>в чат</color>");
            public Message HINT_COMMAND = Message.of("<color:#FFE29A>/captcha</color> ОТВЕТ");
            public Message WRONG = Message.of("<gradient:#FF5E7E:#FFB199>Неверный ответ</gradient>");
            public Message WRONG_ADVICE = Message.of("задание сменилось");
            public Message NEW = Message.of("<gradient:#7CFFC4:#5EEAD4>Новое задание</gradient>");
            public Message NEW_ADVICE = Message.of("смотрите на карту");
            public Message TASK_CODE = Message.of("перепишите код с карты");
            public Message TASK_MATH = Message.of("решите пример с карты");
            public Message AGAIN = Message.of(" <color:#FFC27A>↻ <underlined>Другое задание</underlined></color>");
            public Message TASK_DIGITS = Message.of("перепишите цифры");
            public Message TASK_MAP_SEQUENCE = Message.of("продолжите ряд с карты");
            public Message TASK_MAP_LARGEST = Message.of("самое большое число");
            public Message TASK_MAP_SMALLEST = Message.of("самое малое число");
            public Message TASK_MAP_DIGIT_SUM = Message.of("сложите все цифры");
            public Message TASK_MAP_DOUBLE = Message.of("удвойте число с карты");
            public Message TASK_MAP_REVERSE = Message.of("код задом наперёд");
            public Message TASK_EXAMPLE = Message.of("решите пример");
            public Message TASK_SEQUENCE = Message.of("какое число следующее?");
            public Message HEADER = Message.of(" <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>  "
                + "<color:#AEB8C2>{task}</color>");
            public Message RULE = Message.of(" <color:#4B5563>━━━━━━━━━━━━━━━━━━━━━━━━━━━━</color>");
            public Message FOOTER = Message.of(" <color:#AEB8C2>↳ {hint}</color>  ");
        }

        public static final class StepsRegister {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Create a password");
                DONE = Message.of("Password created");
                SHORT = Message.of("Password");
                HINT = Message.of("type it <color:#FFE29A>in chat</color> · <color:#A7F3D0>{min}</color>+ characters");
                HINT_COMMAND = Message.of("<color:#FFE29A>/register</color> · <color:#A7F3D0>{min}</color>+ characters");
            }

            public Message NAME = Message.of("Придумайте пароль");
            public Message DONE = Message.of("Пароль придуман");
            public Message SHORT = Message.of("Пароль");
            public Message HINT = Message.of("напишите <color:#FFE29A>в чат</color> · от <color:#A7F3D0>{min}</color> символов");
            public Message HINT_COMMAND = Message.of("<color:#FFE29A>/register</color> · от <color:#A7F3D0>{min}</color> символов");
        }

        public static final class StepsRepeat {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Repeat the password");
                DONE = Message.of("Password repeated");
                SHORT = Message.of("Repeat");
                HINT = Message.of("type <color:#FFE29A>the same one</color> again");
                HINT_COMMAND = Message.of("<color:#FFE29A>the same one</color> again");
            }

            public Message NAME = Message.of("Повторите пароль");
            public Message DONE = Message.of("Пароль повторён");
            public Message SHORT = Message.of("Повтор");
            public Message HINT = Message.of("напишите <color:#FFE29A>тот же</color> ещё раз");
            public Message HINT_COMMAND = Message.of("<color:#FFE29A>тот же пароль</color> второй раз");
        }

        public static final class StepsLogin {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Enter your password");
                DONE = Message.of("Password accepted");
                SHORT = Message.of("Password");
                HINT = Message.of("just type it <color:#FFE29A>in chat</color>");
                HINT_COMMAND = Message.of("<color:#FFE29A>/login</color> <password>");
            }

            public Message NAME = Message.of("Введите пароль");
            public Message DONE = Message.of("Пароль принят");
            public Message SHORT = Message.of("Пароль");
            public Message HINT = Message.of("напишите его <color:#FFE29A>в чат</color>");
            public Message HINT_COMMAND = Message.of("<color:#FFE29A>/login</color> <пароль>");
        }

        public static final class StepsTotp {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Enter the 2FA code");
                DONE = Message.of("2FA passed");
                SHORT = Message.of("2FA");
                HINT = Message.of("type the code <color:#FFE29A>in chat</color>");
                HINT_COMMAND = Message.of("<color:#FFE29A>/totp verify</color> <code>");
            }

            public Message NAME = Message.of("Введите код 2FA");
            public Message DONE = Message.of("Код принят");
            public Message SHORT = Message.of("Код 2FA");
            public Message HINT = Message.of("напишите код <color:#FFE29A>в чат</color>");
            public Message HINT_COMMAND = Message.of("<color:#FFE29A>/totp verify</color> <код>");
        }

        /** Необязательный шаг после регистрации: предложение защитить аккаунт (login/2fa.yml → totp.offer). */
        public static final class StepsOffer {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of(" <gradient:#9EFC65:#5EEAD4>Protect your account?</gradient>");
                HINT = Message.of("    <color:#AEB8C2><italic>a second way to sign in</italic></color>");
                TELEGRAM = Message.of("<click:run_command:'/link telegram'><hover:show_text:' <color:#FFFFFF><bold>Telegram</bold>"
                    + "</color><newline><newline> <color:#C2CBD3>Login is confirmed in the bot</color><newline>"
                    + "<newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Connect</color>'>"
                    + "<color:#7DD3FC><underlined>Telegram</underlined></color></hover></click>");
                DISCORD = Message.of("<click:run_command:'/link discord'><hover:show_text:' <color:#FFFFFF><bold>Discord</bold>"
                    + "</color><newline><newline> <color:#C2CBD3>Login is confirmed in the bot</color><newline>"
                    + "<newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Connect</color>'>"
                    + "<color:#A5B4FC><underlined>Discord</underlined></color></hover></click>");
                VK = Message.of("<click:run_command:'/link vk'><hover:show_text:' <color:#FFFFFF><bold>VK</bold></color>"
                    + "<newline><newline> <color:#C2CBD3>Login is confirmed in the bot</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Connect</color>'><color:#93C5FD>"
                    + "<underlined>VK</underlined></color></hover></click>");
                TOTP = Message.of("<click:suggest_command:'/2fa setup '><hover:show_text:' <color:#FFFFFF><bold>App</bold></color>"
                    + "<newline><newline> <color:#C2CBD3>A code from Google Authenticator. Add your password</color>"
                    + "<newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert into chat"
                    + "</color>'><color:#FDE68A><underlined>App</underlined></color></hover></click>");
                OTHER = Message.of("<click:run_command:'/link {id}'><hover:show_text:' <color:#FFFFFF><bold>{name}</bold></color>"
                    + "<newline><newline> <color:#C2CBD3>Login is confirmed in the bot</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Connect</color>'><color:#C2CBD3>"
                    + "<underlined>{name}</underlined></color></hover></click>");
                SKIP = Message.of("<click:run_command:'/pnauthmenu offer skip'><hover:show_text:' <color:#FFFFFF><bold>Skip</bold>"
                    + "</color><newline><newline> <color:#C2CBD3>You can connect it later: /link and /2fa</color>"
                    + "<newline><newline> <gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Skip</color>'>"
                    + "<color:#8A96A3><underlined>skip</underlined></color></hover></click>");
                LEFT = Message.of("    <color:#6B7682>you can skip, waiting {time}</color>");
                WAITING = Message.of("    <color:#AEB8C2>waiting for you ·  {time} left</color>\n    {skip}");
                BAR = Message.of("<gradient:#9EFC65:#5EEAD4>Account protection</gradient> <color:#6B7682>·</color> <color:#C2CBD3>{time} left</color>");
                BAR_LINKING = Message.of("<gradient:#FFE29A:#FFB347>Waiting for confirmation</gradient> <color:#6B7682>·</color> "
                    + "<color:#C2CBD3>{time} left</color>");
            }

            public Message TITLE = Message.of(" <gradient:#9EFC65:#5EEAD4>Защитить аккаунт?</gradient>");
            public Message HINT = Message.of("    <color:#AEB8C2><italic>второй способ входа</italic></color>");
            public Message TELEGRAM = Message.of("<click:run_command:'/link telegram'><hover:show_text:' <color:#FFFFFF><bold>Telegram</bold>"
                + "</color><newline><newline> <color:#C2CBD3>Вход подтверждается в боте</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Подключить</color>'><color:#7DD3FC>"
                + "<underlined>Telegram</underlined></color></hover></click>");
            public Message DISCORD = Message.of("<click:run_command:'/link discord'><hover:show_text:' <color:#FFFFFF><bold>Discord</bold>"
                + "</color><newline><newline> <color:#C2CBD3>Вход подтверждается в боте</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Подключить</color>'><color:#A5B4FC>"
                + "<underlined>Discord</underlined></color></hover></click>");
            public Message VK = Message.of("<click:run_command:'/link vk'><hover:show_text:' <color:#FFFFFF><bold>VK</bold></color>"
                + "<newline><newline> <color:#C2CBD3>Вход подтверждается в боте</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Подключить</color>'><color:#93C5FD>"
                + "<underlined>VK</underlined></color></hover></click>");
            public Message TOTP = Message.of("<click:suggest_command:'/2fa setup '><hover:show_text:' <color:#FFFFFF><bold>Приложение</bold>"
                + "</color><newline><newline> <color:#C2CBD3>Код из Google Authenticator. Допишите свой пароль"
                + "</color><newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  "
                + "<color:#FFFFFF>Вставить в чат</color>'><color:#FDE68A><underlined>Приложение</underlined>"
                + "</color></hover></click>");
            public Message OTHER = Message.of("<click:run_command:'/link {id}'><hover:show_text:' <color:#FFFFFF><bold>{name}</bold></color>"
                + "<newline><newline> <color:#C2CBD3>Вход подтверждается в боте</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Подключить</color>'><color:#C2CBD3>"
                + "<underlined>{name}</underlined></color></hover></click>");
            public Message SKIP = Message.of("<click:run_command:'/pnauthmenu offer skip'><hover:show_text:' <color:#FFFFFF><bold>Пропустить"
                + "</bold></color><newline><newline> <color:#C2CBD3>Подключить можно позже: /link и /2fa</color>"
                + "<newline><newline> <gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Пропустить"
                + "</color>'><color:#8A96A3><underlined>пропустить</underlined></color></hover></click>");
            public Message LEFT = Message.of("    <color:#6B7682>можно пропустить, ждём {time}</color>");
            /** После нажатия на способ: ждём подтверждения, кнопка «пропустить» остаётся под рукой. */
            public Message WAITING = Message.of("    <color:#AEB8C2>ждём ответа · осталось {time}</color>\n    {skip}");
            /** Полоса над хотбаром, пока игрок решает про защиту. */
            public Message BAR = Message.of("<gradient:#9EFC65:#5EEAD4>Защита аккаунта</gradient> <color:#6B7682>·</color> "
                + "<color:#C2CBD3>осталось {time}</color>");
            /** Полоса, когда игрок уже подключает защиту. */
            public Message BAR_LINKING = Message.of("<gradient:#FFE29A:#FFB347>Ждём подтверждения</gradient> <color:#6B7682>·</color> "
                + "<color:#C2CBD3>осталось {time}</color>");
        }

        public static final class StepsJoin {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Play");
                DONE = Message.of("You are in");
                SHORT = Message.of("Play");
                HINT = Message.of("enjoy");
                HINT_COMMAND = Message.of("enjoy");
                PASSWORD = Message.of("    <color:#6B7682>password</color>  <hover:show_text:' <color:#FFFFFF><bold>Your password"
                    + "</bold></color><newline><newline> <color:#A7F3D0><bold>{password}</bold></color><newline>"
                    + "<newline> <color:#FFB347>Do not show it on stream</color>'><color:#A7F3D0><underlined>show"
                    + "</underlined></color></hover> <color:#6B7682>·</color> "
                    + "<click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFFFFF>"
                    + "<bold>Change password</bold></color><newline><newline> "
                    + "<color:#C2CBD3>Type the old and the new password</color><newline><newline> "
                    + "<gradient:#FFB347:#FF772A>LMB</gradient>  <color:#FFFFFF>Insert into chat</color>'>"
                    + "<color:#FFC27A><underlined>change</underlined></color></hover></click>");
                WISH = Message.of("    <italic><gradient:#FFE29A:#FFB347>Have a great game</gradient></italic>");
                PASSED = Message.of(" <color:#5FBF8A>{dots}</color>  <color:#8A96A3><italic>steps passed: {count}</italic></color>");
            }

            public Message NAME = Message.of("В игру");
            public Message DONE = Message.of("Вы в игре");
            public Message SHORT = Message.of("Игра");
            public Message HINT = Message.of("приятной игры");
            public Message HINT_COMMAND = Message.of("приятной игры");
            /** Строка после регистрации: пароль под наведением и смена пароля. */
            public Message PASSWORD = Message.of("    <color:#6B7682>пароль</color>  <hover:show_text:' <color:#FFFFFF><bold>Ваш пароль</bold>"
                + "</color><newline><newline> <color:#A7F3D0><bold>{password}</bold></color><newline><newline> "
                + "<color:#FFB347>Не показывайте на стриме</color>'><color:#A7F3D0><underlined>показать"
                + "</underlined></color></hover> <color:#6B7682>·</color> "
                + "<click:suggest_command:'/changepassword '><hover:show_text:' <color:#FFFFFF>"
                + "<bold>Сменить пароль</bold></color><newline><newline> "
                + "<color:#C2CBD3>Впишите старый и новый пароль</color><newline><newline> "
                + "<gradient:#FFB347:#FF772A>ЛКМ</gradient>  <color:#FFFFFF>Вставить в чат</color>'>"
                + "<color:#FFC27A><underlined>сменить</underlined></color></hover></click>");
            /** Пожелание под итогом; своя строка, не привязана к этапу. */
            public Message WISH = Message.of("    <italic><gradient:#FFE29A:#FFB347>Приятной игры</gradient></italic>");
            /** Сколько этапов пройдено; {dots} — по точке на этап. */
            public Message PASSED = Message.of(" <color:#5FBF8A>{dots}</color>  <color:#8A96A3><italic>пройдено этапов: {count}</italic></color>");
        }
    }

    /** Ошибка под этапом: что не так и что сделать. */
    public static final class Problem {
        public Message TEXT;
        public Message ADVICE;

        Problem(Message text, Message advice) {
            this.TEXT = text;
            this.ADVICE = advice;
        }
    }
}
