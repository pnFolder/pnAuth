package ru.privatenull.pnauth.config;

import java.util.List;

/** Файлы настроек pnAuth и что в каждом. Настройки функции и её тексты лежат вместе. */
public final class ConfigLayout {
    /** Файл настроек и что в нём. {@code paperOnly} — создаётся только на Paper/Folia. */
    public record File(String path, String description, boolean paperOnly) {
    }

    public static final String MAIN = "config.yml";
    public static final String PASSWORD = "login/password.yml";
    public static final String SESSION = "login/session.yml";
    public static final String PREMIUM = "login/premium.yml";
    public static final String TOTP = "login/2fa.yml";
    public static final String SCREEN = "login/screen.yml";
    public static final String MESSENGERS = "messengers/common.yml";
    public static final String TELEGRAM = "messengers/telegram.yml";
    public static final String VK = "messengers/vk.yml";
    public static final String DISCORD = "messengers/discord.yml";
    public static final String PASSWORDS = "protection/passwords.yml";
    public static final String CAPTCHA = "protection/captcha.yml";
    public static final String ACCOUNTS = "protection/accounts.yml";
    public static final String ADMIN = "admin.yml";
    public static final String PAPER = "paper.yml";

    public static final List<File> FILES = List.of(
        new File(MAIN, "главное: язык, база, сеть и Hub, серверы, встроенный Limbo", false),
        new File(PASSWORD, "регистрация и вход по паролю, команды, что нельзя до входа", false),
        new File(SESSION, "вход без пароля по IP", false),
        new File(PREMIUM, "вход по лицензии", false),
        new File(TOTP, "2FA — код из приложения", false),
        new File(SCREEN, "этапы, окна, боссбар, фигуры", false),
        new File(MESSENGERS, "привязка, /link, защита из бота", false),
        new File(TELEGRAM, "бот Telegram", false),
        new File(VK, "бот VK", false),
        new File(DISCORD, "бот Discord", false),
        new File(PASSWORDS, "требования к паролю, попытки, хеши", false),
        new File(CAPTCHA, "капча", false),
        new File(ACCOUNTS, "аккаунты на IP, ник, перезаход", false),
        new File(ADMIN, "админские ответы и журналы", false),
        new File(PAPER, "только Paper/Folia: точка ожидания и запреты до входа", true)
    );

    private ConfigLayout() {
    }
}
