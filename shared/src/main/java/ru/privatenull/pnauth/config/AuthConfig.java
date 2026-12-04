package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.config.settings.AccessSettings;
import ru.privatenull.pnauth.config.settings.AuthBossBarSettings;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.config.settings.CaptchaSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.config.settings.DialogSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.config.settings.PaperSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.config.settings.ServerTargetType;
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
import ru.privatenull.pnauth.routing.ServerBalancerMode;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ru.privatenull.pnauth.cluster.BotLeader;
import ru.privatenull.pnauth.config.settings.BackupSettings;
import ru.privatenull.pnauth.config.settings.CaptchaImageSettings;
import ru.privatenull.pnauth.config.settings.CaptchaProtection;
import ru.privatenull.pnauth.config.settings.ClientCheck;
import ru.privatenull.pnauth.config.settings.CommandSettings;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.config.settings.JournalSettings;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.settings.LimboProcess;
import ru.privatenull.pnauth.config.settings.LimboWorld;
import ru.privatenull.pnauth.config.settings.LinkSettings;
import ru.privatenull.pnauth.config.settings.LoginKicks;
import ru.privatenull.pnauth.config.settings.MultiAccountSettings;
import ru.privatenull.pnauth.config.settings.PasswordRules;
import ru.privatenull.pnauth.config.settings.RejoinSettings;
import ru.privatenull.pnauth.config.settings.SecurityAlertSettings;
import ru.privatenull.pnauth.config.settings.SessionRules;
import ru.privatenull.pnauth.flow.OnlinePresence;
import ru.privatenull.pnauth.flow.ScreenPacing;
import ru.privatenull.pnauth.message.DisplayFormats;
import ru.privatenull.pnauth.message.GhastStyle;
import ru.privatenull.pnauth.message.StepsStyle;
import ru.privatenull.pnauth.security.password.PasswordHasher;

