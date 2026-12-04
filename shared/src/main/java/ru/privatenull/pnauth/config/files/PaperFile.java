package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;

/** Файл {@code paper.yml}: только для pnAuth на Paper или Folia без прокси. */
@ConfigComment("pnAuth на Paper/Folia без прокси: где игрок ждёт входа, куда идёт после и что ему нельзя до входа.")
public class PaperFile {
    @ConfigComment("Перенести игрока сюда, пока он не вошёл.")
    public Point waitingPoint = new Point();

    @ConfigComment("Куда отправить после входа.")
    public AfterLogin afterLogin = new AfterLogin();

    @ConfigComment("Что запретить до входа.")
    public Block block = new Block();

    public static class Point {
        public boolean enabled = false;

        public String world = "world";

        public double x = 0.5;

        public double y = 100.0;

        public double z = 0.5;

        public float yaw = 0.0f;

        public float pitch = 0.0f;
    }

    public static class AfterLogin {
        @ConfigComment("ORIGINAL — где зашёл, SPAWN — спавн мира, CUSTOM — координаты ниже, NONE — остаться на месте.")
        public String destination = "ORIGINAL";

        @ConfigComment("Через сколько после входа.")
        public Duration delay = Duration.ofMillis(500);

        @ConfigComment("Мир для SPAWN и CUSTOM, координаты для CUSTOM.")
        public String world = "world";

        public double x = 0.5;

        public double y = 100.0;

        public double z = 0.5;

        public float yaw = 0.0f;

        public float pitch = 0.0f;
    }

    public static class Block {
        public boolean movement = true;

        public boolean chat = true;

        @ConfigComment("Все команды, кроме команд входа.")
        public boolean commands = true;

        @ConfigComment("Клики по блокам и сущностям.")
        public boolean interaction = true;

        public boolean breaking = true;

        public boolean placing = true;

        public boolean inventory = true;
    }
}
