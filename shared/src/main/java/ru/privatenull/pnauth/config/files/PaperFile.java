package ru.privatenull.pnauth.config.files;

import java.util.Locale;
import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;

/** Файл {@code paper.yml}: только для pnAuth на Paper или Folia без прокси. */
@ConfigComment({
    "pnAuth на Paper/Folia без прокси: где игрок ждёт входа, куда идёт после и что ему нельзя до входа.",
    "Связано: время на вход и что видит игрок — config.yml → login и interface.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class PaperFile {
    @ConfigComment("Перенести игрока сюда, пока он не вошёл.")
    public Point WAITING_POINT = new Point();

    @ConfigComment("Куда отправить после входа.")
    public AfterLogin AFTER_LOGIN = new AfterLogin();

    @ConfigComment("Что запретить до входа.")
    public Block BLOCK = new Block();

    public static class Point {
        @ConfigComment("Переносить в точку ожидания.")
        public boolean ENABLED = false;

        @ConfigComment("Мир.")
        public String WORLD = "world";

        @ConfigComment("Координата X.")
        public double X = 0.5;

        @ConfigComment("Высота.")
        public double Y = 100.0;

        @ConfigComment("Координата Z.")
        public double Z = 0.5;

        @ConfigComment("Поворот головы влево-вправо.")
        public float YAW = 0.0f;

        @ConfigComment("Наклон головы вверх-вниз.")
        public float PITCH = 0.0f;
    }

    public static class AfterLogin {
        @ConfigComment("ORIGINAL — где зашёл, SPAWN — спавн мира, CUSTOM — координаты ниже, NONE — остаться на месте.")
        public String DESTINATION = "ORIGINAL";

        @ConfigComment("Через сколько после входа.")
        public Duration DELAY = Duration.ofMillis(500);

        @ConfigComment("Мир для SPAWN и CUSTOM, координаты для CUSTOM.")
        public String WORLD = "world";

        @ConfigComment("Координата X.")
        public double X = 0.5;

        @ConfigComment("Высота.")
        public double Y = 100.0;

        @ConfigComment("Координата Z.")
        public double Z = 0.5;

        @ConfigComment("Поворот головы влево-вправо.")
        public float YAW = 0.0f;

        @ConfigComment("Наклон головы вверх-вниз.")
        public float PITCH = 0.0f;

        /** {@link #DESTINATION} как вариант; опечатка — ошибка настроек. */
        public Destination destination() {
            if (DESTINATION == null) {
                return Destination.ORIGINAL;
            }
            try {
                return Destination.valueOf(DESTINATION.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("paper.yml → after-login.destination: неизвестный вариант '" + DESTINATION
                    + "'. Можно: ORIGINAL, SPAWN, CUSTOM, NONE.", error);
            }
        }
    }

    public enum Destination {
        ORIGINAL,
        SPAWN,
        CUSTOM,
        NONE
    }

    public static class Block {
        @ConfigComment("Ходить.")
        public boolean MOVEMENT = true;

        @ConfigComment("Писать в чат.")
        public boolean CHAT = true;

        @ConfigComment("Все команды, кроме команд входа.")
        public boolean COMMANDS = true;

        @ConfigComment("Клики по блокам и сущностям.")
        public boolean INTERACTION = true;

        @ConfigComment("Ломать блоки.")
        public boolean BREAKING = true;

        @ConfigComment("Ставить блоки.")
        public boolean PLACING = true;

        @ConfigComment("Открывать и менять инвентарь.")
        public boolean INVENTORY = true;

        @ConfigComment("Прятать предметы в инвентаре до входа. После входа они появятся. Нужен PacketEvents.")
        public boolean HIDE_INVENTORY = true;
    }
}
