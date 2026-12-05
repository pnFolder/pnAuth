package ru.privatenull.pnauth.config;

import java.util.List;

/**
 * Файлы настроек pnAuth и что в каждом. Тексты для игроков лежат отдельно, в {@link MessageLayout#FOLDER}.
 */
public final class ConfigLayout {
    /** Файл настроек и что в нём. {@code paperOnly} — создаётся только на Paper/Folia. */
    public record File(String path, String description, boolean paperOnly) {
    }

    public static final String MAIN = "config.yml";
    public static final String DATABASE = "database.yml";
    public static final String SERVERS = "servers.yml";
    public static final String COMMANDS = "commands.yml";
    public static final String SECURITY = "security.yml";
    public static final String METHODS = "login-methods.yml";
    public static final String MESSENGERS = "messengers.yml";
    public static final String NETWORK = "network.yml";
    public static final String LIMBO = "limbo.yml";
    public static final String PAPER = "paper.yml";
    public static final String FIGURES = "figures.yml";

    public static final List<File> FILES = List.of(
        new File(MAIN, "язык, время на вход, что нельзя до входа, вид экрана входа, форматы, журналы", false),
        new File(DATABASE, "база аккаунтов и резервные копии", false),
        new File(SERVERS, "серверы входа и после входа", false),
        new File(COMMANDS, "команды игроков и ярлыки", false),
        new File(SECURITY, "пароль, попытки входа, ник, аккаунты на IP, хеширование", false),
        new File(METHODS, "вход без пароля, лицензия, 2FA, капча", false),
        new File(FIGURES, "фигуры из блоков рядом с карточками входа", false),
        new File(MESSENGERS, "привязка к Telegram, VK, Discord и боты", false),
        new File(NETWORK, "исходящий прокси и сеть из нескольких прокси", false),
        new File(LIMBO, "встроенный Limbo", false),
        new File(PAPER, "только Paper/Folia: точка ожидания и запреты до входа", true)
    );

    private ConfigLayout() {
    }
}
