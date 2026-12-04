package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Collections;

/**
 * Команды игроков из {@code commands.yml}: включена ли, алиасы, кулдаун, право и ярлыки вида {@code /vk → /link vk}.
 *
 * @param commands  настройки по основному имени команды (register, login, ...)
 * @param passwordInChat можно ли писать пароль и код 2FA прямо в чат
 * @param shortcuts ярлык → команда pnAuth с аргументами, например {@code vk → link vk}
 */
public record CommandSettings(Map<String, Command> commands, Map<String, String> shortcuts, boolean passwordInChat) {
    /** Основные имена команд игроков в том порядке, в каком они регистрируются. */
    public static final List<String> NAMES =
        List.of("auth", "register", "login", "logout", "changepassword", "totp", "unregister", "status", "link");

    /**
     * Одна команда.
     *
     * @param enabled    регистрировать ли команду
     * @param aliases    другие имена команды
     * @param cooldown   сколько ждать между вызовами одним игроком; 0 — без ожидания
     * @param permission право на команду; пусто — доступна всем
     */
    public record Command(boolean enabled, List<String> aliases, Duration cooldown, String permission) {
        public Command {
            aliases = aliases == null ? List.of() : aliases.stream()
                .filter(alias -> alias != null && !alias.isBlank())
                .map(alias -> clean(alias))
                .distinct()
                .toList();
            cooldown = cooldown == null || cooldown.isNegative() ? Duration.ZERO : cooldown;
            permission = permission == null ? "" : permission.trim();
        }
    }

    /** Без ввода пароля в чат. */
    public CommandSettings(Map<String, Command> commands, Map<String, String> shortcuts) {
        this(commands, shortcuts, false);
    }

    public CommandSettings {
        Map<String, Command> all = new LinkedHashMap<>();
        for (String name : NAMES) {
            Command command = commands != null ? commands.get(name) : null;
            all.put(name, command != null ? command : DEFAULTS_MAP.get(name));
        }
        commands = Collections.unmodifiableMap(all);
        Map<String, String> cleanShortcuts = new LinkedHashMap<>();
        if (shortcuts != null) {
            shortcuts.forEach((name, target) -> {
                if (name != null && !name.isBlank() && target != null && !target.isBlank()) {
                    cleanShortcuts.put(clean(name), target.trim().replaceFirst("^/", ""));
                }
            });
        }
        shortcuts = Collections.unmodifiableMap(cleanShortcuts);
    }

    private static final Map<String, Command> DEFAULTS_MAP = Map.of(
        "auth", new Command(true, List.of("pnauth"), Duration.ZERO, ""),
        "register", new Command(true, List.of("reg"), Duration.ofMillis(700), ""),
        "login", new Command(true, List.of("l"), Duration.ofMillis(700), ""),
        "logout", new Command(true, List.of(), Duration.ofSeconds(10), ""),
        "changepassword", new Command(true, List.of("changepass"), Duration.ofSeconds(3), ""),
        "totp", new Command(true, List.of("2fa"), Duration.ofMillis(700), ""),
        "unregister", new Command(false, List.of("unreg"), Duration.ofSeconds(5), ""),
        "status", new Command(true, List.of(), Duration.ZERO, ""),
        "link", new Command(true, List.of(), Duration.ofMillis(700), "")
    );

    public static final CommandSettings DEFAULTS = new CommandSettings(DEFAULTS_MAP,
        Map.of("vk", "link vk", "tg", "link telegram", "telegram", "link telegram", "discord", "link discord"));

    /** Без кулдаунов и ярлыков: только имена и алиасы по умолчанию. */
    public static final CommandSettings PLAIN = new CommandSettings(plainCommands(), Map.of());

    private static Map<String, Command> plainCommands() {
        Map<String, Command> result = new LinkedHashMap<>();
        DEFAULTS_MAP.forEach((name, command) -> result.put(name, new Command(true, command.aliases(), Duration.ZERO, "")));
        return result;
    }

    public Command command(String name) {
        return commands.get(name);
    }

    /** Основное имя команды по любому её имени или алиасу; пусто, если это не команда pnAuth. */
    public Optional<String> canonical(String alias) {
        String name = clean(alias);
        if (commands.containsKey(name)) {
            return Optional.of(name);
        }
        for (Map.Entry<String, Command> entry : commands.entrySet()) {
            if (entry.getValue().aliases().contains(name)) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    /** Все имена и алиасы команды. */
    public List<String> namesOf(String name) {
        List<String> result = new ArrayList<>();
        result.add(name);
        Command command = commands.get(name);
        if (command != null) {
            result.addAll(command.aliases());
        }
        return result;
    }

    private static String clean(String value) {
        String text = value.trim().toLowerCase(Locale.ROOT);
        return text.startsWith("/") ? text.substring(1) : text;
    }
}
