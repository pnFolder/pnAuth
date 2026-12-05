package ru.privatenull.pnauth.config.legacy;

import ru.privatenull.pnauth.config.ConfigLayout;
import ru.privatenull.pnauth.config.texts.MessageLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.Comparator;
import java.util.Locale;
import org.pnfolder.pnlibrary.api.config.ConfigComment;
import org.pnfolder.pnlibrary.api.config.ConfigKey;
import ru.privatenull.pnauth.config.files.CommandsFile;
import ru.privatenull.pnauth.config.files.DatabaseFile;
import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.config.files.MainFile;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.config.files.NetworkFile;
import ru.privatenull.pnauth.config.files.PaperFile;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.config.files.ServersFile;

/**
 * Переносит раскладку до 2026-12 (папки security/, methods/, messengers/, network/, system/ и тексты в секциях
 * {@code texts:}) в нынешнюю: файлы из {@link ConfigLayout#FILES} и тексты в {@link MessageLayout#FOLDER}.
 *
 * <p>Значения переносятся по таблице «старый файл и ключ → новый файл и ключ», время из чисел становится
 * записью с единицей ({@code 60} в {@code lockout-seconds} → {@code 60s}). Старые файлы уезжают в
 * {@link #OLD_FOLDER} с той же дорожкой. Если новый файл уже есть, в нём остаётся то, что в нём записано,
 * перенесённое только дописывается.
 */
public final class ConfigRelayout {
    public static final String OLD_FOLDER = "old-config";

    /** Как перевести старое значение. */
    private enum Conv {
        SAME, MILLIS, SECONDS, MINUTES, HOURS, ROUTE
    }

    private record Move(String oldFile, String oldKey, String newFile, String newKey, Conv conv) {
    }

    private static final String MAIN = ConfigLayout.MAIN;
    private static final String SEC = ConfigLayout.SECURITY;
    private static final String MET = ConfigLayout.METHODS;
    private static final String MSG = ConfigLayout.MESSENGERS;
    private static final String NET = ConfigLayout.NETWORK;

    /** Файлы, которых в новой раскладке нет совсем. */
    private static final List<String> OLD_ONLY = List.of(
        "system/formats.yml", "system/logs.yml", "system/admin.yml",
        "messengers/link.yml", "messengers/telegram.yml", "messengers/vk.yml", "messengers/discord.yml",
        "network/proxy.yml", "network/cluster.yml", "network/limbo.yml",
        "security/password.yml", "security/login.yml", "security/hashing.yml", "security/accounts.yml",
        "security/nickname.yml", "methods/session.yml", "methods/premium.yml", "methods/totp.yml",
        "methods/captcha.yml");

    private static final List<String> BOTS = List.of("telegram", "vk", "discord");

    private static final List<String> COMMANDS =
        List.of("auth", "register", "login", "logout", "changepassword", "totp", "unregister", "status", "link");

    private static final List<Move> MOVES = moves();

    private ConfigRelayout() {
    }

