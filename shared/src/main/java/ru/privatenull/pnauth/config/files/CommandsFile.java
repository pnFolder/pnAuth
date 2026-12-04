package ru.privatenull.pnauth.config.files;

import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Файл {@code commands.yml}: команды игроков и ярлыки. */
@ConfigComment({
    "pnAuth: команды.",
    "У каждой команды:",
    "  enabled    — false: команды нет на сервере;",
    "  aliases    — другие имена, без слеша;",
    "  cooldown   — сколько ждать между вызовами одним игроком, 0s — без ожидания;",
    "  permission — право на команду, пусто — доступна всем.",
    "Админ-команды /pnauth проверяют свои права pnauth.admin.*.",
    "Связано: что можно писать до входа — config.yml → before-login.allowed-commands.",
    "Изменили файл — выполните /auth reload.",
    "Время: 30s, 5m, 2h, 7d; ещё ms, w (недели), mo (месяцы), y (годы). Можно складывать: 1h30m.",
})
public class CommandsFile {
    @ConfigComment("/auth: помощь и админ-команды.")
    public Command AUTH = new Command(List.of("pnauth"), 0);

    @ConfigComment("/register <пароль> <повтор>.")
    public Command REGISTER = new Command(List.of("reg"), 700);

    @ConfigComment("/login <пароль>.")
    public Command LOGIN = new Command(List.of("l"), 700);

    @ConfigComment("/logout: выйти и сбросить сессию.")
    public Command LOGOUT = new Command(List.of(), 10_000);

    @ConfigComment("/changepassword <старый> <новый>.")
    public Command CHANGEPASSWORD = new Command(List.of("changepass"), 3000);

    @ConfigComment("/totp: 2FA.")
    public Command TOTP = new Command(List.of("2fa"), 700);

    @ConfigComment("/unregister <пароль>: игрок сам удаляет аккаунт. Админ удаляет через /auth unregister.")
    public Command UNREGISTER = new Command(List.of("unreg"), 5000, false);

    @ConfigComment("/status: вошёл ли игрок, есть ли 2FA и привязки.")
    public Command STATUS = new Command(List.of(), 0);

    @ConfigComment("/link: привязка к VK, Telegram, Discord.")
    public Command LINK = new Command(List.of(), 700);

    @ConfigComment({
        "Ярлыки: своя команда → команда pnAuth, аргументы передаются дальше.",
        "vk: link vk создаёт /vk. Ярлык с именем занятой команды пропускается.",
    })
    public Map<String, String> SHORTCUTS = new LinkedHashMap<>(Map.of(
        "vk", "link vk",
        "tg", "link telegram",
        "telegram", "link telegram",
        "discord", "link discord"));

    public static class Command {
        public boolean ENABLED = true;

        public List<String> ALIASES = List.of();

        public Duration COOLDOWN = Duration.ZERO;

        public String PERMISSION = "";

        public Command() {
        }

        public Command(List<String> aliases, long cooldownMillis) {
            this(aliases, cooldownMillis, true);
        }

        public Command(List<String> aliases, long cooldownMillis, boolean enabled) {
            this.ALIASES = aliases;
            this.COOLDOWN = Duration.ofMillis(cooldownMillis);
            this.ENABLED = enabled;
        }
    }
}
