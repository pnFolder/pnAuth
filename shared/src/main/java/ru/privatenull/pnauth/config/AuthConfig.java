package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.files.FiguresFile;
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
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.message.MessageFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ru.privatenull.pnauth.cluster.BotLeader;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.flow.OnlinePresence;
import ru.privatenull.pnauth.flow.ScreenPacing;
import ru.privatenull.pnauth.message.DisplayFormats;
import ru.privatenull.pnauth.message.GhastStyle;
import ru.privatenull.pnauth.message.StepsStyle;
import ru.privatenull.pnauth.security.password.BcryptCost;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.security.password.PasswordHasher;

public record AuthConfig(
    String locale,
    SecurityFile security,
    MessageFormat messageFormat,
    DisplayFormats formats,
    Map<String, Object> texts,
    HttpSettings http,
    PnAuthYamlConfig files
) {
    /** Тексты из папки texts/: ключ в kebab-case → текст. Настройки ботов — {@code Config.MESSENGERS}. */
    public AuthConfig {
        texts = texts == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(texts));
    }

    private static final String LEGACY_FORK_DOWNLOAD =
        "https://github.com/pnFolder/PicoLimbo/releases/download/v1.13.2-pn.2%2Bmc26.2/";
    private static final String LEGACY_FORK_SHA256 =
        "701ad39c987e01edc659198d166e91d91a3182b8ae7df3bcc7c8366629089e13";

    public static AuthConfig fromYaml(PnAuthYamlConfig yaml, Path configFile, String fallbackJdbcUrl) throws IOException {
        MainFile main = or(yaml.main, MainFile::new);
        DatabaseFile database = or(yaml.database, DatabaseFile::new);
        ServersFile servers = or(yaml.servers, ServersFile::new);
        SecurityFile security = or(yaml.security, SecurityFile::new);
        LoginMethodsFile methods = or(yaml.methods, LoginMethodsFile::new);
        LimboFile limbo = or(yaml.limbo, LimboFile::new);
        MainFile.Interface ui = or(main.INTERFACE, MainFile.Interface::new);
        SecurityFile.Password password = or(security.PASSWORD, SecurityFile.Password::new);
        SecurityFile.Attempts attempts = or(security.ATTEMPTS, SecurityFile.Attempts::new);
        SecurityFile.AccountsPerIp accounts = or(security.ACCOUNTS_PER_IP, SecurityFile.AccountsPerIp::new);
        SecurityFile.Hashing hashing = or(security.HASHING, SecurityFile.Hashing::new);
        migrateLegacyPicoLimboSource(limbo);
        checkCluster(yaml);
        // Ошибки config.yml → database и paper.yml видны сразу, а не при первом обращении.
        database.address(configFile.toAbsolutePath().getParent());
        time(database.BACKUP.EVERY);
        time(or(yaml.paper, PaperFile::new).AFTER_LOGIN.DELAY);
        or(yaml.paper, PaperFile::new).AFTER_LOGIN.destination();

        security.PASSWORD = password;
        security.ATTEMPTS = attempts;
        security.REJOIN_DELAY = or(security.REJOIN_DELAY, SecurityFile.RejoinDelay::new);
        security.NICKNAME = or(security.NICKNAME, SecurityFile.Nickname::new);
        security.ACCOUNTS_PER_IP = accounts;
        security.HASHING = hashing;
        try {
            security.check();
            methods.check();
            yaml.figures = or(yaml.figures, FiguresFile::new);
            yaml.figures.check();
            checkLogin(main);
        } catch (IllegalArgumentException error) {
            throw new IOException(error.getMessage(), error);
        }
        yaml.security = security;
        yaml.methods = methods;

        checkSections(yaml, main);
        yaml.servers = servers;
        limbo.WORLD = or(limbo.WORLD, LimboFile.World::new);
        limbo.WORLD.SPAWN = or(limbo.WORLD.SPAWN, LimboFile.Spawn::new);
        limbo.FORWARDING = or(limbo.FORWARDING, LimboFile.Forwarding::new);
        limbo.check();
        yaml.limbo = limbo;
        servers.check(limbo);

        ScreenPacing.configure(time(ui.CHECKING_TIME), time(ui.WELCOME_TIME),
            time(ui.ERROR_TIME));
        var network = or(or(yaml.network, NetworkFile::new).CLUSTER, NetworkFile.Cluster::new);
        OnlinePresence.timeout(time(network.SESSION_TIMEOUT));
        OnlinePresence.kickWhenLost(network.ON_LOST_CONNECTION == NetworkFile.Cluster.LostAction.KICK);
        HubConfigSync.interval(time(
            or(network.HUB, NetworkFile.Hub::new).CHECK_EVERY));
        BotLeader.configure(time(network.BOT_LEASE), network.BOT_NODE);
        ScreenPacing.motion(time(ui.FADE_TIME), time(ui.ANIMATION_TIME));
        PasswordHasher.parallelism(hashing.MAX_PARALLEL);
        if (hashing.algorithm() == HashAlgorithm.BCRYPT) {
            BcryptCost.calibrate(hashing);
        }
        return new AuthConfig(
            locale(main.LOCALE),
            security,
            main.TEXT_FORMAT != null ? main.TEXT_FORMAT : MessageFormat.MINI_MESSAGE,
            formats(main.FORMATS, locale(main.LOCALE), ui.GHAST).withStepsStyle(steps(ui.STEPS).withWaiting(waiting(ui.WAITING))),
            yaml.texts,
            http(or(yaml.network, NetworkFile::new).PROXY),
            yaml
        );
    }

    /** Пустые разделы заменяются стандартными: дальше их читают прямо из {@code Config}. */
    private static void checkSections(PnAuthYamlConfig yaml, MainFile main) {
        yaml.main = main;
        main.LOGIN = or(main.LOGIN, MainFile.Login::new);
        main.LOGIN.KICK = or(main.LOGIN.KICK, MainFile.Kick::new);
        main.LOGIN.PASSWORD_ALERTS = or(main.LOGIN.PASSWORD_ALERTS, MainFile.PasswordAlerts::new);
        main.LOGIN.PASSWORD_ALERTS.REPEAT_EVERY = time(main.LOGIN.PASSWORD_ALERTS.REPEAT_EVERY);
        main.LOGIN.PASSWORD_ALERTS.MERGE_WITHIN = time(main.LOGIN.PASSWORD_ALERTS.MERGE_WITHIN);
        main.LOGS = or(main.LOGS, MainFile.Logs::new);
        main.LOGS.REGISTRATIONS = or(main.LOGS.REGISTRATIONS, AuthConfig::silent);
        main.LOGS.LOGINS = or(main.LOGS.LOGINS, AuthConfig::silent);
        main.LOGS.PASSWORD_CHANGES = or(main.LOGS.PASSWORD_CHANGES, AuthConfig::silent);
        main.BEFORE_LOGIN = or(main.BEFORE_LOGIN, MainFile.BeforeLogin::new);
        yaml.commands = or(yaml.commands, CommandsFile::new);
        completeCommands(yaml.commands);
        yaml.messengers = or(yaml.messengers, MessengersFile::new);
        yaml.messengers.LINK = or(yaml.messengers.LINK, MessengersFile.Link::new);
        yaml.messengers.LINK.UNLINK = or(yaml.messengers.LINK.UNLINK, MessengersFile.Unlink::new);
        yaml.messengers.LINK.REMIND_AFTER = time(yaml.messengers.LINK.REMIND_AFTER);
        yaml.messengers.FLOOD = or(yaml.messengers.FLOOD, MessengersFile.Flood::new);
        yaml.messengers.FLOOD.WINDOW = time(yaml.messengers.FLOOD.WINDOW);
    }

    /** Время входа и вид окон и полосы: пустое заменяется стандартным. */
    private static void checkLogin(MainFile main) {
        main.LOGIN = or(main.LOGIN, MainFile.Login::new);
        main.LOGIN.TIMEOUT = time(main.LOGIN.TIMEOUT);
        main.LOGIN.REGISTER_TIMEOUT = time(main.LOGIN.REGISTER_TIMEOUT);
        main.LOGIN.REMIND_EVERY = time(main.LOGIN.REMIND_EVERY);
        main.INTERFACE = or(main.INTERFACE, MainFile.Interface::new);
        main.INTERFACE.DIALOGS = or(main.INTERFACE.DIALOGS, MainFile.Dialogs::new);
        main.INTERFACE.BOSSBAR = or(main.INTERFACE.BOSSBAR, MainFile.BossBar::new);
        if (main.INTERFACE.DIALOGS.MIN_CLIENT_PROTOCOL < 0) {
            throw new IllegalArgumentException("config.yml → interface.dialogs.min-client-protocol не может быть отрицательным");
        }
        main.INTERFACE.BOSSBAR.color();
        main.INTERFACE.BOSSBAR.overlay();
    }

    /** Команда, которой нет в файле, берётся со стандартными настройками. */
    private static void completeCommands(CommandsFile file) {
        CommandsFile defaults = new CommandsFile();
        file.AUTH = or(file.AUTH, () -> defaults.AUTH);
        file.REGISTER = or(file.REGISTER, () -> defaults.REGISTER);
        file.LOGIN = or(file.LOGIN, () -> defaults.LOGIN);
        file.LOGOUT = or(file.LOGOUT, () -> defaults.LOGOUT);
        file.CHANGEPASSWORD = or(file.CHANGEPASSWORD, () -> defaults.CHANGEPASSWORD);
        file.TOTP = or(file.TOTP, () -> defaults.TOTP);
        file.UNREGISTER = or(file.UNREGISTER, () -> defaults.UNREGISTER);
        file.STATUS = or(file.STATUS, () -> defaults.STATUS);
        file.LINK = or(file.LINK, () -> defaults.LINK);
        CommandsFile.NAMES.forEach(name -> file.command(name).COOLDOWN = time(file.command(name).COOLDOWN));
    }

    private static MainFile.LogPart silent() {
        MainFile.LogPart part = new MainFile.LogPart();
        part.FILE = false;
        return part;
    }

    private static StepsStyle steps(MainFile.Steps value) {
        MainFile.Steps steps = or(value, MainFile.Steps::new);
        MainFile.StepBar bar = or(steps.BOSSBAR, MainFile.StepBar::new);
        return new StepsStyle(steps.ENABLED, steps.FIGURE, steps.CHAT_GAP,
            time(steps.REPEAT_EVERY), time(steps.AFTER_ERROR), time(steps.HURRY_AT),
            new StepsStyle.Bar(bar.ENABLED, bar.COLOR, bar.OVERLAY, bar.DYNAMIC_COLOR, bar.FILL, bar.ERROR_COLOR,
                bar.STYLE, time(bar.ROTATE_EVERY)),
            steps.SCREEN_TITLE, null);
    }

    private static StepsStyle.Waiting waiting(MainFile.Waiting value) {
        MainFile.Waiting waiting = or(value, MainFile.Waiting::new);
        return new StepsStyle.Waiting(waiting.ENABLED, waiting.BOSSBAR, waiting.COLOR,
            waiting.OVERLAY, waiting.TITLE, waiting.CHAT,
            time(waiting.REPEAT_EVERY), waiting.SHOW_HINT, waiting.SHOW_TIME);
    }

    /** Пустые разделы {@code config.yml → network} заменяются стандартными: дальше их читают прямо из {@code Config}. */
    private static void checkCluster(PnAuthYamlConfig yaml) {
        yaml.network = or(yaml.network, NetworkFile::new);
        yaml.network.CLUSTER = or(yaml.network.CLUSTER, NetworkFile.Cluster::new);
        yaml.network.CLUSTER.REDIS = or(yaml.network.CLUSTER.REDIS, NetworkFile.Redis::new);
        yaml.network.CLUSTER.HUB = or(yaml.network.CLUSTER.HUB, NetworkFile.Hub::new);
        yaml.network.CLUSTER.check();
    }

    private static <T> T or(T value, Supplier<T> fallback) {
        return value != null ? value : fallback.get();
    }

    /** Пустое время — ноль; отрицательное — ошибка в настройках. */
    private static Duration time(Duration value) {
        if (value == null) {
            return Duration.ZERO;
        }
        if (value.isNegative()) {
            throw new IllegalArgumentException("Время не может быть отрицательным: " + value);
        }
        return value;
    }

    /** То же, что читает pnLibrary: {@code 90}, {@code 30s}, {@code 1h30m}, {@code 2w}, {@code 6mo}, {@code 1y}, {@code PT1M}. */
    public static Duration parseDuration(String value) {
        String source = value.trim().toLowerCase(Locale.ROOT);
        if (source.matches("[0-9]+")) {
            return Duration.ofSeconds(Long.parseLong(source));
        }
        Matcher part = Pattern.compile("([0-9]+) *(ms|mo|s|m|h|d|w|y)").matcher(source);
        if (!source.matches("(?:[0-9]+ *(?:ms|mo|s|m|h|d|w|y) *)+")) {
            return Duration.parse(source.toUpperCase(Locale.ROOT));
        }
        Duration total = Duration.ZERO;
        while (part.find()) {
            long amount = Long.parseLong(part.group(1));
            total = total.plus(switch (part.group(2)) {
                case "ms" -> Duration.ofMillis(amount);
                case "s" -> Duration.ofSeconds(amount);
                case "m" -> Duration.ofMinutes(amount);
                case "h" -> Duration.ofHours(amount);
                case "w" -> Duration.ofDays(Math.multiplyExact(amount, 7L));
                case "mo" -> Duration.ofDays(Math.multiplyExact(amount, 30L));
                case "y" -> Duration.ofDays(Math.multiplyExact(amount, 365L));
                default -> Duration.ofDays(amount);
            });
        }
        return total;
    }

    public static boolean migrateLegacyPicoLimboSource(LimboFile limbo) {
        if (LEGACY_FORK_DOWNLOAD.equals(limbo.DOWNLOAD_BASE_URL)
            || LEGACY_FORK_SHA256.equalsIgnoreCase(limbo.DOWNLOAD_SHA256)) {
            limbo.DOWNLOAD_BASE_URL = LimboFile.OFFICIAL_DOWNLOAD_BASE_URL;
            limbo.DOWNLOAD_SHA256 = LimboFile.OFFICIAL_DOWNLOAD_SHA256;
            return true;
        }
        return false;
    }

    private static <T extends Enum<T>> T enumValue(String value, T fallback) throws IOException {
        if (value == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(fallback.getDeclaringClass(), value.toUpperCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            throw new IOException("Недопустимое значение '" + value + "' в настройках pnAuth. Проверьте допустимые варианты в комментарии.", exception);
        }
    }

    private static GhastStyle ghast(MainFile.Ghast source) {
        MainFile.Ghast value = source != null ? source : new MainFile.Ghast();
        return new GhastStyle(
            value.ENABLED, value.SHAPE, value.BODY_COLORS, value.EMPTY_COLOR, value.FACE_COLORS);
    }

    private static DisplayFormats formats(MainFile.Formats source, String locale,
                                                                        MainFile.Ghast ghast) throws IOException {
        MainFile.Formats value = source != null ? source : new MainFile.Formats();
        MainFile.DateFormat date = value.DATE != null ? value.DATE : new MainFile.DateFormat();
        MainFile.ListFormat list = value.LIST != null ? value.LIST : new MainFile.ListFormat();
        DisplayFormats defaults = DisplayFormats.defaults(locale);
        ZoneId zone;
        try {
            zone = date.ZONE == null || date.ZONE.isBlank() ? ZoneId.systemDefault() : ZoneId.of(date.ZONE.trim());
        } catch (RuntimeException error) {
            throw new IOException("Неизвестный часовой пояс config.yml → formats.date.zone: '" + date.ZONE
                + "'. Пример: Europe/Moscow, UTC. Список: https://en.wikipedia.org/wiki/List_of_tz_database_time_zones", error);
        }
        Locale dateLocale = date.LOCALE == null || date.LOCALE.isBlank()
            ? defaults.dateLocale() : Locale.forLanguageTag(date.LOCALE.trim().replace('_', '-'));
        try {
            return new DisplayFormats(
                date.PATTERN,
                dateLocale,
                zone,
                enumValue(value.DURATION, DisplayFormats.DurationStyle.MEDIUM),
                defaults.russian(),
                list.SEPARATOR == null || list.SEPARATOR.isEmpty() ? defaults.separator() : list.SEPARATOR,
                list.LAST_SEPARATOR == null || list.LAST_SEPARATOR.isEmpty() ? defaults.lastSeparator() : list.LAST_SEPARATOR)
                .withGhast(ghast(ghast));
        } catch (IllegalArgumentException error) {
            throw new IOException("Неверный шаблон даты config.yml → formats.date.pattern: '" + date.PATTERN + "'. " + error.getMessage()
                + " Пример: dd.MM.yyyy HH:mm.", error);
        }
    }

    private static HttpSettings http(NetworkFile.Proxy source) throws IOException {
        NetworkFile.Proxy value = source != null ? source : new NetworkFile.Proxy();
        NetworkFile.Services svc = or(value.SERVICES, NetworkFile.Services::new);
        try {
            Duration timeout = time(value.TIMEOUT);
            if (timeout.isZero()) {
                throw new IllegalArgumentException("timeout должен быть больше 0.");
            }
            Map<String, String> routes = new LinkedHashMap<>();
            routes.put(HttpSettings.TELEGRAM, route(svc.TELEGRAM));
            routes.put(HttpSettings.DISCORD, route(svc.DISCORD));
            routes.put(HttpSettings.VK, route(svc.VK));
            routes.put(HttpSettings.LEAK_CHECK, route(svc.LEAK_CHECK));
            routes.put(HttpSettings.HUB, route(svc.HUB));
            routes.put(HttpSettings.DOWNLOADS, route(svc.DOWNLOADS));
            return HttpSettings.fromRoutes(
                HttpSettings.parse(SecretResolver.resolve(value.ADDRESS)),
                routes,
                SecretResolver::resolve,
                timeout,
                HttpSettings.parseHeaders(value.HEADERS, SecretResolver::resolve)
            );
        } catch (IllegalArgumentException error) {
            throw new IOException("config.yml → network.proxy: " + error.getMessage(), error);
        }
    }

    private static String route(Object value) {
        return value == null ? "false" : String.valueOf(value).trim();
    }

    private static String locale(String value) throws IOException {
        String normalized = value != null ? value.trim().toLowerCase(Locale.ROOT) : "ru";
        if ("ru".equals(normalized) || "en".equals(normalized)) {
            return normalized;
        }
        throw new IOException("Неподдерживаемая локаль '" + value + "'. Доступные значения: ru, en.");
    }

}