    private static List<Move> moves() {
        List<Move> m = new ArrayList<>();
        // config.yml прошлой раскладки
        m.add(new Move(MAIN, "locale", MAIN, "locale", Conv.SAME));
        m.add(new Move(MAIN, "messages.format", MAIN, "text-format", Conv.SAME));
        m.add(new Move(MAIN, "access.block-chat", MAIN, "before-login.block-chat", Conv.SAME));
        m.add(new Move(MAIN, "access.block-horizontal-movement", MAIN, "before-login.block-movement", Conv.SAME));
        m.add(new Move(MAIN, "access.unauthenticated-commands", MAIN, "before-login.allowed-commands", Conv.SAME));
        m.add(new Move(MAIN, "ui.dialogs", MAIN, "interface.dialogs", Conv.SAME));
        m.add(new Move(MAIN, "ui.title", MAIN, "interface.title", Conv.SAME));
        m.add(new Move(MAIN, "ui.actionbar", MAIN, "interface.actionbar", Conv.SAME));
        m.add(new Move(MAIN, "ui.bossbar", MAIN, "interface.bossbar", Conv.SAME));
        m.add(new Move(MAIN, "paper.teleport", ConfigLayout.PAPER, "waiting-point", Conv.SAME));
        m.add(new Move(MAIN, "paper.success-teleport.delay-millis", ConfigLayout.PAPER, "after-login.delay", Conv.MILLIS));
        for (String key : List.of("destination", "world", "x", "y", "z", "yaw", "pitch")) {
            m.add(new Move(MAIN, "paper.success-teleport." + key, ConfigLayout.PAPER, "after-login." + key, Conv.SAME));
        }
        m.add(new Move(MAIN, "paper.restrictions", ConfigLayout.PAPER, "block", Conv.SAME));
        // system/
        m.add(new Move("system/formats.yml", "date", MAIN, "formats.date", Conv.SAME));
        m.add(new Move("system/formats.yml", "duration-style", MAIN, "formats.duration", Conv.SAME));
        m.add(new Move("system/formats.yml", "list", MAIN, "formats.list", Conv.SAME));
        m.add(new Move("system/formats.yml", "ghast", MAIN, "interface.ghast", Conv.SAME));
        m.add(new Move("system/logs.yml", "folder", MAIN, "logs.folder", Conv.SAME));
        m.add(new Move("system/logs.yml", "rotate-megabytes", MAIN, "logs.rotate-size-mb", Conv.SAME));
        for (String part : List.of("registrations", "logins", "password-changes")) {
            m.add(new Move("system/logs.yml", part, MAIN, "logs." + part, Conv.SAME));
        }
        // commands.yml
        for (String command : COMMANDS) {
            String file = ConfigLayout.COMMANDS;
            m.add(new Move(file, command + ".enabled", file, command + ".enabled", Conv.SAME));
            m.add(new Move(file, command + ".aliases", file, command + ".aliases", Conv.SAME));
            m.add(new Move(file, command + ".cooldown-millis", file, command + ".cooldown", Conv.MILLIS));
            m.add(new Move(file, command + ".permission", file, command + ".permission", Conv.SAME));
        }
        m.add(new Move(ConfigLayout.COMMANDS, "shortcuts", ConfigLayout.COMMANDS, "shortcuts", Conv.SAME));
        m.add(new Move(ConfigLayout.COMMANDS, "password-in-chat", MAIN, "login.password-in-chat", Conv.SAME));
        // database.yml
        String db = ConfigLayout.DATABASE;
        for (String key : List.of("type", "file", "url")) {
            m.add(new Move(db, key, db, key, Conv.SAME));
        }
        m.add(new Move(db, "backup.automatic", db, "backup.enabled", Conv.SAME));
        m.add(new Move(db, "backup.interval-hours", db, "backup.every", Conv.HOURS));
        m.add(new Move(db, "backup.keep", db, "backup.keep", Conv.SAME));
        m.add(new Move(db, "backup.folder", db, "backup.folder", Conv.SAME));
        // servers.yml
        String sv = ConfigLayout.SERVERS;
        for (String key : List.of("auth", "backend", "require-auth-before-server", "forced-hosts")) {
            m.add(new Move(sv, key, sv, key, Conv.SAME));
        }
        m.add(new Move(sv, "balancer-mode", sv, "balancer", Conv.SAME));
        // messengers/link.yml
        m.add(new Move("messengers/link.yml", "remind", MSG, "link.remind", Conv.SAME));
        m.add(new Move("messengers/link.yml", "remind-delay-seconds", MSG, "link.remind-after", Conv.SECONDS));
        m.add(new Move("messengers/link.yml", "require-link-servers", MSG, "link.required-on-servers", Conv.SAME));
        m.add(new Move("messengers/link.yml", "require-link-bypass-permission", MSG, "link.bypass-permission", Conv.SAME));
        // боты
        for (String bot : BOTS) {
            String file = "messengers/" + bot + ".yml";
            for (String key : List.of("enabled", "token", "api-url", "group-id", "api-version")) {
                m.add(new Move(file, key, MSG, bot + "." + key, Conv.SAME));
            }
            m.add(new Move(file, "max-accounts-per-chat", MSG, bot + ".max-accounts", Conv.SAME));
            m.add(new Move(file, "link-code-minutes", MSG, bot + ".code-lifetime", Conv.MINUTES));
            m.add(new Move(file, "login-timeout-seconds", MSG, bot + ".login-timeout", Conv.SECONDS));
            m.add(new Move(file, "texts", MessageLayout.FOLDER + bot + ".yml", "messages", Conv.SAME));
            m.add(new Move(file, "buttons", MessageLayout.FOLDER + bot + ".yml", "buttons", Conv.SAME));
        }
        // network/
        m.add(new Move("network/proxy.yml", "proxy", NET, "proxy.address", Conv.SAME));
        for (String service : List.of("telegram", "discord", "vk", "leak-check", "hub", "downloads")) {
            m.add(new Move("network/proxy.yml", "services." + service, NET, "proxy.services." + service, Conv.ROUTE));
        }
        m.add(new Move("network/proxy.yml", "connect-timeout-seconds", NET, "proxy.timeout", Conv.SECONDS));
        m.add(new Move("network/proxy.yml", "proxy-headers", NET, "proxy.headers", Conv.SAME));
        m.add(new Move("network/cluster.yml", "mode", NET, "cluster.mode", Conv.SAME));
        m.add(new Move("network/cluster.yml", "node-id", NET, "cluster.node-id", Conv.SAME));
        m.add(new Move("network/cluster.yml", "redis", NET, "cluster.redis", Conv.SAME));
        for (String key : List.of("url", "client-id", "client-secret")) {
            m.add(new Move("network/cluster.yml", "hub." + key, NET, "cluster.hub." + key, Conv.SAME));
        }
        m.add(new Move("network/cluster.yml", "hub.connect-timeout-millis", NET, "cluster.hub.timeout", Conv.MILLIS));
        // security/
        String pw = "security/password.yml";
        for (String key : List.of("min-length", "max-length", "repeat-on-register", "forbid-username", "forbid-common",
            "forbid-only-digits", "min-digits", "min-letters", "forbidden-words")) {
            m.add(new Move(pw, key, SEC, "password." + key, Conv.SAME));
        }
        m.add(new Move(pw, "check-leaked", SEC, "password.leaks.check-on-register", Conv.SAME));
        m.add(new Move(pw, "warn-leaked-on-login", SEC, "password.leaks.warn-on-login", Conv.SAME));
        m.add(new Move(pw, "leak-min-count", SEC, "password.leaks.min-count", Conv.SAME));
        m.add(new Move(pw, "leak-check-url", SEC, "password.leaks.url", Conv.SAME));
        m.add(new Move(pw, "leak-fallback-url", SEC, "password.leaks.fallback-url", Conv.SAME));
        m.add(new Move(pw, "leak-check-timeout-millis", SEC, "password.leaks.timeout", Conv.MILLIS));
        m.add(new Move(pw, "leak-cache-size", SEC, "password.leaks.cache-size", Conv.SAME));
        String lg = "security/login.yml";
        m.add(new Move(lg, "max-attempts", SEC, "attempts.max", Conv.SAME));
        m.add(new Move(lg, "lockout-seconds", SEC, "attempts.lockout", Conv.SECONDS));
        m.add(new Move(lg, "ban-on-failed-login", SEC, "attempts.ip-ban", Conv.SAME));
        m.add(new Move(lg, "ban-seconds", SEC, "attempts.ip-ban-time", Conv.SECONDS));
        m.add(new Move(lg, "rejoin-delay-seconds", SEC, "rejoin-delay.after-failed-login", Conv.SECONDS));
        m.add(new Move(lg, "rejoin-delay-after-play-seconds", SEC, "rejoin-delay.after-play", Conv.SECONDS));
        String hs = "security/hashing.yml";
        for (String key : List.of("algorithm", "pbkdf2-iterations", "bcrypt-cost")) {
            m.add(new Move(hs, key, SEC, "hashing." + key, Conv.SAME));
        }
        m.add(new Move(hs, "argon2-iterations", SEC, "hashing.argon2.iterations", Conv.SAME));
        m.add(new Move(hs, "argon2-memory-kb", SEC, "hashing.argon2.memory-kb", Conv.SAME));
        m.add(new Move(hs, "argon2-parallelism", SEC, "hashing.argon2.parallelism", Conv.SAME));
        String ac = "security/accounts.yml";
        m.add(new Move(ac, "max-online-accounts-per-ip", SEC, "accounts-per-ip.max-online", Conv.SAME));
        m.add(new Move(ac, "max-registered-accounts-per-ip", SEC, "accounts-per-ip.max-registered", Conv.SAME));
        m.add(new Move(ac, "recent-days", SEC, "accounts-per-ip.recent-days", Conv.SAME));
        m.add(new Move(ac, "excluded-ips", SEC, "accounts-per-ip.ignore-ips", Conv.SAME));
        m.add(new Move(ac, "show-account-names", SEC, "accounts-per-ip.show-names", Conv.SAME));
        m.add(new Move(ac, "notify-admins", SEC, "accounts-per-ip.alerts.enabled", Conv.SAME));
        m.add(new Move(ac, "notify-from", SEC, "accounts-per-ip.alerts.from", Conv.SAME));
        m.add(new Move(ac, "notify-on-register", SEC, "accounts-per-ip.alerts.on-register", Conv.SAME));
        m.add(new Move(ac, "notify-on-refused", SEC, "accounts-per-ip.alerts.on-refused", Conv.SAME));
        String nk = "security/nickname.yml";
        m.add(new Move(nk, "username-pattern", SEC, "nickname.pattern", Conv.SAME));
        m.add(new Move(nk, "check-on-join", SEC, "nickname.check-on-join", Conv.SAME));
        m.add(new Move(nk, "require-original-case", SEC, "nickname.require-original-case", Conv.SAME));
        // methods/
        String ss = "methods/session.yml";
        m.add(new Move(ss, "restore-on-same-ip", MET, "session.enabled", Conv.SAME));
        m.add(new Move(ss, "lifetime-minutes", MET, "session.lifetime", Conv.MINUTES));
        m.add(new Move(ss, "disabled-ips", MET, "session.ignore-ips", Conv.SAME));
        for (String key : List.of("enabled", "version", "brand", "language", "view-distance", "main-hand", "skin-parts",
            "address", "allowed-differences", "notify-player")) {
            m.add(new Move(ss, "client." + key, MET, "session.client." + key, Conv.SAME));
        }
        m.add(new Move(ss, "client.wait-seconds", MET, "session.client.wait", Conv.SECONDS));
        m.add(new Move(ss, "timeout-seconds", MAIN, "login.timeout", Conv.SECONDS));
        m.add(new Move(ss, "register-timeout-seconds", MAIN, "login.register-timeout", Conv.SECONDS));
        m.add(new Move(ss, "reminder-seconds", MAIN, "login.remind-every", Conv.SECONDS));
        m.add(new Move("methods/premium.yml", "enabled", MET, "premium.enabled", Conv.SAME));
        String tp = "methods/totp.yml";
        for (String key : List.of("enabled", "max-attempts", "issuer", "recovery-codes")) {
            m.add(new Move(tp, key, MET, "totp." + key, Conv.SAME));
        }
        m.add(new Move(tp, "lockout-seconds", MET, "totp.lockout", Conv.SECONDS));
        m.add(new Move(tp, "setup-lifetime-seconds", MET, "totp.setup-time", Conv.SECONDS));
        String cp = "methods/captcha.yml";
        m.add(new Move(cp, "enabled", MET, "captcha.enabled", Conv.SAME));
        m.add(new Move(cp, "modes", MET, "captcha.modes", Conv.SAME));
        m.add(new Move(cp, "protection.answer-seconds", MET, "captcha.answer-time", Conv.SECONDS));
        for (String key : List.of("enabled", "max-failures", "free-rerolls")) {
            m.add(new Move(cp, "protection." + key, MET, "captcha.protection." + key, Conv.SAME));
        }
        m.add(new Move(cp, "protection.window-minutes", MET, "captcha.protection.window", Conv.MINUTES));
        m.add(new Move(cp, "protection.block-seconds", MET, "captcha.protection.block-times", Conv.SECONDS));
        m.add(new Move(cp, "protection.forget-hours", MET, "captcha.protection.forget-after", Conv.HOURS));
        m.add(new Move(cp, "protection.exempt-ips", MET, "captcha.protection.ignore-ips", Conv.SAME));
        m.add(new Move(cp, "map", MET, "captcha.map", Conv.SAME));
        m.add(new Move(cp, "types", MET, "captcha.chat.tasks", Conv.SAME));
        m.add(new Move(cp, "styles", MET, "captcha.chat.styles", Conv.SAME));
        // network/limbo.yml переезжает целиком
        m.add(new Move("network/limbo.yml", "", ConfigLayout.LIMBO, "", Conv.SAME));
        return List.copyOf(m);
    }

