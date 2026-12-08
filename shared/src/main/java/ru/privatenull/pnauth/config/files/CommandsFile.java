package ru.privatenull.pnauth.config.files;

import java.util.Optional;
import java.util.Locale;
import java.util.ArrayList;
import org.pnfolder.pnlibrary.api.audience.Access;
import org.pnfolder.pnlibrary.api.config.ConfigComment;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Файл {@code файле команды}: команды игроков и ярлыки. */
@ConfigComment({
    "pnAuth: команды.",
    "У каждой команды:",
    "  enabled    — false: команды нет на сервере;",
    "  aliases    — другие имена, без слеша;",
    "  cooldown   — сколько ждать между вызовами одним игроком, 0s — без ожидания;",
    "  access     — кто может: TRUE все (кроме тех, кому право запрещено явно), FALSE никто,",
    "               PERMISSION только с правом pnauth.command.<команда>; само право не меняется.",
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

    @ConfigComment("/premium: вход по лицензии.")
    public Command PREMIUM = new Command(List.of(), 3000);

    @ConfigComment({
        "Ярлыки: своя команда → команда pnAuth, аргументы передаются дальше.",
        "vk: link vk создаёт /vk. Ярлык с именем занятой команды пропускается.",
        "Можно вести и на чужую команду: survival: server survival. Такой ярлык работает только после входа,",
        "от имени игрока и с его правами. На прокси выполняются только команды прокси, на Paper — любые.",
    })
    public Map<String, String> SHORTCUTS = new LinkedHashMap<>(Map.of(
        "vk", "link vk",
        "tg", "link telegram",
        "telegram", "link telegram",
        "discord", "link discord"));

    /** Основные имена команд игроков в том порядке, в каком они регистрируются. */
    public static final List<String> NAMES =
        List.of("auth", "register", "login", "logout", "changepassword", "totp", "unregister", "status", "link", "premium");

    public Command command(String name) {
        return switch (name) {
            case "auth" -> AUTH;
            case "register" -> REGISTER;
            case "login" -> LOGIN;
            case "logout" -> LOGOUT;
            case "changepassword" -> CHANGEPASSWORD;
            case "totp" -> TOTP;
            case "unregister" -> UNREGISTER;
            case "status" -> STATUS;
            case "link" -> LINK;
            case "premium" -> PREMIUM;
            default -> null;
        };
    }

    /** Основное имя команды по любому её имени или алиасу; пусто, если это не команда pnAuth. */
    public Optional<String> canonical(String alias) {
        String name = clean(alias);
        if (NAMES.contains(name)) {
            return Optional.of(name);
        }
        return NAMES.stream().filter(command -> command(command).aliases().contains(name)).findFirst();
    }

    /** Все имена и алиасы команды. */
    public List<String> namesOf(String name) {
        List<String> result = new ArrayList<>();
        result.add(name);
        Command command = command(name);
        if (command != null) {
            result.addAll(command.aliases());
        }
        return result;
    }

    /** Ярлыки без слеша и пустых записей. */
    public Map<String, String> shortcuts() {
        Map<String, String> result = new LinkedHashMap<>();
        if (SHORTCUTS != null) {
            SHORTCUTS.forEach((name, target) -> {
                if (name != null && !name.isBlank() && target != null && !target.isBlank()) {
                    result.put(clean(name), target.trim().replaceFirst("^/", ""));
                }
            });
        }
        return result;
    }

    /** Все команды без кулдаунов, прав и ярлыков: только имена и алиасы по умолчанию. */
    public static CommandsFile plain() {
        CommandsFile file = new CommandsFile();
        for (String name : NAMES) {
            file.command(name).ENABLED = true;
            file.command(name).COOLDOWN = Duration.ZERO;
        }
        file.SHORTCUTS = new LinkedHashMap<>();
        return file;
    }

    public static String clean(String value) {
        String text = value.trim().toLowerCase(Locale.ROOT);
        return text.startsWith("/") ? text.substring(1) : text;
    }

    public static class Command {
        @ConfigComment("false — команды нет на сервере.")
        public boolean ENABLED = true;

        @ConfigComment({
            "Другие имена команды, без слеша.",
            "Пример:",
            "aliases:",
            "  - signin",
            "  - enter",
            "Пусто: []",
        })
        public List<String> ALIASES = List.of();

        @ConfigComment("Пауза между вызовами одним игроком. 0s — без паузы.")
        public Duration COOLDOWN = Duration.ZERO;

        @ConfigComment({
            "Кто может вызвать команду:",
            "TRUE — все.",
            "FALSE — никто.",
            "PERMISSION — только с правом pnauth.command.<имя команды>.",
        })
        public Access ACCESS = Access.TRUE;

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

        public List<String> aliases() {
            return ALIASES == null ? List.of() : ALIASES.stream()
                .filter(alias -> alias != null && !alias.isBlank())
                .map(CommandsFile::clean)
                .distinct()
                .toList();
        }

        public Duration cooldown() {
            return COOLDOWN == null || COOLDOWN.isNegative() ? Duration.ZERO : COOLDOWN;
        }

        public Access access() {
            return ACCESS == null ? Access.TRUE : ACCESS;
        }
    }
}
