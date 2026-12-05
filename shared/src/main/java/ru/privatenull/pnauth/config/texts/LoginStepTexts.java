package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

/** Раздел {@code steps} файла {@code texts/login.yml}: этапы входа. */
public final class LoginStepTexts {
    public static final class Steps {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            GREETING = Message.of("<white>Hi, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
            TIME = Message.of("Time left: {timeout_duration}");
            WELCOME_NEW = Message.of("<white>Welcome, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
            WELCOME_BACK = Message.of("<white>Welcome back, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
            ERROR.english();
            BAR.english();
            CARD.english();
            SCREEN.english();
            REGISTER.english();
            REPEAT.english();
            LOGIN.english();
            TOTP.english();
            JOIN.english();
        }

        public Message GREETING = Message.of("<white>Привет, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
        public Message TIME = Message.of("Осталось: {timeout_duration}");
        public Message WELCOME_NEW = Message.of("<white>Добро пожаловать, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
        public Message WELCOME_BACK = Message.of("<white>С возвращением, </white><gradient:#FFF4C2:#FFD36E:#FFB866>{player}</gradient>");
        public StepsError ERROR = new StepsError();
        public StepsBar BAR = new StepsBar();
        public StepsCard CARD = new StepsCard();
        public StepsScreen SCREEN = new StepsScreen();
        public StepsRegister REGISTER = new StepsRegister();
        public StepsRepeat REPEAT = new StepsRepeat();
        public StepsLogin LOGIN = new StepsLogin();
        public StepsTotp TOTP = new StepsTotp();
        public StepsJoin JOIN = new StepsJoin();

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
                TEXT = Message.of("{steps}<color:#6B7682>   |   </color>{time}");
                PARTS.english();
                ERROR = Message.of("<bold><color:#FF8A8A>✖ {error}</color></bold><color:#6B7682>   |   </color>{time}");
            }

            public Message TEXT = Message.of("{steps}<color:#6B7682>   |   </color>{time}");
            public StepsBarParts PARTS = new StepsBarParts();
            public Message ERROR = Message.of("<bold><color:#FF8A8A>✖ {error}</color></bold><color:#6B7682>   |   </color>{time}");

            public static final class StepsBarParts {
                /** Английский вместо русского, объявленного в полях. */
                void english() {
                    DONE = Message.of("<color:#86EFAC>✔ {step}</color>");
                    CURRENT = Message.of("<bold><color:#FFB347>{step}</color></bold>");
                    LATER = Message.of("<color:#6B7682>{step}</color>");
                    SEPARATOR = Message.of("<color:#6B7682>  ›  </color>");
                    TIME = Message.of("<bold><color:#67E8F9>{time}</color></bold>");
                    TIME_HURRY = Message.of("<bold><color:#FFB347>{time}</color></bold>");
                }

                public Message DONE = Message.of("<color:#86EFAC>✔ {step}</color>");
                public Message CURRENT = Message.of("<bold><color:#FFB347>{step}</color></bold>");
                public Message LATER = Message.of("<color:#6B7682>{step}</color>");
                public Message SEPARATOR = Message.of("<color:#6B7682>  ›  </color>");
                public Message TIME = Message.of("<bold><color:#67E8F9>{time}</color></bold>");
                public Message TIME_HURRY = Message.of("<bold><color:#FFB347>{time}</color></bold>");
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
                ERROR = Message.of("    <color:#FF8A8A>✖ {error}</color>");
                ADVICE = Message.of("    <color:#AEB8C2>↳ {advice}</color>");
                RESULT = Message.of(" <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>{step}</gradient>");
                RESULT_HINT = Message.of("    <color:#AEB8C2>↳ {hint}</color>");
                TIME = Message.of(" <color:#6B7682>{text}</color>");
                TIME_HURRY = Message.of(" <color:#FFB347>{text}</color>");
            }

            public Message DONE = Message.of(" <color:#86EFAC>●  {step}</color>");
            public Message CURRENT = Message.of(" <color:#FFB347>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>");
            public Message FAILED = Message.of(" <color:#FF8A8A>●</color>  <bold><gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient></bold>");
            public Message LATER = Message.of(" <color:#6B7682>●  {step}</color>");
            public Message HINT = Message.of("    <color:#AEB8C2>↳ <italic>{hint}</italic></color>");
            public Message ERROR = Message.of("    <color:#FF8A8A>✖ {error}</color>");
            public Message ADVICE = Message.of("    <color:#AEB8C2>↳ {advice}</color>");
            public Message RESULT = Message.of(" <color:#67E8F9>✦</color>  <gradient:#67E8F9:#A78BFA:#F9A8D4>{step}</gradient>");
            public Message RESULT_HINT = Message.of("    <color:#AEB8C2>↳ {hint}</color>");
            public Message TIME = Message.of(" <color:#6B7682>{text}</color>");
            public Message TIME_HURRY = Message.of(" <color:#FFB347>{text}</color>");
        }

        public static final class StepsScreen {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>");
                SUBTITLE = Message.of("<color:#AEB8C2>{hint}</color>");
                ERROR_TITLE = Message.of("<color:#FF8A8A>✖ {error}</color>");
                ERROR_SUBTITLE = Message.of("<color:#AEB8C2>{advice}</color>");
            }

            public Message TITLE = Message.of("<gradient:#FFFFFF:#D6F3FF:#BDE3FF>{step}</gradient>");
            public Message SUBTITLE = Message.of("<color:#AEB8C2>{hint}</color>");
            public Message ERROR_TITLE = Message.of("<color:#FF8A8A>✖ {error}</color>");
            public Message ERROR_SUBTITLE = Message.of("<color:#AEB8C2>{advice}</color>");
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

        public static final class StepsJoin {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                NAME = Message.of("Play");
                DONE = Message.of("You are in");
                SHORT = Message.of("Play");
                HINT = Message.of("enjoy");
                HINT_COMMAND = Message.of("enjoy");
            }

            public Message NAME = Message.of("В игру");
            public Message DONE = Message.of("Вы в игре");
            public Message SHORT = Message.of("Игра");
            public Message HINT = Message.of("приятной игры");
            public Message HINT_COMMAND = Message.of("приятной игры");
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
