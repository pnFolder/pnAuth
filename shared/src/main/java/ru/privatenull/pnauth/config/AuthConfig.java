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
    ru.privatenull.pnauth.config.settings.BackupSettings backup,
    ru.privatenull.pnauth.message.DisplayFormats formats,
    ru.privatenull.pnauth.config.settings.CommandSettings commands,
    ru.privatenull.pnauth.config.settings.LinkSettings links,
    ru.privatenull.pnauth.config.settings.JournalSettings journal,
    Map<String, Object> texts,
    ru.privatenull.pnauth.config.settings.HttpSettings http,
    ru.privatenull.pnauth.config.files.MessengersFile messengers,
    ru.privatenull.pnauth.config.settings.SecurityAlertSettings securityAlerts,
    boolean singleSession,
    ru.privatenull.pnauth.config.settings.LoginKicks loginKicks
) {
    /** Тексты из папки texts/: ключ в kebab-case → текст. Настройки ботов — {@link #messengers()}. */
    public AuthConfig {
        texts = texts == null ? Map.of() : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(texts));
        messengers = messengers == null ? new ru.privatenull.pnauth.config.files.MessengersFile() : messengers;
        loginKicks = loginKicks == null ? ru.privatenull.pnauth.config.settings.LoginKicks.DEFAULTS : loginKicks;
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
        MainFile.Login login = or(main.login, MainFile.Login::new);
        MainFile.BeforeLogin beforeLogin = or(main.beforeLogin, MainFile.BeforeLogin::new);
        MainFile.Interface ui = or(main.ui, MainFile.Interface::new);
        MainFile.Dialogs dialogs = or(ui.dialogs, MainFile.Dialogs::new);
        MainFile.BossBar bossbar = or(ui.bossbar, MainFile.BossBar::new);
        SecurityFile.Password password = or(security.password, SecurityFile.Password::new);
        SecurityFile.Leaks leaks = or(password.leaks, SecurityFile.Leaks::new);
        SecurityFile.Attempts attempts = or(security.attempts, SecurityFile.Attempts::new);
        SecurityFile.RejoinDelay rejoin = or(security.rejoinDelay, SecurityFile.RejoinDelay::new);
        SecurityFile.Nickname nickname = or(security.nickname, SecurityFile.Nickname::new);
        SecurityFile.AccountsPerIp accounts = or(security.accountsPerIp, SecurityFile.AccountsPerIp::new);
        SecurityFile.Alerts alerts = or(accounts.alerts, SecurityFile.Alerts::new);
        SecurityFile.Hashing hashing = or(security.hashing, SecurityFile.Hashing::new);
        SecurityFile.Argon2 argon2 = or(hashing.argon2, SecurityFile.Argon2::new);
        LoginMethodsFile.Session session = or(methods.session, LoginMethodsFile.Session::new);
        LoginMethodsFile.Premium premium = or(methods.premium, LoginMethodsFile.Premium::new);
        LoginMethodsFile.Totp totp = or(methods.totp, LoginMethodsFile.Totp::new);
        LoginMethodsFile.Captcha captcha = or(methods.captcha, LoginMethodsFile.Captcha::new);
        LoginMethodsFile.Protection protection = or(captcha.protection, LoginMethodsFile.Protection::new);
        LoginMethodsFile.MapCaptcha mapCaptcha = or(captcha.map, LoginMethodsFile.MapCaptcha::new);
        LoginMethodsFile.ChatCaptcha chatCaptcha = or(captcha.chat, LoginMethodsFile.ChatCaptcha::new);
        PaperFile.Point waiting = or(paper.waitingPoint, PaperFile.Point::new);
        PaperFile.AfterLogin afterLogin = or(paper.afterLogin, PaperFile.AfterLogin::new);
        PaperFile.Block block = or(paper.block, PaperFile.Block::new);
        migrateLegacyPicoLimboSource(limbo);

        List<ParsedServerTarget> authTargets = serverTargets(servers.auth, "servers.yml → auth", true, true, limbo);
        List<ParsedServerTarget> backendTargets = serverTargets(servers.backend, "servers.yml → backend", false, false, limbo);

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
            defaultServerLimit = java.util.Collections.max(serverLimits.values());
        }

        AuthSettings defaults = AuthSettings.defaults();
        ru.privatenull.pnauth.flow.ScreenPacing.configure(time(ui.checkingTime), time(ui.welcomeTime),
            time(ui.errorTime));
        ru.privatenull.pnauth.flow.OnlinePresence.timeout(time(
            or(or(yaml.network, ru.privatenull.pnauth.config.files.NetworkFile::new).cluster,
                ru.privatenull.pnauth.config.files.NetworkFile.Cluster::new).sessionTimeout));
        var network = or(or(yaml.network, ru.privatenull.pnauth.config.files.NetworkFile::new).cluster,
            ru.privatenull.pnauth.config.files.NetworkFile.Cluster::new);
        ru.privatenull.pnauth.config.HubConfigSync.interval(time(
            or(network.hub, ru.privatenull.pnauth.config.files.NetworkFile.Hub::new).checkEvery));
        ru.privatenull.pnauth.cluster.BotLeader.configure(time(network.botLease), network.botNode);
        ru.privatenull.pnauth.flow.ScreenPacing.motion(time(ui.fadeTime), time(ui.animationTime));
        ru.privatenull.pnauth.security.password.PasswordHasher.parallelism(hashing.maxParallel);
        AuthSettings authSettings = new AuthSettings(
            password.minLength,
            password.maxLength,
            attempts.max,
            time(attempts.lockout),
            hashing.pbkdf2Iterations,
            nickname.pattern,
            enumValue(hashing.algorithm, defaults.hashAlgorithm()),
            hashing.bcryptCost,
            argon2.iterations,
            argon2.memoryKb,
            argon2.parallelism,
            new ru.privatenull.pnauth.config.settings.PasswordRules(
                password.forbidUsername,
                password.forbidCommon,
                password.forbiddenWords,
                leaks.checkOnRegister,
                leaks.url,
                max(time(leaks.timeout), Duration.ofMillis(500)),
                password.forbidOnlyDigits,
                password.minDigits,
                password.minLetters,
                leaks.minCount,
                leaks.cacheSize,
                leaks.warnOnLogin,
                leaks.fallbackUrl)
        ).withRejoin(ru.privatenull.pnauth.config.settings.RejoinSettings.ofSeconds(
            (int) time(rejoin.afterFailedLogin).toSeconds(), (int) time(rejoin.afterPlay).toSeconds()))
            .withNames(new AuthSettings.NameRules(nickname.checkOnJoin, nickname.requireOriginalCase));

        List<String> authServerNames = authTargets.stream().map(ParsedServerTarget::name).toList();
        List<String> backendServerNames = backendTargets.stream().map(ParsedServerTarget::name).toList();

        ru.privatenull.pnauth.config.settings.CommandSettings commandSettings = commands(yaml.commands, login);
        return new AuthConfig(
            locale(main.locale),
            storage(database, configFile, fallbackJdbcUrl),
            authSettings,
            new ProxySettings(
                servers.requireAuthBeforeServer,
                authServerNames,
                backendServerNames,
                lowerCaseKeys(servers.forcedHosts),
                enumValue(servers.balancer, ServerBalancerMode.LEAST_PLAYERS),
                defaultServerLimit,
                serverLimits,
                serverTypes
            ).withOwnRefusal("PNAUTH".equalsIgnoreCase(String.valueOf(servers.refusalMessage).trim())),
            new AccessSettings(
                beforeLogin.blockChat,
                beforeLogin.blockMovement,
                allowedBeforeLogin(beforeLogin.allowedCommands, commandSettings)
            ),
            new FeatureSettings(
                premium.enabled,
                session.enabled,
                time(session.lifetime),
                time(login.timeout),
                time(login.remindEvery),
                attempts.ipBan,
                time(attempts.ipBanTime),
                accounts.maxOnline,
                accounts.maxRegistered,
                accounts.ignoreIps != null ? Set.copyOf(accounts.ignoreIps) : Set.of(),
                totp.enabled,
                totp.maxAttempts,
                time(totp.lockout),
                time(totp.setupTime),
                totp.issuer,
                totp.recoveryCodes,
                password.repeatOnRegister,
                new DialogSettings(
                    dialogs.enabled,
                    dialogs.fallbackToCommands,
                    dialogs.allowPlayerPreference,
                    dialogs.minClientProtocol,
                    dialogs.reopenOnFailure
                ),
                new CaptchaSettings(
                    captcha.enabled,
                    time(captcha.answerTime),
                    chatCaptcha.tasks,
                    chatCaptcha.styles,
                    captcha.modes,
                    new ru.privatenull.pnauth.config.settings.CaptchaImageSettings(
                        mapCaptcha.tasks,
                        mapCaptcha.minLength,
                        mapCaptcha.maxLength,
                        mapCaptcha.alphabet,
                        mapCaptcha.effects,
                        mapCaptcha.randomEffects
                    ),
                    new ru.privatenull.pnauth.config.settings.CaptchaProtection(
                        protection.enabled,
                        protection.maxFailures,
                        time(protection.window),
                        durations(protection.blockTimes, "login-methods.yml → captcha.protection.block-times"),
                        time(protection.forgetAfter),
                        protection.freeRerolls,
                        protection.ignoreIps != null ? Set.copyOf(protection.ignoreIps) : Set.of()
                    )
                ),
                ui.title,
                ui.actionbar,
                new AuthBossBarSettings(
                    bossbar.enabled,
                    enumValue(bossbar.color, BossBarColor.GREEN),
                    enumValue(bossbar.overlay, BossBarOverlay.PROGRESS),
                    bossbar.dynamicColor
                ),
                new ru.privatenull.pnauth.config.settings.MultiAccountSettings(
                    accounts.showNames,
                    alerts.enabled,
                    alerts.from,
                    alerts.onRegister,
                    alerts.onRefused,
                    accounts.recentDays
                )
            ).withSessionRules(new ru.privatenull.pnauth.config.settings.SessionRules(
                session.ignoreIps != null ? Set.copyOf(session.ignoreIps) : Set.of(),
                time(login.registerTimeout),
                clientCheck(or(session.client, LoginMethodsFile.Client::new)))),
            new LimboSettings(
                limbo.provider,
                limbo.enabled,
                limbo.serverName,
                limbo.host,
                limbo.port,
                limbo.autoDownload,
                limbo.downloadBaseUrl,
                limbo.downloadSha256,
                new ru.privatenull.pnauth.config.settings.LimboWorld(
                    limbo.world.dimension,
                    limbo.world.schematic,
                    limbo.world.spawn.x,
                    limbo.world.spawn.y,
                    limbo.world.spawn.z,
                    limbo.world.spawn.yaw,
                    limbo.world.spawn.pitch,
                    limbo.world.gameMode,
                    limbo.world.allowFlight,
                    limbo.world.reducedDebugInfo,
                    limbo.world.viewDistance,
                    limbo.world.time,
                    limbo.world.lockTime
                ),
                ru.privatenull.pnauth.config.settings.LimboForwarding.of(
                    limbo.forwarding.mode, SecretResolver.resolve(limbo.forwarding.secret),
                    limbo.forwarding.tokens == null ? null : limbo.forwarding.tokens.stream().map(SecretResolver::resolve).toList()),
                limbo.customToml,
                new ru.privatenull.pnauth.config.settings.LimboProcess(
                    limbo.version, limbo.java, limbo.memoryMb, limbo.jvmFlags, limbo.acceptEula, limbo.weather)
            ),
            new PaperSettings(
                waiting.enabled,
                waiting.world,
                waiting.x,
                waiting.y,
                waiting.z,
                waiting.yaw,
                waiting.pitch,
                enumValue(afterLogin.destination, PaperSettings.SuccessDestination.ORIGINAL),
                afterLogin.world,
                afterLogin.x,
                afterLogin.y,
                afterLogin.z,
                afterLogin.yaw,
                afterLogin.pitch,
                time(afterLogin.delay).toMillis(),
                block.movement,
                block.chat,
                block.commands,
                block.interaction,
                block.breaking,
                block.placing,
                block.inventory
            ),
            main.textFormat != null ? main.textFormat : MessageFormat.MINI_MESSAGE,
            cluster(or(yaml.network, NetworkFile::new).cluster),
            backup(or(database.backup, DatabaseFile.Backup::new)),
            formats(main.formats, locale(main.locale), ui.ghast).withStepsStyle(steps(ui.steps).withWaiting(waiting(ui.waiting))),
            commandSettings,
            links(or(yaml.messengers, MessengersFile::new).link),
            journal(main.logs),
            yaml.texts,
            http(or(yaml.network, NetworkFile::new).proxy),
            or(yaml.messengers, MessengersFile::new),
            securityAlerts(or(main.login, MainFile.Login::new).passwordAlerts),
            or(or(yaml.network, NetworkFile::new).cluster, NetworkFile.Cluster::new).singleSession,
            loginKicks(login.kick, time(attempts.lockout), time(totp.lockout))
        );
    }

    private static ru.privatenull.pnauth.config.settings.LoginKicks loginKicks(MainFile.Kick value, Duration lockout,
                                                                               Duration totpLockout) {
        MainFile.Kick kick = or(value, MainFile.Kick::new);
        return new ru.privatenull.pnauth.config.settings.LoginKicks(kick.onLockout, kick.onDenied, kick.onExpired,
            lockout, totpLockout);
    }

    private static ru.privatenull.pnauth.config.settings.SecurityAlertSettings securityAlerts(MainFile.PasswordAlerts value) {
        MainFile.PasswordAlerts alerts = or(value, MainFile.PasswordAlerts::new);
        return new ru.privatenull.pnauth.config.settings.SecurityAlertSettings(alerts.enabled, alerts.notifyFrom,
            alerts.messenger, alerts.onJoin, alerts.keep, time(alerts.repeatEvery),
            time(alerts.mergeWithin));
    }

    private static ru.privatenull.pnauth.message.StepsStyle steps(MainFile.Steps value) {
        MainFile.Steps steps = or(value, MainFile.Steps::new);
        MainFile.StepBar bar = or(steps.bossbar, MainFile.StepBar::new);
        return new ru.privatenull.pnauth.message.StepsStyle(steps.enabled, steps.figure, steps.chatGap,
            time(steps.repeatEvery), time(steps.afterError), time(steps.hurryAt),
            new ru.privatenull.pnauth.message.StepsStyle.Bar(bar.enabled, bar.color, bar.overlay, bar.dynamicColor, bar.fill, bar.errorColor),
            steps.screenTitle, null);
    }

    private static ru.privatenull.pnauth.message.StepsStyle.Waiting waiting(MainFile.Waiting value) {
        MainFile.Waiting waiting = or(value, MainFile.Waiting::new);
        return new ru.privatenull.pnauth.message.StepsStyle.Waiting(waiting.enabled, waiting.bossbar, waiting.color,
            waiting.overlay, waiting.title, waiting.chat,
            time(waiting.repeatEvery), waiting.showHint, waiting.showTime);
    }

    private static <T> T or(T value, java.util.function.Supplier<T> fallback) {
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
        java.util.regex.Matcher part = java.util.regex.Pattern.compile("([0-9]+) *(ms|mo|s|m|h|d|w|y)").matcher(source);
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

    private static ru.privatenull.pnauth.config.settings.BackupSettings backup(DatabaseFile.Backup backup) {
        Duration every = time(backup.every);
        return new ru.privatenull.pnauth.config.settings.BackupSettings(backup.enabled,
            every.compareTo(Duration.ofHours(1)) < 0 ? Duration.ofHours(1) : every, backup.keep, backup.folder);
    }

    private static ClusterSettings cluster(NetworkFile.Cluster source) {
        NetworkFile.Cluster value = source != null ? source : new NetworkFile.Cluster();
        ClusterMode mode;
        try {
            mode = ClusterMode.valueOf(value.mode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(
                "network.yml → cluster.mode: неизвестный режим '" + value.mode + "'. Можно: STANDALONE, SHARED_DATABASE, REDIS, HUB.",
                error
            );
        }
        NetworkFile.Redis redis = or(value.redis, NetworkFile.Redis::new);
        NetworkFile.Hub hub = or(value.hub, NetworkFile.Hub::new);
        return new ClusterSettings(
            mode,
            value.nodeId.trim(),
            new ClusterSettings.Redis(SecretResolver.resolve(redis.uri), redis.stream.trim()),
            new ClusterSettings.Hub(
                trimEndSlashes(hub.url),
                hub.clientId.trim(),
                SecretResolver.resolve(hub.clientSecret),
                (int) Math.min(Integer.MAX_VALUE, time(hub.timeout).toMillis())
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
            String name = target.server.trim();
            if (name.isEmpty()) {
                throw new IOException(
                    "Поле " + path + " [" + (index + 1) + "] server не может быть пустым. "
                        + "Укажите имя сервера или маршрута."
                );
            }
            if (target.online < 1) {
                throw new IOException(
                    "Поле " + path + " [" + (index + 1) + "] online для сервера '" + name + "' равен " + target.online + ". "
                        + "Укажите значение больше 0."
                );
            }
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException(
                    "Раздел " + path + " содержит дубликат сервера '" + name + "'. "
                        + "Удалите повторяющуюся запись."
                );
            }

            ServerTargetType type = (allowLimbo && limbo.enabled && name.equalsIgnoreCase(limbo.serverName))
                ? ServerTargetType.LIMBO
                : ServerTargetType.SERVER;

            if (!allowLimbo && limbo.enabled && name.equalsIgnoreCase(limbo.serverName)) {
                throw new IOException(
                    "Сервер '" + name + "' в " + path + " совпадает с именем Limbo (limbo.yml → server-name: " + limbo.serverName + "). "
                        + "Переименуйте сервер или Limbo."
                );
            }

            result.add(new ParsedServerTarget(name, target.online, type));
        }
        return result;
    }

    private static StorageConfig storage(
        DatabaseFile database,
        Path configFile,
        String fallbackJdbcUrl
    ) throws IOException {
        String type = database.type != null ? database.type.trim().toUpperCase(Locale.ROOT) : "";
        if ("SQLITE".equals(type) || "H2".equals(type)) {
            if ((database.file == null || database.file.isBlank())
                && fallbackJdbcUrl != null && !fallbackJdbcUrl.isBlank()) {
                return new StorageConfig(fallbackJdbcUrl, "", "");
            }
            if (database.file == null || database.file.isBlank()) {
                throw new IOException("Путь к файлу базы данных database.file не указан. Укажите имя файла, например auth.db.");
            }
            Path file = Path.of(database.file);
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
            DatabaseFile.Connection connection = or(database.connection, DatabaseFile.Connection::new);
            int port = connection.port > 0 ? connection.port : ("POSTGRESQL".equals(type) ? 5432 : 3306);
            if (connection.host == null || connection.host.isBlank()
                || connection.database == null || connection.database.isBlank()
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
            String timezone = (connection.timezone == null || connection.timezone.isBlank())
                ? "UTC"
                : connection.timezone;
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
                case "MYSQL" -> "sslMode=" + (connection.ssl ? "VERIFY_IDENTITY" : "DISABLED")
                    + "&serverTimezone=" + timezone;
                case "MARIADB" -> "sslMode=" + (connection.ssl ? "VERIFY_FULL" : "DISABLE")
                    + "&serverTimezone=" + timezone;
                case "POSTGRESQL" -> "sslmode=" + (connection.ssl ? "verify-full" : "disable");
                default -> throw new IllegalStateException("Unexpected database type: " + type);
            };
            return new StorageConfig(
                "jdbc:" + scheme + "://" + connection.host + ":" + port + "/" + connection.database + "?" + query,
                connection.username != null ? connection.username : "",
                connection.password != null ? connection.password : ""
            );
        }
        if ("JDBC".equals(type)) {
            if (database.url == null || database.url.isBlank()) {
                throw new IOException("Параметр database.url не может быть пустым при database.type: JDBC. Укажите JDBC-строку подключения.");
            }
            DatabaseFile.Connection connection = or(database.connection, DatabaseFile.Connection::new);
            return new StorageConfig(
                database.url,
                connection.username != null ? connection.username : "",
                connection.password != null ? connection.password : ""
            );
        }
        throw new IOException(
            "Неизвестный тип базы данных database.type: '" + database.type + "'. "
                + "Доступные варианты: SQLITE, H2, MYSQL, MARIADB, POSTGRESQL, JDBC."
        );
    }

    private static ru.privatenull.pnauth.config.settings.ClientCheck clientCheck(
        LoginMethodsFile.Client client) {
        Set<String> traits = new java.util.LinkedHashSet<>();
        if (client.enabled) {
            if (client.version) traits.add("version");
            if (client.brand) traits.add("brand");
            if (client.language) traits.add("language");
            if (client.viewDistance) traits.add("view-distance");
            if (client.mainHand) traits.add("main-hand");
            if (client.skinParts) traits.add("skin-parts");
            if (client.address) traits.add("address");
        }
        return new ru.privatenull.pnauth.config.settings.ClientCheck(traits, client.allowedDifferences,
            time(client.wait), client.notifyPlayer);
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
        if (LEGACY_FORK_DOWNLOAD.equals(limbo.downloadBaseUrl)
            || LEGACY_FORK_SHA256.equalsIgnoreCase(limbo.downloadSha256)) {
            limbo.downloadBaseUrl = LimboSettings.OFFICIAL_DOWNLOAD_BASE_URL;
            limbo.downloadSha256 = LimboSettings.OFFICIAL_DOWNLOAD_SHA256;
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

    private static ru.privatenull.pnauth.message.GhastStyle ghast(MainFile.Ghast source) {
        MainFile.Ghast value = source != null ? source : new MainFile.Ghast();
        return new ru.privatenull.pnauth.message.GhastStyle(
            value.enabled, value.shape, value.bodyColors, value.emptyColor, value.faceColors);
    }

    private static ru.privatenull.pnauth.message.DisplayFormats formats(MainFile.Formats source, String locale,
                                                                        MainFile.Ghast ghast) throws IOException {
        MainFile.Formats value = source != null ? source : new MainFile.Formats();
        MainFile.DateFormat date = value.date != null ? value.date : new MainFile.DateFormat();
        MainFile.ListFormat list = value.list != null ? value.list : new MainFile.ListFormat();
        ru.privatenull.pnauth.message.DisplayFormats defaults = ru.privatenull.pnauth.message.DisplayFormats.defaults(locale);
        ZoneId zone;
        try {
            zone = date.zone == null || date.zone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(date.zone.trim());
        } catch (RuntimeException error) {
            throw new IOException("Неизвестный часовой пояс config.yml → formats.date.zone: '" + date.zone
                + "'. Пример: Europe/Moscow, UTC. Список: https://en.wikipedia.org/wiki/List_of_tz_database_time_zones", error);
        }
        Locale dateLocale = date.locale == null || date.locale.isBlank()
            ? defaults.dateLocale() : Locale.forLanguageTag(date.locale.trim().replace('_', '-'));
        try {
            return new ru.privatenull.pnauth.message.DisplayFormats(
                date.pattern,
                dateLocale,
                zone,
                enumValue(value.duration, ru.privatenull.pnauth.message.DisplayFormats.DurationStyle.MEDIUM),
                defaults.russian(),
                list.separator == null || list.separator.isEmpty() ? defaults.separator() : list.separator,
                list.lastSeparator == null || list.lastSeparator.isEmpty() ? defaults.lastSeparator() : list.lastSeparator)
                .withGhast(ghast(ghast));
        } catch (IllegalArgumentException error) {
            throw new IOException("Неверный шаблон даты config.yml → formats.date.pattern: '" + date.pattern + "'. " + error.getMessage()
                + " Пример: dd.MM.yyyy HH:mm.", error);
        }
    }

    private static ru.privatenull.pnauth.config.settings.HttpSettings http(NetworkFile.Proxy source) throws IOException {
        NetworkFile.Proxy value = source != null ? source : new NetworkFile.Proxy();
        NetworkFile.Services svc = or(value.services, NetworkFile.Services::new);
        try {
            Duration timeout = time(value.timeout);
            if (timeout.isZero()) {
                throw new IllegalArgumentException("timeout должен быть больше 0.");
            }
            Map<String, String> routes = new LinkedHashMap<>();
            routes.put(ru.privatenull.pnauth.config.settings.HttpSettings.TELEGRAM, route(svc.telegram));
            routes.put(ru.privatenull.pnauth.config.settings.HttpSettings.DISCORD, route(svc.discord));
            routes.put(ru.privatenull.pnauth.config.settings.HttpSettings.VK, route(svc.vk));
            routes.put(ru.privatenull.pnauth.config.settings.HttpSettings.LEAK_CHECK, route(svc.leakCheck));
            routes.put(ru.privatenull.pnauth.config.settings.HttpSettings.HUB, route(svc.hub));
            routes.put(ru.privatenull.pnauth.config.settings.HttpSettings.DOWNLOADS, route(svc.downloads));
            return ru.privatenull.pnauth.config.settings.HttpSettings.fromRoutes(
                ru.privatenull.pnauth.config.settings.HttpSettings.parse(SecretResolver.resolve(value.address)),
                routes,
                SecretResolver::resolve,
                timeout,
                ru.privatenull.pnauth.config.settings.HttpSettings.parseHeaders(value.headers, SecretResolver::resolve)
            );
        } catch (IllegalArgumentException error) {
            throw new IOException("network.yml → proxy: " + error.getMessage(), error);
        }
    }

    private static String route(Object value) {
        return value == null ? "false" : String.valueOf(value).trim();
    }

    private static java.util.Map<String, Set<String>> unlinkPlaces(MessengersFile.Unlink source) {
        MessengersFile.Unlink value = source != null ? source : new MessengersFile.Unlink();
        java.util.Map<String, Set<String>> result = new java.util.HashMap<>();
        result.put("telegram", value.telegram == null ? Set.of() : Set.copyOf(value.telegram));
        result.put("vk", value.vk == null ? Set.of() : Set.copyOf(value.vk));
        result.put("discord", value.discord == null ? Set.of() : Set.copyOf(value.discord));
        return result;
    }

    private static ru.privatenull.pnauth.config.settings.LinkSettings links(MessengersFile.Link source) {
        MessengersFile.Link value = source != null ? source : new MessengersFile.Link();
        return new ru.privatenull.pnauth.config.settings.LinkSettings(value.remind,
            time(value.remindAfter),
            value.requiredOnServers != null ? Set.copyOf(value.requiredOnServers) : Set.of(),
            value.bypassPermission,
            unlinkPlaces(value.unlink),
            value.unlinkPermission,
            value.figure);
    }

    private static ru.privatenull.pnauth.config.settings.JournalSettings journal(MainFile.Logs source) {
        MainFile.Logs value = source != null ? source : new MainFile.Logs();
        return new ru.privatenull.pnauth.config.settings.JournalSettings(value.folder,
            Math.max(1, value.rotateSizeMb) * (1L << 20),
            part(value.registrations), part(value.logins), part(value.passwordChanges));
    }

    private static ru.privatenull.pnauth.config.settings.JournalSettings.Part part(MainFile.LogPart part) {
        return part == null ? ru.privatenull.pnauth.config.settings.JournalSettings.Part.OFF
            : new ru.privatenull.pnauth.config.settings.JournalSettings.Part(part.file, part.console);
    }

    private static ru.privatenull.pnauth.config.settings.CommandSettings commands(CommandsFile source, MainFile.Login login) {
        CommandsFile value = source != null ? source : new CommandsFile();
        Map<String, ru.privatenull.pnauth.config.settings.CommandSettings.Command> result = new LinkedHashMap<>();
        result.put("auth", command(value.auth));
        result.put("register", command(value.register));
        result.put("login", command(value.login));
        result.put("logout", command(value.logout));
        result.put("changepassword", command(value.changepassword));
        result.put("totp", command(value.totp));
        result.put("unregister", command(value.unregister));
        result.put("status", command(value.status));
        result.put("link", command(value.link));
        return new ru.privatenull.pnauth.config.settings.CommandSettings(result, value.shortcuts, login.passwordInChat);
    }

    private static ru.privatenull.pnauth.config.settings.CommandSettings.Command command(CommandsFile.Command entry) {
        CommandsFile.Command value = entry != null ? entry : new CommandsFile.Command();
        return new ru.privatenull.pnauth.config.settings.CommandSettings.Command(
            value.enabled, value.aliases, time(value.cooldown), value.permission);
    }

    /** Команды до входа: из списка плюс все алиасы и ярлыки команд входа, чтобы свои алиасы не блокировались. */
    private static Set<String> allowedBeforeLogin(List<String> configured,
                                                  ru.privatenull.pnauth.config.settings.CommandSettings commands) {
        Set<String> allowed = new HashSet<>();
        if (configured != null) {
            for (String name : configured) {
                if (name != null && !name.isBlank()) {
                    allowed.add(name.trim().toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
                }
            }
        }
        for (String name : ru.privatenull.pnauth.config.settings.CommandSettings.NAMES) {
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