public record AuthConfig(
    String locale,
    StorageConfig storage,
    AuthSettings security,
    ProxySettings proxy,
    AccessSettings access,
    FeatureSettings features,
    LimboSettings limbo,
    PaperSettings paper,
    MessageFormat messageFormat,
    ClusterSettings cluster,
    BackupSettings backup,
    DisplayFormats formats,
    CommandSettings commands,
    LinkSettings links,
    JournalSettings journal,
    Map<String, Object> texts,
    HttpSettings http,
    MessengersFile messengers,
    SecurityAlertSettings securityAlerts,
    boolean singleSession,
    LoginKicks loginKicks
) {
    /** Тексты из папки texts/: ключ в kebab-case → текст. Настройки ботов — {@link #messengers()}. */
    public AuthConfig {
        texts = texts == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(texts));
        messengers = messengers == null ? new MessengersFile() : messengers;
        loginKicks = loginKicks == null ? LoginKicks.DEFAULTS : loginKicks;
    }

    public record StorageConfig(String url, String username, String password) {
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
        PaperFile paper = or(yaml.paper, PaperFile::new);
        MainFile.Login login = or(main.LOGIN, MainFile.Login::new);
        MainFile.BeforeLogin beforeLogin = or(main.BEFORE_LOGIN, MainFile.BeforeLogin::new);
        MainFile.Interface ui = or(main.INTERFACE, MainFile.Interface::new);
        MainFile.Dialogs dialogs = or(ui.DIALOGS, MainFile.Dialogs::new);
        MainFile.BossBar bossbar = or(ui.BOSSBAR, MainFile.BossBar::new);
        SecurityFile.Password password = or(security.PASSWORD, SecurityFile.Password::new);
        SecurityFile.Leaks leaks = or(password.LEAKS, SecurityFile.Leaks::new);
        SecurityFile.Attempts attempts = or(security.ATTEMPTS, SecurityFile.Attempts::new);
        SecurityFile.RejoinDelay rejoin = or(security.REJOIN_DELAY, SecurityFile.RejoinDelay::new);
        SecurityFile.Nickname nickname = or(security.NICKNAME, SecurityFile.Nickname::new);
        SecurityFile.AccountsPerIp accounts = or(security.ACCOUNTS_PER_IP, SecurityFile.AccountsPerIp::new);
        SecurityFile.Alerts alerts = or(accounts.ALERTS, SecurityFile.Alerts::new);
        SecurityFile.Hashing hashing = or(security.HASHING, SecurityFile.Hashing::new);
        SecurityFile.Argon2 argon2 = or(hashing.ARGON2, SecurityFile.Argon2::new);
        LoginMethodsFile.Session session = or(methods.SESSION, LoginMethodsFile.Session::new);
        LoginMethodsFile.Premium premium = or(methods.PREMIUM, LoginMethodsFile.Premium::new);
        LoginMethodsFile.Totp totp = or(methods.TOTP, LoginMethodsFile.Totp::new);
        LoginMethodsFile.Captcha captcha = or(methods.CAPTCHA, LoginMethodsFile.Captcha::new);
        LoginMethodsFile.Protection protection = or(captcha.PROTECTION, LoginMethodsFile.Protection::new);
        LoginMethodsFile.MapCaptcha mapCaptcha = or(captcha.MAP, LoginMethodsFile.MapCaptcha::new);
        LoginMethodsFile.ChatCaptcha chatCaptcha = or(captcha.CHAT, LoginMethodsFile.ChatCaptcha::new);
        PaperFile.Point waiting = or(paper.WAITING_POINT, PaperFile.Point::new);
        PaperFile.AfterLogin afterLogin = or(paper.AFTER_LOGIN, PaperFile.AfterLogin::new);
        PaperFile.Block block = or(paper.BLOCK, PaperFile.Block::new);
        migrateLegacyPicoLimboSource(limbo);

        List<ParsedServerTarget> authTargets = serverTargets(servers.AUTH, "servers.yml → auth", true, true, limbo);
        List<ParsedServerTarget> backendTargets = serverTargets(servers.BACKEND, "servers.yml → backend", false, false, limbo);

        Set<String> authNames = new HashSet<>();
        for (ParsedServerTarget target : authTargets) {
            authNames.add(target.name().toLowerCase(Locale.ROOT));
        }
        for (ParsedServerTarget target : backendTargets) {
            if (authNames.contains(target.name().toLowerCase(Locale.ROOT))) {
                throw new IOException(
                    "Сервер '" + target.name() + "' указан и в auth, и в backend (servers.yml). "
                        + "Оставьте его только в одном списке."
                );
            }
        }

        Map<String, Integer> serverLimits = new LinkedHashMap<>();
        Map<String, ServerTargetType> serverTypes = new LinkedHashMap<>();
        List<ParsedServerTarget> allTargets = new ArrayList<>(authTargets.size() + backendTargets.size());
        allTargets.addAll(authTargets);
        allTargets.addAll(backendTargets);
        for (ParsedServerTarget target : allTargets) {
            Integer existing = serverLimits.putIfAbsent(target.name(), target.online());
            if (existing != null && existing != target.online()) {
                throw new IOException(
                    "Для сервера '" + target.name() + "' заданы разные online (" + existing + " и " + target.online() + "). "
                        + "Укажите одно значение."
                );
            }
            serverTypes.put(target.name().toLowerCase(Locale.ROOT), target.type());
        }
        int defaultServerLimit = 100;
        if (!serverLimits.isEmpty()) {
            defaultServerLimit = Collections.max(serverLimits.values());
        }

        AuthSettings defaults = AuthSettings.defaults();
        ScreenPacing.configure(time(ui.CHECKING_TIME), time(ui.WELCOME_TIME),
            time(ui.ERROR_TIME));
        OnlinePresence.timeout(time(
            or(or(yaml.network, NetworkFile::new).CLUSTER,
                NetworkFile.Cluster::new).SESSION_TIMEOUT));
        var network = or(or(yaml.network, NetworkFile::new).CLUSTER,
            NetworkFile.Cluster::new);
        HubConfigSync.interval(time(
            or(network.HUB, NetworkFile.Hub::new).CHECK_EVERY));
        BotLeader.configure(time(network.BOT_LEASE), network.BOT_NODE);
        ScreenPacing.motion(time(ui.FADE_TIME), time(ui.ANIMATION_TIME));
        PasswordHasher.parallelism(hashing.MAX_PARALLEL);
        AuthSettings authSettings = new AuthSettings(
            password.MIN_LENGTH,
            password.MAX_LENGTH,
            attempts.MAX,
            time(attempts.LOCKOUT),
            hashing.PBKDF2_ITERATIONS,
            nickname.PATTERN,
            enumValue(hashing.ALGORITHM, defaults.hashAlgorithm()),
            hashing.BCRYPT_COST,
            argon2.ITERATIONS,
            argon2.MEMORY_KB,
            argon2.PARALLELISM,
            new PasswordRules(
                password.FORBID_USERNAME,
                password.FORBID_COMMON,
                password.FORBIDDEN_WORDS,
                leaks.CHECK_ON_REGISTER,
                leaks.URL,
                max(time(leaks.TIMEOUT), Duration.ofMillis(500)),
                password.FORBID_ONLY_DIGITS,
                password.MIN_DIGITS,
                password.MIN_LETTERS,
                leaks.MIN_COUNT,
                leaks.CACHE_SIZE,
                leaks.WARN_ON_LOGIN,
                leaks.FALLBACK_URL)
        ).withRejoin(RejoinSettings.ofSeconds(
            (int) time(rejoin.AFTER_FAILED_LOGIN).toSeconds(), (int) time(rejoin.AFTER_PLAY).toSeconds()))
            .withNames(new AuthSettings.NameRules(nickname.CHECK_ON_JOIN, nickname.REQUIRE_ORIGINAL_CASE));

        List<String> authServerNames = authTargets.stream().map(ParsedServerTarget::name).toList();
        List<String> backendServerNames = backendTargets.stream().map(ParsedServerTarget::name).toList();

        CommandSettings commandSettings = commands(yaml.commands, login);
        return new AuthConfig(
            locale(main.LOCALE),
            storage(database, configFile, fallbackJdbcUrl),
            authSettings,
            new ProxySettings(
                servers.REQUIRE_AUTH_BEFORE_SERVER,
                authServerNames,
                backendServerNames,
                lowerCaseKeys(servers.FORCED_HOSTS),
                enumValue(servers.BALANCER, ServerBalancerMode.LEAST_PLAYERS),
                defaultServerLimit,
                serverLimits,
                serverTypes
            ).withOwnRefusal("PNAUTH".equalsIgnoreCase(String.valueOf(servers.REFUSAL_MESSAGE).trim())),
            new AccessSettings(
                beforeLogin.BLOCK_CHAT,
                beforeLogin.BLOCK_MOVEMENT,
                allowedBeforeLogin(beforeLogin.ALLOWED_COMMANDS, commandSettings)
            ),
            new FeatureSettings(
                premium.ENABLED,
                session.ENABLED,
                time(session.LIFETIME),
                time(login.TIMEOUT),
                time(login.REMIND_EVERY),
                attempts.IP_BAN,
                time(attempts.IP_BAN_TIME),
                accounts.MAX_ONLINE,
                accounts.MAX_REGISTERED,
                accounts.IGNORE_IPS != null ? Set.copyOf(accounts.IGNORE_IPS) : Set.of(),
                totp.ENABLED,
                totp.MAX_ATTEMPTS,
                time(totp.LOCKOUT),
                time(totp.SETUP_TIME),
                totp.ISSUER,
                totp.RECOVERY_CODES,
                password.REPEAT_ON_REGISTER,
                new DialogSettings(
                    dialogs.ENABLED,
                    dialogs.FALLBACK_TO_COMMANDS,
                    dialogs.ALLOW_PLAYER_PREFERENCE,
                    dialogs.MIN_CLIENT_PROTOCOL,
                    dialogs.REOPEN_ON_FAILURE
                ),
                new CaptchaSettings(
                    captcha.ENABLED,
                    time(captcha.ANSWER_TIME),
                    chatCaptcha.TASKS,
                    chatCaptcha.STYLES,
                    captcha.MODES,
                    new CaptchaImageSettings(
                        mapCaptcha.TASKS,
                        mapCaptcha.MIN_LENGTH,
                        mapCaptcha.MAX_LENGTH,
                        mapCaptcha.ALPHABET,
                        mapCaptcha.EFFECTS,
                        mapCaptcha.RANDOM_EFFECTS
                    ),
                    new CaptchaProtection(
                        protection.ENABLED,
                        protection.MAX_FAILURES,
                        time(protection.WINDOW),
                        durations(protection.BLOCK_TIMES, "login-methods.yml → captcha.protection.block-times"),
                        time(protection.FORGET_AFTER),
                        protection.FREE_REROLLS,
                        protection.IGNORE_IPS != null ? Set.copyOf(protection.IGNORE_IPS) : Set.of()
                    )
                ),
                ui.TITLE,
                ui.ACTIONBAR,
                new AuthBossBarSettings(
                    bossbar.ENABLED,
                    enumValue(bossbar.COLOR, BossBarColor.GREEN),
                    enumValue(bossbar.OVERLAY, BossBarOverlay.PROGRESS),
                    bossbar.DYNAMIC_COLOR
                ),
                new MultiAccountSettings(
                    accounts.SHOW_NAMES,
                    alerts.ENABLED,
                    alerts.FROM,
                    alerts.ON_REGISTER,
                    alerts.ON_REFUSED,
                    accounts.RECENT_DAYS
                )
            ).withSessionRules(new SessionRules(
                session.IGNORE_IPS != null ? Set.copyOf(session.IGNORE_IPS) : Set.of(),
                time(login.REGISTER_TIMEOUT),
                clientCheck(or(session.CLIENT, LoginMethodsFile.Client::new)))),
            new LimboSettings(
                limbo.PROVIDER,
                limbo.ENABLED,
                limbo.SERVER_NAME,
                limbo.HOST,
                limbo.PORT,
                limbo.AUTO_DOWNLOAD,
                limbo.DOWNLOAD_BASE_URL,
                limbo.DOWNLOAD_SHA256,
                new LimboWorld(
                    limbo.WORLD.DIMENSION,
                    limbo.WORLD.SCHEMATIC,
                    limbo.WORLD.SPAWN.X,
                    limbo.WORLD.SPAWN.Y,
                    limbo.WORLD.SPAWN.Z,
                    limbo.WORLD.SPAWN.YAW,
                    limbo.WORLD.SPAWN.PITCH,
                    limbo.WORLD.GAME_MODE,
                    limbo.WORLD.ALLOW_FLIGHT,
                    limbo.WORLD.REDUCED_DEBUG_INFO,
                    limbo.WORLD.VIEW_DISTANCE,
                    limbo.WORLD.TIME,
                    limbo.WORLD.LOCK_TIME
                ),
                LimboForwarding.of(
                    limbo.FORWARDING.MODE, SecretResolver.resolve(limbo.FORWARDING.SECRET),
                    limbo.FORWARDING.TOKENS == null ? null : limbo.FORWARDING.TOKENS.stream().map(SecretResolver::resolve).toList()),
                limbo.CUSTOM_TOML,
                new LimboProcess(
                    limbo.VERSION, limbo.JAVA, limbo.MEMORY_MB, limbo.JVM_FLAGS, limbo.ACCEPT_EULA, limbo.WEATHER)
            ),
            new PaperSettings(
                waiting.ENABLED,
                waiting.WORLD,
                waiting.X,
                waiting.Y,
                waiting.Z,
                waiting.YAW,
                waiting.PITCH,
                enumValue(afterLogin.DESTINATION, PaperSettings.SuccessDestination.ORIGINAL),
                afterLogin.WORLD,
                afterLogin.X,
                afterLogin.Y,
                afterLogin.Z,
                afterLogin.YAW,
                afterLogin.PITCH,
                time(afterLogin.DELAY).toMillis(),
                block.MOVEMENT,
                block.CHAT,
                block.COMMANDS,
                block.INTERACTION,
                block.BREAKING,
                block.PLACING,
                block.INVENTORY
            ),
            main.TEXT_FORMAT != null ? main.TEXT_FORMAT : MessageFormat.MINI_MESSAGE,
            cluster(or(yaml.network, NetworkFile::new).CLUSTER),
            backup(or(database.BACKUP, DatabaseFile.Backup::new)),
            formats(main.FORMATS, locale(main.LOCALE), ui.GHAST).withStepsStyle(steps(ui.STEPS).withWaiting(waiting(ui.WAITING))),
            commandSettings,
            links(or(yaml.messengers, MessengersFile::new).LINK),
            journal(main.LOGS),
            yaml.texts,
            http(or(yaml.network, NetworkFile::new).PROXY),
            or(yaml.messengers, MessengersFile::new),
            securityAlerts(or(main.LOGIN, MainFile.Login::new).PASSWORD_ALERTS),
            or(or(yaml.network, NetworkFile::new).CLUSTER, NetworkFile.Cluster::new).SINGLE_SESSION,
            loginKicks(login.KICK, time(attempts.LOCKOUT), time(totp.LOCKOUT))
        );
    }

    private static LoginKicks loginKicks(MainFile.Kick value, Duration lockout,
                                                                               Duration totpLockout) {
        MainFile.Kick kick = or(value, MainFile.Kick::new);
        return new LoginKicks(kick.ON_LOCKOUT, kick.ON_DENIED, kick.ON_EXPIRED,
            lockout, totpLockout);
    }

    private static SecurityAlertSettings securityAlerts(MainFile.PasswordAlerts value) {
        MainFile.PasswordAlerts alerts = or(value, MainFile.PasswordAlerts::new);
        return new SecurityAlertSettings(alerts.ENABLED, alerts.NOTIFY_FROM,
            alerts.MESSENGER, alerts.ON_JOIN, alerts.KEEP, time(alerts.REPEAT_EVERY),
            time(alerts.MERGE_WITHIN));
    }

    private static StepsStyle steps(MainFile.Steps value) {
        MainFile.Steps steps = or(value, MainFile.Steps::new);
        MainFile.StepBar bar = or(steps.BOSSBAR, MainFile.StepBar::new);
        return new StepsStyle(steps.ENABLED, steps.FIGURE, steps.CHAT_GAP,
            time(steps.REPEAT_EVERY), time(steps.AFTER_ERROR), time(steps.HURRY_AT),
            new StepsStyle.Bar(bar.ENABLED, bar.COLOR, bar.OVERLAY, bar.DYNAMIC_COLOR, bar.FILL, bar.ERROR_COLOR),
            steps.SCREEN_TITLE, null);
    }

    private static StepsStyle.Waiting waiting(MainFile.Waiting value) {
        MainFile.Waiting waiting = or(value, MainFile.Waiting::new);
        return new StepsStyle.Waiting(waiting.ENABLED, waiting.BOSSBAR, waiting.COLOR,
            waiting.OVERLAY, waiting.TITLE, waiting.CHAT,
            time(waiting.REPEAT_EVERY), waiting.SHOW_HINT, waiting.SHOW_TIME);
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

    private static Duration max(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    private static List<Duration> durations(List<String> values, String path) throws IOException {
        List<Duration> result = new ArrayList<>();
        for (String value : values == null ? List.<String>of() : values) {
            try {
                result.add(parseDuration(value));
            } catch (RuntimeException error) {
                throw new IOException(path + ": не понял время '" + value + "'. Пишите так: 30s, 5m, 2h.", error);
            }
        }
        return result;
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

    private static BackupSettings backup(DatabaseFile.Backup backup) {
        Duration every = time(backup.EVERY);
        return new BackupSettings(backup.ENABLED,
            every.compareTo(Duration.ofHours(1)) < 0 ? Duration.ofHours(1) : every, backup.KEEP, backup.FOLDER);
    }

    private static ClusterSettings cluster(NetworkFile.Cluster source) {
        NetworkFile.Cluster value = source != null ? source : new NetworkFile.Cluster();
        ClusterMode mode;
        try {
            mode = ClusterMode.valueOf(value.MODE.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(
                "network.yml → cluster.mode: неизвестный режим '" + value.MODE + "'. Можно: STANDALONE, SHARED_DATABASE, REDIS, HUB.",
                error
            );
        }
        NetworkFile.Redis redis = or(value.REDIS, NetworkFile.Redis::new);
        NetworkFile.Hub hub = or(value.HUB, NetworkFile.Hub::new);
        return new ClusterSettings(
            mode,
            value.NODE_ID.trim(),
            new ClusterSettings.Redis(SecretResolver.resolve(redis.URI), redis.STREAM.trim()),
            new ClusterSettings.Hub(
                trimEndSlashes(hub.URL),
                hub.CLIENT_ID.trim(),
                SecretResolver.resolve(hub.CLIENT_SECRET),
                (int) Math.min(Integer.MAX_VALUE, time(hub.TIMEOUT).toMillis())
            )
        );
    }

    private record ParsedServerTarget(String name, int online, ServerTargetType type) {
    }

    private static List<ParsedServerTarget> serverTargets(
        List<ServersFile.Target> source,
        String path,
        boolean required,
        boolean allowLimbo,
        LimboFile limbo
    ) throws IOException {
        List<ServersFile.Target> values = source != null ? source : List.of();
        if (required && values.isEmpty()) {
            throw new IOException(
                "Раздел " + path + " должен содержать хотя бы один сервер. "
                    + "Добавьте хотя бы одну запись (- server: auth, online: 100)."
            );
        }
        List<ParsedServerTarget> result = new ArrayList<>(values.size());
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < values.size(); index++) {
            ServersFile.Target target = values.get(index);
            String name = target.SERVER.trim();
            if (name.isEmpty()) {
                throw new IOException(
                    "Поле " + path + " [" + (index + 1) + "] server не может быть пустым. "
                        + "Укажите имя сервера или маршрута."
                );
            }
            if (target.ONLINE < 1) {
                throw new IOException(
                    "Поле " + path + " [" + (index + 1) + "] online для сервера '" + name + "' равен " + target.ONLINE + ". "
                        + "Укажите значение больше 0."
                );
            }
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException(
                    "Раздел " + path + " содержит дубликат сервера '" + name + "'. "
                        + "Удалите повторяющуюся запись."
                );
            }

            ServerTargetType type = (allowLimbo && limbo.ENABLED && name.equalsIgnoreCase(limbo.SERVER_NAME))
                ? ServerTargetType.LIMBO
                : ServerTargetType.SERVER;

            if (!allowLimbo && limbo.ENABLED && name.equalsIgnoreCase(limbo.SERVER_NAME)) {
                throw new IOException(
                    "Сервер '" + name + "' в " + path + " совпадает с именем Limbo (limbo.yml → server-name: " + limbo.SERVER_NAME + "). "
                        + "Переименуйте сервер или Limbo."
                );
            }

            result.add(new ParsedServerTarget(name, target.ONLINE, type));
        }
        return result;
    }

    private static StorageConfig storage(
        DatabaseFile database,
        Path configFile,
        String fallbackJdbcUrl
    ) throws IOException {
        String type = database.TYPE != null ? database.TYPE.trim().toUpperCase(Locale.ROOT) : "";
        if ("SQLITE".equals(type) || "H2".equals(type)) {
            if ((database.FILE == null || database.FILE.isBlank())
                && fallbackJdbcUrl != null && !fallbackJdbcUrl.isBlank()) {
                return new StorageConfig(fallbackJdbcUrl, "", "");
            }
            if (database.FILE == null || database.FILE.isBlank()) {
                throw new IOException("Путь к файлу базы данных database.file не указан. Укажите имя файла, например auth.db.");
            }
            Path file = Path.of(database.FILE);
            if (!file.isAbsolute() && configFile.getParent() != null) {
                file = configFile.getParent().resolve(file);
            }
            return new StorageConfig(
                "jdbc:" + type.toLowerCase(Locale.ROOT) + ("H2".equals(type) ? ":file:" : ":")
                    + file.toAbsolutePath().normalize(),
                "",
                ""
            );
        }
        if ("MYSQL".equals(type) || "MARIADB".equals(type) || "POSTGRESQL".equals(type)) {
            DatabaseFile.Connection connection = or(database.CONNECTION, DatabaseFile.Connection::new);
            int port = connection.PORT > 0 ? connection.PORT : ("POSTGRESQL".equals(type) ? 5432 : 3306);
            if (connection.HOST == null || connection.HOST.isBlank()
                || connection.DATABASE == null || connection.DATABASE.isBlank()
                || port > 65_535) {
                throw new IOException(
                    "Некорректные параметры подключения к базе данных " + type.toLowerCase(Locale.ROOT) + ". "
                        + "Проверьте host, port и database в database.yml → connection."
                );
            }
            String scheme;
            if ("MARIADB".equals(type)) {
                scheme = "mariadb";
            } else if ("POSTGRESQL".equals(type)) {
                scheme = "postgresql";
            } else {
                scheme = "mysql";
            }
            String timezone = (connection.TIMEZONE == null || connection.TIMEZONE.isBlank())
                ? "UTC"
                : connection.TIMEZONE;
            try {
                ZoneId.of(timezone);
            } catch (RuntimeException exception) {
                throw new IOException(
                    "Неизвестный часовой пояс базы database.yml → connection.timezone: '" + timezone + "'. "
                        + "Укажите корректный идентификатор зоны (например, UTC или Europe/Moscow).",
                    exception
                );
            }
            String query = switch (type) {
                case "MYSQL" -> "sslMode=" + (connection.SSL ? "VERIFY_IDENTITY" : "DISABLED")
                    + "&serverTimezone=" + timezone;
                case "MARIADB" -> "sslMode=" + (connection.SSL ? "VERIFY_FULL" : "DISABLE")
                    + "&serverTimezone=" + timezone;
                case "POSTGRESQL" -> "sslmode=" + (connection.SSL ? "verify-full" : "disable");
                default -> throw new IllegalStateException("Unexpected database type: " + type);
            };
            return new StorageConfig(
                "jdbc:" + scheme + "://" + connection.HOST + ":" + port + "/" + connection.DATABASE + "?" + query,
                connection.USERNAME != null ? connection.USERNAME : "",
                connection.PASSWORD != null ? connection.PASSWORD : ""
            );
        }
        if ("JDBC".equals(type)) {
            if (database.URL == null || database.URL.isBlank()) {
                throw new IOException("Параметр database.url не может быть пустым при database.type: JDBC. Укажите JDBC-строку подключения.");
            }
            DatabaseFile.Connection connection = or(database.CONNECTION, DatabaseFile.Connection::new);
            return new StorageConfig(
                database.URL,
                connection.USERNAME != null ? connection.USERNAME : "",
                connection.PASSWORD != null ? connection.PASSWORD : ""
            );
        }
        throw new IOException(
            "Неизвестный тип базы данных database.type: '" + database.TYPE + "'. "
                + "Доступные варианты: SQLITE, H2, MYSQL, MARIADB, POSTGRESQL, JDBC."
        );
    }

    private static ClientCheck clientCheck(
        LoginMethodsFile.Client client) {
        Set<String> traits = new LinkedHashSet<>();
        if (client.ENABLED) {
            if (client.VERSION) traits.add("version");
            if (client.BRAND) traits.add("brand");
            if (client.LANGUAGE) traits.add("language");
            if (client.VIEW_DISTANCE) traits.add("view-distance");
            if (client.MAIN_HAND) traits.add("main-hand");
            if (client.SKIN_PARTS) traits.add("skin-parts");
            if (client.ADDRESS) traits.add("address");
        }
        return new ClientCheck(traits, client.ALLOWED_DIFFERENCES,
            time(client.WAIT), client.NOTIFY_PLAYER);
    }

    private static Map<String, String> lowerCaseKeys(Map<String, String> values) {
        if (values == null) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
        }
        return result;
    }

    public static boolean migrateLegacyPicoLimboSource(LimboFile limbo) {
        if (LEGACY_FORK_DOWNLOAD.equals(limbo.DOWNLOAD_BASE_URL)
            || LEGACY_FORK_SHA256.equalsIgnoreCase(limbo.DOWNLOAD_SHA256)) {
            limbo.DOWNLOAD_BASE_URL = LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL;
            limbo.DOWNLOAD_SHA256 = LimboSettings.OFFICIAL_DOWNLOAD_SHA256;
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
            throw new IOException("network.yml → proxy: " + error.getMessage(), error);
        }
    }

    private static String route(Object value) {
        return value == null ? "false" : String.valueOf(value).trim();
    }

    private static Map<String, Set<String>> unlinkPlaces(MessengersFile.Unlink source) {
        MessengersFile.Unlink value = source != null ? source : new MessengersFile.Unlink();
        Map<String, Set<String>> result = new HashMap<>();
        result.put("telegram", value.TELEGRAM == null ? Set.of() : Set.copyOf(value.TELEGRAM));
        result.put("vk", value.VK == null ? Set.of() : Set.copyOf(value.VK));
        result.put("discord", value.DISCORD == null ? Set.of() : Set.copyOf(value.DISCORD));
        return result;
    }

    private static LinkSettings links(MessengersFile.Link source) {
        MessengersFile.Link value = source != null ? source : new MessengersFile.Link();
        return new LinkSettings(value.REMIND,
            time(value.REMIND_AFTER),
            value.REQUIRED_ON_SERVERS != null ? Set.copyOf(value.REQUIRED_ON_SERVERS) : Set.of(),
            value.BYPASS_PERMISSION,
            unlinkPlaces(value.UNLINK),
            value.UNLINK_PERMISSION,
            value.FIGURE);
    }

    private static JournalSettings journal(MainFile.Logs source) {
        MainFile.Logs value = source != null ? source : new MainFile.Logs();
        return new JournalSettings(value.FOLDER,
            Math.max(1, value.ROTATE_SIZE_MB) * (1L << 20),
            part(value.REGISTRATIONS), part(value.LOGINS), part(value.PASSWORD_CHANGES));
    }

    private static JournalSettings.Part part(MainFile.LogPart part) {
        return part == null ? JournalSettings.Part.OFF
            : new JournalSettings.Part(part.FILE, part.CONSOLE);
    }

    private static CommandSettings commands(CommandsFile source, MainFile.Login login) {
        CommandsFile value = source != null ? source : new CommandsFile();
        Map<String, CommandSettings.Command> result = new LinkedHashMap<>();
        result.put("auth", command(value.AUTH));
        result.put("register", command(value.REGISTER));
        result.put("login", command(value.LOGIN));
        result.put("logout", command(value.LOGOUT));
        result.put("changepassword", command(value.CHANGEPASSWORD));
        result.put("totp", command(value.TOTP));
        result.put("unregister", command(value.UNREGISTER));
        result.put("status", command(value.STATUS));
        result.put("link", command(value.LINK));
        return new CommandSettings(result, value.SHORTCUTS, login.PASSWORD_IN_CHAT);
    }

    private static CommandSettings.Command command(CommandsFile.Command entry) {
        CommandsFile.Command value = entry != null ? entry : new CommandsFile.Command();
        return new CommandSettings.Command(
            value.ENABLED, value.ALIASES, time(value.COOLDOWN), value.PERMISSION);
    }

    /** Команды до входа: из списка плюс все алиасы и ярлыки команд входа, чтобы свои алиасы не блокировались. */
    private static Set<String> allowedBeforeLogin(List<String> configured,
                                                  CommandSettings commands) {
        Set<String> allowed = new HashSet<>();
        if (configured != null) {
            for (String name : configured) {
                if (name != null && !name.isBlank()) {
                    allowed.add(name.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
                }
            }
        }
        for (String name : CommandSettings.NAMES) {
            List<String> names = commands.namesOf(name);
            if (names.stream().anyMatch(allowed::contains)) {
                allowed.addAll(names);
            }
        }
        commands.shortcuts().forEach((shortcut, target) -> {
            String root = target.split("\\s+")[0].toLowerCase(Locale.ROOT);
            if (allowed.contains(root)) {
                allowed.add(shortcut);
            }
        });
        return Set.copyOf(allowed);
    }

    private static String locale(String value) throws IOException {
        String normalized = value != null ? value.trim().toLowerCase(Locale.ROOT) : "ru";
        if ("ru".equals(normalized) || "en".equals(normalized)) {
            return normalized;
        }
        throw new IOException("Неподдерживаемая локаль '" + value + "'. Доступные значения: ru, en.");
    }

    private static String trimEndSlashes(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }
}