    /** Есть ли в папке что-то от прошлой раскладки. */
    public static boolean oldLayout(Path folder) throws IOException {
        for (String file : OLD_ONLY) {
            if (Files.isRegularFile(folder.resolve(file))) {
                return true;
            }
        }
        if (hasOldMessages(folder)) {
            return true;
        }
        return oldMain(LegacyConfigSplit.read(folder.resolve(MAIN)))
            || oldCommands(LegacyConfigSplit.read(folder.resolve(ConfigLayout.COMMANDS)))
            || oldDatabase(LegacyConfigSplit.read(folder.resolve(ConfigLayout.DATABASE)))
            || oldServers(LegacyConfigSplit.read(folder.resolve(ConfigLayout.SERVERS)));
    }

    private static boolean hasOldMessages(Path folder) throws IOException {
        Path messages = folder.resolve("messages");
        if (!Files.isDirectory(messages)) {
            return false;
        }
        try (Stream<Path> files = Files.list(messages)) {
            return files.anyMatch(file -> file.getFileName().toString().matches("messages_.*\\.yml"));
        }
    }

    /** Ключи, которых в новом config.yml нет: по ним видно, что файл прошлой раскладки (или единый 1.3.3). */
    private static boolean oldMain(Map<String, Object> root) {
        return Stream.of("config-version", "messages", "access", "ui", "paper", "texts", "database", "servers",
            "security", "features", "limits", "validation", "cluster", "limbo").anyMatch(root::containsKey);
    }

