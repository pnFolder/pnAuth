package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;
import java.util.List;

/** Файл {@code texts/captcha.yml}: капча. Русский — в полях, английский ставит english() в том же классе. */
public final class CaptchaTexts {
    /** Английский вместо русского, объявленного в полях. */
    public void english() {
        SCREEN.english();
        CAPTCHA.english();
    }

    public Screen SCREEN = new Screen();
    public Captcha CAPTCHA = new Captcha();

    public static final class Screen {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            CAPTCHA.english();
        }

        public ScreenCaptcha CAPTCHA = new ScreenCaptcha();

        public static final class ScreenCaptcha {
            /** Английский вместо русского, объявленного в полях. */
            void english() {
                TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Security check</bold></gradient>");
                SUBTITLE = Message.of("<color:#C2CBD3>type the answer in chat</color>");
            }

            public Message TITLE = Message.of("<gradient:#FFB347:#FF772A><bold>Проверка</bold></gradient>");
            public Message SUBTITLE = Message.of("<color:#C2CBD3>напишите ответ в чат</color>");
        }
    }

    public static final class Captcha {
        /** Английский вместо русского, объявленного в полях. */
        void english() {
            QUESTION = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#FFB347:#FF772A><bold>SECURITY CHECK</bold></gradient>",
                "[message]  <color:#FFFFFF>Solve the example</color>",
                "[message] "));
            MAP_CODE = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#FFB347:#FF772A><bold>SECURITY CHECK</bold></gradient>",
                "[message]  <color:#FFFFFF>Rewrite the code from the map in your hand</color>",
                "[message] "));
            MAP_MATH = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#FFB347:#FF772A><bold>SECURITY CHECK</bold></gradient>",
                "[message]  <color:#FFFFFF>Solve the example on the map in your hand</color>",
                "[message] "));
            HINT_TYPE = Message.of(List.of(
                "[message]  <color:#FFB347>➜</color> <color:#FFFFFF>Just type the answer in chat</color>  "
                    + "<color:#69747E>or /captcha ANSWER</color>"));
            HINT_OTHER = Message.of(List.of(
                "[message]  <color:#FFC27A><underlined>↻ Another one</underlined></color>"));
            BLOCKED = Message.of(List.of(
                "[message] <gradient:#FFB347:#FF772A><bold>TOO MANY ATTEMPTS</bold></gradient>",
                "[message] ",
                "[message] <color:#FFFFFF>Try again in {time}</color>"));
            ATTEMPTS_LEFT = Message.of(List.of(
                "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Attempts before a temporary block: "
                    + "{count}</color>"));
            QUESTION_CODE = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#FFB347:#FF772A><bold>SECURITY CHECK</bold></gradient>",
                "[message]  <color:#FFFFFF>Rewrite the digits</color>",
                "[message] "));
            QUESTION_SEQUENCE = Message.of(List.of(
                "[message] ",
                "[message]  <gradient:#FFB347:#FF772A><bold>SECURITY CHECK</bold></gradient>",
                "[message]  <color:#FFFFFF>What number comes next?</color>",
                "[message] "));
            SUCCESS = Message.of(List.of(
                "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Security check passed.</color>"));
            INVALID = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Wrong answer <color:#69747E>↳</color> "
                    + "<color:#C2CBD3>here is a new one</color></color>"));
            EXPIRED = Message.of(List.of(
                "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>The check expired <color:#69747E>↳</color> "
                    + "<color:#C2CBD3>request a new one</color></color>"));
            RETRY = Message.of(List.of(
                "[message] <color:#FFC27A><underlined>↻ New check</underlined></color>"));
        }

        public Message QUESTION = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#FFB347:#FF772A><bold>ПРОВЕРКА</bold></gradient>",
            "[message]  <color:#FFFFFF>Решите пример</color>",
            "[message] "));
        public Message MAP_CODE = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#FFB347:#FF772A><bold>ПРОВЕРКА</bold></gradient>",
            "[message]  <color:#FFFFFF>Перепишите код с карты в руке</color>",
            "[message] "));
        public Message MAP_MATH = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#FFB347:#FF772A><bold>ПРОВЕРКА</bold></gradient>",
            "[message]  <color:#FFFFFF>Решите пример с карты в руке</color>",
            "[message] "));
        public Message HINT_TYPE = Message.of(List.of(
            "[message]  <color:#FFB347>➜</color> <color:#FFFFFF>Просто напишите ответ в чат</color>  "
                + "<color:#69747E>или /captcha ОТВЕТ</color>"));
        public Message HINT_OTHER = Message.of(List.of(
            "[message]  <color:#FFC27A><underlined>↻ Другое задание</underlined></color>"));
        public Message BLOCKED = Message.of(List.of(
            "[message] <gradient:#FFB347:#FF772A><bold>СЛИШКОМ МНОГО ПОПЫТОК</bold></gradient>",
            "[message] ",
            "[message] <color:#FFFFFF>Зайдите снова через {time}</color>"));
        public Message ATTEMPTS_LEFT = Message.of(List.of(
            "[message]   <color:#FFB347>⚠</color>  <color:#FFF4E3>Попыток до временной блокировки: "
                + "{count}</color>"));
        public Message QUESTION_CODE = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#FFB347:#FF772A><bold>ПРОВЕРКА</bold></gradient>",
            "[message]  <color:#FFFFFF>Перепишите цифры</color>",
            "[message] "));
        public Message QUESTION_SEQUENCE = Message.of(List.of(
            "[message] ",
            "[message]  <gradient:#FFB347:#FF772A><bold>ПРОВЕРКА</bold></gradient>",
            "[message]  <color:#FFFFFF>Какое число следующее?</color>",
            "[message] "));
        public Message SUCCESS = Message.of(List.of(
            "[message]   <color:#9EFC65>✔</color>  <color:#EFFFF2>Проверка пройдена.</color>"));
        public Message INVALID = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Неверный ответ <color:#69747E>↳</color> "
                + "<color:#C2CBD3>вот новое задание</color></color>"));
        public Message EXPIRED = Message.of(List.of(
            "[message]   <color:#FF8A8A>✖</color>  <color:#FFEDED>Проверка устарела <color:#69747E>↳</color> "
                + "<color:#C2CBD3>запросите новую</color></color>"));
        public Message RETRY = Message.of(List.of(
            "[message] <color:#FFC27A><underlined>↻ Новая проверка</underlined></color>"));
    }
}
