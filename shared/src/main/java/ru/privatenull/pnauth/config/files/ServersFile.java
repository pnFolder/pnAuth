package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Файл {@code servers.yml}: куда игрок попадает до входа и после. */
@ConfigComment({
    "pnAuth: серверы.",
    "auth — где игрок входит, backend — куда идёт после входа. online — сколько игроков вмещает сервер.",
})
public class ServersFile {
    @ConfigComment("Серверы входа. Имя из limbo.yml (server-name) — встроенный Limbo.")
    public List<Target> auth = List.of(new Target("auth", 100));

    @ConfigComment("Серверы после входа.")
    public List<Target> backend = List.of(new Target("hub", 200));

    @ConfigComment({
        "Как выбрать сервер из списка: LEAST_PLAYERS, LOWEST_LOAD_PERCENT, FIRST_AVAILABLE, ROUND_ROBIN, RANDOM или FILLING.",
        "online учитывают FILLING и LOWEST_LOAD_PERCENT.",
    })
    public String balancer = "LEAST_PLAYERS";

    @ConfigComment("Не выпускать с серверов входа, пока игрок не вошёл.")
    public boolean requireAuthBeforeServer = true;

    @ConfigComment({
        "Что видит игрок, если сервер после входа его не пустил:",
        "SERVER — сообщение самого сервера (бан, белый список, версия); нет сообщения — своё по причине.",
        "PNAUTH — всегда свои карточки: клиент старее или новее, сервер заполнен, выключен, отказал (access.backend-* в texts/).",
    })
    public String refusalMessage = "SERVER";

    @ConfigComment("Домен входа → сервер после входа, например play.example.com: survival.")
    public Map<String, String> forcedHosts = new LinkedHashMap<>();

    public static class Target {
        public String server = "";

        public int online = 100;

        public Target() {
        }

        public Target(String server, int online) {
            this.server = server;
            this.online = online;
        }
    }
}