    private static boolean oldCommands(Map<String, Object> root) {
        return root.containsKey("password-in-chat") || root.containsKey("texts")
            || COMMANDS.stream().anyMatch(name -> root.get(name) instanceof Map<?, ?> c && c.containsKey("cooldown-millis"));
    }

    private static boolean oldDatabase(Map<String, Object> root) {
        return Stream.of("mysql", "postgresql", "username", "password", "texts").anyMatch(root::containsKey)
            || root.get("backup") instanceof Map<?, ?> backup && backup.containsKey("automatic");
    }

    private static boolean oldServers(Map<String, Object> root) {
        return root.containsKey("balancer-mode") || root.containsKey("texts");
    }

    /** Переносит всё и возвращает новые файлы, в которые что-то записано. */
    public static List<String> run(Path folder) throws IOException {
        Map<String, Map<String, Object>> old = new LinkedHashMap<>();
        List<String> oldFiles = new ArrayList<>(OLD_ONLY);
        Map<String, Object> main = LegacyConfigSplit.read(folder.resolve(MAIN));
        if (oldMain(main)) {
            oldFiles.add(MAIN);
        }
        if (oldCommands(LegacyConfigSplit.read(folder.resolve(ConfigLayout.COMMANDS)))) {
            oldFiles.add(ConfigLayout.COMMANDS);
        }
        if (oldDatabase(LegacyConfigSplit.read(folder.resolve(ConfigLayout.DATABASE)))) {
            oldFiles.add(ConfigLayout.DATABASE);
        }
        if (oldServers(LegacyConfigSplit.read(folder.resolve(ConfigLayout.SERVERS)))) {
            oldFiles.add(ConfigLayout.SERVERS);
        }
        for (String file : oldFiles) {
            if (Files.isRegularFile(folder.resolve(file))) {
                Map<String, Object> content = LegacyConfigSplit.read(folder.resolve(file));
                content.remove("_config-version");
                old.put(file, content);
            }
        }

        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        for (Move move : MOVES) {
            Map<String, Object> source = old.get(move.oldFile());
            if (source == null) {
                continue;
            }
            Object value = move.oldKey().isEmpty() ? source : get(source, move.oldKey());
            if (value == null) {
                continue;
            }
            if (ConfigLayout.PAPER.equals(move.newFile()) && defaultPaper(old.get(MAIN))) {
                continue;
            }
            Map<String, Object> target = out.computeIfAbsent(move.newFile(), name -> new LinkedHashMap<>());
            Object converted = convert(value, move.conv());
            if (move.newKey().isEmpty() && converted instanceof Map<?, ?> whole) {
                target.putAll(LegacyConfigSplit.copy(whole));
            } else {
                put(target, move.newKey(), converted);
            }
        }
        // database.yml: логин и пароль JDBC и блок mysql или postgresql → один connection
        Map<String, Object> database = old.get(ConfigLayout.DATABASE);
        if (database != null) {
            Map<String, Object> connection = connection(database);
            if (!connection.isEmpty()) {
                out.computeIfAbsent(ConfigLayout.DATABASE, name -> new LinkedHashMap<>()).put("connection", connection);
            }
        }
        // тексты всех старых файлов
        for (Map.Entry<String, Map<String, Object>> file : old.entrySet()) {
            if (file.getKey().startsWith("messengers/") && BOTS.stream().anyMatch(b -> file.getKey().endsWith(b + ".yml"))) {
                continue;
            }
            if (file.getValue().get("texts") instanceof Map<?, ?> texts) {
                Map<String, Object> flat = new LinkedHashMap<>();
                MessageLayout.flatten("", texts, flat);
                flat.forEach((key, value) -> {
                    String name = MessageLayout.renamed(key);
                    // Прежний стандартный подзаголовок проверки не переносим: вместо него анимированный.
                    if ("screen.processing.subtitle".equals(name) && value instanceof String text
                        && (text.contains("Секунду, проверяем") || text.contains("Please wait a moment"))) {
                        return;
                    }
                    // Список админ-команд собирает pnAuth: старая копия скрыла бы новые команды.
                    if (name.startsWith("admin-help") || name.startsWith("admin_help")) {
                        return;
                    }
                    Map<String, Object> target = out.computeIfAbsent(MessageLayout.fileOf(name), n -> new LinkedHashMap<>());
                    if (value instanceof String) {
                        MessageLayout.nest(target, name, value);
                    } else {
                        put(target, name, value);
                    }
                });
            }
        }

        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        for (String file : old.keySet()) {
            moveAway(folder, file, stamp);
        }
        for (String leftover : List.of("config.yml.before-split", "config.yml.before-titles", "methods/captcha.yml.old")) {
            if (Files.exists(folder.resolve(leftover))) {
                moveAway(folder, leftover, stamp);
            }
        }
        moveLeftovers(folder, stamp);

        List<String> written = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> file : out.entrySet()) {
            Path target = folder.resolve(file.getKey());
            Map<String, Object> merged = fill(LegacyConfigSplit.read(target), file.getValue());
            Class<?> type = TYPES.get(file.getKey());
            if (type != null) {
                // Полный файл: иначе pnLibrary допишет недостающие разделы не на свои места.
                merged = ordered(fillDefaults(merged, defaults(type), type), type);
            }
            Files.createDirectories(target.getParent());
            LegacyConfigSplit.atomicWrite(target, LegacyConfigSplit.dumper().dump(merged));
            written.add(file.getKey());
        }
        return written;
    }

    private static Map<String, Object> connection(Map<String, Object> database) {
        String type = String.valueOf(database.getOrDefault("type", "SQLITE")).trim().toUpperCase(Locale.ROOT);
        Map<String, Object> result = new LinkedHashMap<>();
        Object block = database.get("POSTGRESQL".equals(type) ? "postgresql" : "mysql");
        if (block instanceof Map<?, ?> values) {
            for (String key : List.of("host", "port", "database", "username", "password")) {
                if (values.get(key) != null) {
                    result.put(key, values.get(key));
                }
            }
            if (values.get("use-ssl") != null) {
                result.put("ssl", values.get("use-ssl"));
            }
            if (values.get("server-timezone") != null) {
                result.put("timezone", values.get("server-timezone"));
            }
        }
        if ("JDBC".equals(type)) {
            for (String key : List.of("username", "password")) {
                if (database.get(key) != null && !String.valueOf(database.get(key)).isEmpty()) {
                    result.put(key, database.get(key));
                }
            }
        }
        return result;
    }

    /** Старые значения Paper по умолчанию на прокси не нужны: paper.yml там не создаётся. */
    private static boolean defaultPaper(Map<String, Object> main) {
        if (main == null || !(main.get("paper") instanceof Map<?, ?> paper)) {
            return true;
        }
        Object teleport = get(LegacyConfigSplit.copy(paper), "teleport.enabled");
        Object destination = get(LegacyConfigSplit.copy(paper), "success-teleport.destination");
        boolean restrictionsDefault = !(paper.get("restrictions") instanceof Map<?, ?> r)
            || r.values().stream().allMatch(Boolean.TRUE::equals);
        return !Boolean.TRUE.equals(teleport) && (destination == null || "ORIGINAL".equals(String.valueOf(destination)))
            && restrictionsDefault;
    }

    private static Object convert(Object value, Conv conv) {
        if (value instanceof List<?> list && conv != Conv.SAME && conv != Conv.ROUTE) {
            return list.stream().map(item -> convert(item, conv)).toList();
        }
        return switch (conv) {
            case SAME -> value;
            case ROUTE -> route(value);
            case MILLIS -> withUnit(value, "ms");
            case SECONDS -> withUnit(value, "s");
            case MINUTES -> withUnit(value, "m");
            case HOURS -> withUnit(value, "h");
        };
    }

    /** Число в старой единице → короткая запись, как её пишет pnLibrary: 60 секунд → {@code 1m}, 3000 мс → {@code 3s}. */
    private static Object withUnit(Object value, String unit) {
        if (!(value instanceof Number number)) {
            return value;
        }
        long amount = Math.max(0, number.longValue());
        Duration duration = switch (unit) {
            case "ms" -> Duration.ofMillis(amount);
            case "s" -> Duration.ofSeconds(amount);
            case "m" -> Duration.ofMinutes(amount);
            default -> Duration.ofHours(amount);
        };
        return shortDuration(duration);
    }

    /** Та же запись, что у сериализатора Duration в pnLibrary: {@code 1d2h}, {@code 1m30s}, {@code 700ms}, {@code 0s}. */
    static String shortDuration(Duration value) {
        long millis = value.toMillis();
        if (millis <= 0) {
            return "0s";
        }
        StringBuilder out = new StringBuilder();
        long[] sizes = {86_400_000L, 3_600_000L, 60_000L, 1_000L, 1L};
        String[] units = {"d", "h", "m", "s", "ms"};
        for (int i = 0; i < sizes.length; i++) {
            long part = millis / sizes[i];
            if (part > 0) {
                out.append(part).append(units[i]);
                millis -= part * sizes[i];
            }
        }
        return out.toString();
    }

    /** Классы файлов настроек: по ним перенесённый файл получает тот же порядок ключей, что и новый. */
    private static final Map<String, Class<?>> TYPES = Map.ofEntries(
        Map.entry(ConfigLayout.MAIN, MainFile.class),
        Map.entry(ConfigLayout.DATABASE, DatabaseFile.class),
        Map.entry(ConfigLayout.SERVERS, ServersFile.class),
        Map.entry(ConfigLayout.COMMANDS, CommandsFile.class),
        Map.entry(ConfigLayout.SECURITY, SecurityFile.class),
        Map.entry(ConfigLayout.METHODS, LoginMethodsFile.class),
        Map.entry(ConfigLayout.MESSENGERS, MessengersFile.class),
        Map.entry(ConfigLayout.NETWORK, NetworkFile.class),
        Map.entry(ConfigLayout.LIMBO, LimboFile.class),
        Map.entry(ConfigLayout.PAPER, PaperFile.class));

    /**
     * pnLibrary дописывает шапку в уже существующий файл без пустой строки после неё. После переноса эта строка
     * ставится здесь, чтобы файл выглядел так же, как созданный с нуля.
     */
    public static void spaceHeader(Path folder, String file) throws IOException {
        Class<?> type = TYPES.get(file);
        Path path = folder.resolve(file);
        if (type == null || !Files.isRegularFile(path)) {
            return;
        }
        String header = header(type);
        if (header.isEmpty()) {
            return;
        }
        String block = header.substring(0, header.length() - 1);
        String content = Files.readString(path).replace("\r\n", "\n");
        if (content.startsWith(block) && !content.startsWith(header)) {
            Files.writeString(path, header + content.substring(block.length()));
        }
    }

    /**
     * Дописывает недостающие ключи по умолчанию. Внутрь заходит только в разделы-классы: свободные карты
     * ({@code shortcuts}, {@code forced-hosts}, {@code headers}) остаются как у админа, удалённый ярлык не вернётся.
     */
    static Map<String, Object> fillDefaults(Map<String, Object> map, Map<String, Object> defaults, Class<?> type) {
        Map<String, Object> result = new LinkedHashMap<>(map);
        Map<String, Field> byName = new LinkedHashMap<>();
        for (Field field : fields(type)) {
            ConfigKey key =
                field.getAnnotation(ConfigKey.class);
            byName.put(key != null ? key.value() : kebab(field.getName()), field);
        }
        defaults.forEach((name, value) -> {
            Object current = result.get(name);
            Field field = byName.get(name);
            if (current == null) {
                result.put(name, value);
            } else if (field != null && nestedType(field.getType())
                && current instanceof Map<?, ?> a && value instanceof Map<?, ?> b) {
                result.put(name, fillDefaults(LegacyConfigSplit.copy(a), LegacyConfigSplit.copy(b), field.getType()));
            }
        });
        return result;
    }

    /** Значения по умолчанию файла настроек как обычная карта: так их пишет и pnLibrary. */
    static Map<String, Object> defaults(Class<?> type) {
        try {
            Object value = plain(type.getDeclaredConstructor().newInstance());
            return value instanceof Map<?, ?> map ? LegacyConfigSplit.copy(map) : new LinkedHashMap<>();
        } catch (ReflectiveOperationException error) {
            return new LinkedHashMap<>();
        }
    }

    private static Object plain(Object value) throws IllegalAccessException {
        if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof Enum<?> constant) {
            return constant.name();
        }
        if (value instanceof Duration duration) {
            return shortDuration(duration);
        }
        if (value instanceof List<?> list) {
            List<Object> result = new ArrayList<>();
            for (Object item : list) {
                result.add(plain(item));
            }
            return result;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                result.put(String.valueOf(entry.getKey()), plain(entry.getValue()));
            }
            return result;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Field field : fields(value.getClass())) {
            ConfigKey key =
                field.getAnnotation(ConfigKey.class);
            result.put(key != null ? key.value() : kebab(field.getName()), plain(field.get(value)));
        }
        return result;
    }

    /** Шапка файла из {@code @ConfigComment} класса и пустая строка после неё, как у нового файла. */
    private static String header(Class<?> type) {
        ConfigComment comment =
            type.getAnnotation(ConfigComment.class);
        if (comment == null || comment.value().length == 0) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String line : comment.value()) {
            out.append(line.isEmpty() ? "#" : "# " + line).append('\n');
        }
        return out.append('\n').toString();
    }

    /** Поля класса по порядку объявления, сначала поля родителя. */
    private static List<Field> fields(Class<?> type) {
        List<Field> result = new ArrayList<>();
        if (type.getSuperclass() != null && type.getSuperclass() != Object.class) {
            result.addAll(fields(type.getSuperclass()));
        }
        for (Field field : type.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (Modifier.isPublic(modifiers) && !Modifier.isStatic(modifiers)) {
                result.add(field);
            }
        }
        return result;
    }

    /** Ключи по порядку полей класса; ключи, которых в классе нет, остаются в конце как были. */
    static Map<String, Object> ordered(Map<String, Object> map, Class<?> type) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Field field : fields(type)) {
            ConfigKey key =
                field.getAnnotation(ConfigKey.class);
            String name = key != null ? key.value() : kebab(field.getName());
            if (!map.containsKey(name)) {
                continue;
            }
            Object value = map.get(name);
            if (value instanceof Map<?, ?> nested && nestedType(field.getType())) {
                value = ordered(LegacyConfigSplit.copy(nested), field.getType());
            }
            result.put(name, value);
        }
        map.forEach(result::putIfAbsent);
        return result;
    }

    private static boolean nestedType(Class<?> type) {
        return !type.isPrimitive() && !type.isEnum() && !type.getName().startsWith("java.");
    }

    private static String kebab(String name) {
        if (name.equals(name.toUpperCase(java.util.Locale.ROOT))) {
            return name.toLowerCase(java.util.Locale.ROOT).replace('_', '-');
        }
        StringBuilder out = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (Character.isUpperCase(c)) {
                out.append('-').append(Character.toLowerCase(c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** {@code 'true'} и {@code 'false'} строкой становятся настоящими true и false; адрес остаётся. */
    private static Object route(Object value) {
        String text = String.valueOf(value).trim();
        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
            return Boolean.parseBoolean(text.toLowerCase(Locale.ROOT));
        }
        return value;
    }

    /** В {@code existing} остаётся всё, что в нём есть; из {@code moved} дописывается недостающее. */
    private static Map<String, Object> fill(Map<String, Object> existing, Map<String, Object> moved) {
        Map<String, Object> result = new LinkedHashMap<>(existing);
        moved.forEach((key, value) -> {
            Object current = result.get(key);
            if (current == null) {
                result.put(key, value);
            } else if (current instanceof Map<?, ?> a && value instanceof Map<?, ?> b) {
                result.put(key, fill(LegacyConfigSplit.copy(a), LegacyConfigSplit.copy(b)));
            }
        });
        return result;
    }

    private static void moveAway(Path folder, String file, String stamp) throws IOException {
        Path source = folder.resolve(file);
        if (!Files.exists(source)) {
            return;
        }
        Path target = folder.resolve(OLD_FOLDER).resolve(file);
        if (Files.exists(target)) {
            target = target.resolveSibling(target.getFileName() + "." + stamp);
        }
        Files.createDirectories(target.getParent());
        Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Копии прошлых переносов (*.moved-to-texts, *.before-nested, *.bak) и опустевшие старые папки. */
    private static void moveLeftovers(Path folder, String stamp) throws IOException {
        for (String dir : List.of("security", "methods", "messengers", "network", "system", "messages")) {
            Path path = folder.resolve(dir);
            if (!Files.isDirectory(path)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> stream = Files.walk(path)) {
                files = stream.filter(Files::isRegularFile).toList();
            }
            for (Path file : files) {
                moveAway(folder, folder.relativize(file).toString().replace('\\', '/'), stamp);
            }
            try (Stream<Path> stream = Files.walk(path)) {
                List<Path> dirs = stream.sorted(Comparator.reverseOrder()).toList();
                for (Path empty : dirs) {
                    try (Stream<Path> inside = Files.list(empty)) {
                        if (inside.findAny().isEmpty()) {
                            Files.delete(empty);
                        }
                    }
                }
            }
        }
        Set<String> rootLeftovers = Set.of(".before-nested", ".moved-to-texts");
        try (Stream<Path> stream = Files.list(folder)) {
            for (Path file : stream.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (rootLeftovers.stream().anyMatch(name::endsWith) || name.contains(".before-sync-")) {
                    moveAway(folder, name, stamp);
                }
            }
        }
    }

    private static Object get(Map<String, Object> root, String path) {
        Object current = root;
        for (String part : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(part);
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private static void put(Map<String, Object> root, String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = current.get(parts[i]);
            if (!(next instanceof Map<?, ?>)) {
                next = new LinkedHashMap<String, Object>();
                current.put(parts[i], next);
            }
            current = (Map<String, Object>) next;
        }
        current.put(parts[parts.length - 1], value);
    }
}
