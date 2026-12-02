package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.config.settings.AccessSettings;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.config.settings.CaptchaSettings;
import ru.privatenull.pnauth.config.settings.ClusterSettings;
import ru.privatenull.pnauth.config.settings.DialogSettings;
import ru.privatenull.pnauth.config.settings.ExternalVerificationSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.config.settings.PaperSettings;
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.config.settings.ServerTargetType;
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
    ProcessingTitleSettings processingTitle,
    ExternalVerificationSettings externalVerification,
    ClusterSettings cluster
) {
    public record StorageConfig(String url, String username, String password) {
    }

    public static final int CURRENT_SCHEMA_VERSION = 14;
    private static final String LEGACY_FORK_DOWNLOAD =
        "https://github.com/pnFolder/PicoLimbo/releases/download/v1.13.2-pn.2%2Bmc26.2/";
    private static final String LEGACY_FORK_SHA256 =
        "701ad39c987e01edc659198d166e91d91a3182b8ae7df3bcc7c8366629089e13";

    public static AuthConfig fromYaml(PnAuthYamlConfig yaml, Path configFile, String fallbackJdbcUrl) throws IOException {
        if (yaml.configVersion > CURRENT_SCHEMA_VERSION) {
            throw new IOException(
                "config.yml uses unsupported schema version " + yaml.configVersion
                    + "; this pnAuth build supports up to " + CURRENT_SCHEMA_VERSION
            );
        }
        PnAuthYamlConfig.Database database = yaml.database != null ? yaml.database : new PnAuthYamlConfig.Database();
        PnAuthYamlConfig.Servers servers = yaml.servers != null ? yaml.servers : new PnAuthYamlConfig.Servers();
        PnAuthYamlConfig.Security security = yaml.security != null ? yaml.security : new PnAuthYamlConfig.Security();
        PnAuthYamlConfig.Validation validation = yaml.validation != null ? yaml.validation : new PnAuthYamlConfig.Validation();
        PnAuthYamlConfig.Access access = yaml.access != null ? yaml.access : new PnAuthYamlConfig.Access();
        PnAuthYamlConfig.Limits limits = yaml.limits != null ? yaml.limits : new PnAuthYamlConfig.Limits();
        PnAuthYamlConfig.Features features = yaml.features != null ? yaml.features : new PnAuthYamlConfig.Features();
        PnAuthYamlConfig.Ui ui = yaml.ui != null ? yaml.ui : new PnAuthYamlConfig.Ui();
        PnAuthYamlConfig.Limbo limbo = yaml.limbo != null ? yaml.limbo : new PnAuthYamlConfig.Limbo();
        PnAuthYamlConfig.Paper paper = yaml.paper != null ? yaml.paper : new PnAuthYamlConfig.Paper();
        PnAuthYamlConfig.ExternalVerification external =
            yaml.externalVerification != null ? yaml.externalVerification : new PnAuthYamlConfig.ExternalVerification();
        PnAuthYamlConfig.Cluster cluster = yaml.cluster != null ? yaml.cluster : new PnAuthYamlConfig.Cluster();
        PnAuthYamlConfig.Paper.Teleport teleport =
            paper.teleport != null ? paper.teleport : new PnAuthYamlConfig.Paper.Teleport();
        PnAuthYamlConfig.Paper.SuccessTeleport successTeleport =
            paper.successTeleport != null ? paper.successTeleport : new PnAuthYamlConfig.Paper.SuccessTeleport();
        PnAuthYamlConfig.Paper.Restrictions restrictions =
            paper.restrictions != null ? paper.restrictions : new PnAuthYamlConfig.Paper.Restrictions();
        PnAuthYamlConfig.Security.Password password =
            security.password != null ? security.password : new PnAuthYamlConfig.Security.Password();
        PnAuthYamlConfig.Security.Login login =
            security.login != null ? security.login : new PnAuthYamlConfig.Security.Login();
        PnAuthYamlConfig.Security.Hashing hashing =
            security.hashing != null ? security.hashing : new PnAuthYamlConfig.Security.Hashing();
        PnAuthYamlConfig.Features.Premium premium =
            features.premium != null ? features.premium : new PnAuthYamlConfig.Features.Premium();
        PnAuthYamlConfig.Features.Session session =
            features.session != null ? features.session : new PnAuthYamlConfig.Features.Session();
        PnAuthYamlConfig.Features.Totp totp =
            features.totp != null ? features.totp : new PnAuthYamlConfig.Features.Totp();
        PnAuthYamlConfig.Features.Captcha captcha =
            features.captcha != null ? features.captcha : new PnAuthYamlConfig.Features.Captcha();
        PnAuthYamlConfig.Ui.Dialogs dialogs =
            ui.dialogs != null ? ui.dialogs : new PnAuthYamlConfig.Ui.Dialogs();
        PnAuthYamlConfig.Ui.ProcessingTitle processingTitle =
            ui.processingTitle != null ? ui.processingTitle : new PnAuthYamlConfig.Ui.ProcessingTitle();
        migrateLegacyPicoLimboSource(limbo);

        List<ParsedServerTarget> authTargets = serverTargets(servers.auth, "servers.auth", true, true, limbo);
        List<ParsedServerTarget> backendTargets = serverTargets(servers.backend, "servers.backend", false, false, limbo);

        Set<String> authNames = new HashSet<>();
        for (ParsedServerTarget target : authTargets) {
            authNames.add(target.name().toLowerCase(Locale.ROOT));
        }
        for (ParsedServerTarget target : backendTargets) {
            if (authNames.contains(target.name().toLowerCase(Locale.ROOT))) {
                throw new IOException(
                    "Server '" + target.name() + "' cannot be both AUTH (servers.auth) and BACKEND (servers.backend). "
                        + "Put each server in exactly one routing group."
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
                    "Server '" + target.name() + "' has conflicting online limits (" + existing + " and " + target.online() + "). "
                        + "Each proxy server must have one online limit."
                );
            }
            serverTypes.put(target.name().toLowerCase(Locale.ROOT), target.type());
        }
        int defaultServerLimit = 100;
        if (!serverLimits.isEmpty()) {
            int max = Integer.MIN_VALUE;
            for (int limit : serverLimits.values()) {
                if (limit > max) {
                    max = limit;
                }
            }
            defaultServerLimit = max;
        }

        AuthSettings defaults = AuthSettings.defaults();
        AuthSettings authSettings = new AuthSettings(
            password.minLength,
            password.maxLength,
            login.maxAttempts,
            Duration.ofSeconds(login.lockoutSeconds),
            hashing.pbkdf2Iterations,
            validation.usernamePattern,
            enumValue(hashing.algorithm, defaults.hashAlgorithm()),
            hashing.bcryptCost,
            hashing.argon2Iterations,
            hashing.argon2MemoryKb,
            hashing.argon2Parallelism
        );

        List<String> authServerNames = new ArrayList<>(authTargets.size());
        for (ParsedServerTarget target : authTargets) {
            authServerNames.add(target.name());
        }
        List<String> backendServerNames = new ArrayList<>(backendTargets.size());
        for (ParsedServerTarget target : backendTargets) {
            backendServerNames.add(target.name());
        }

        return new AuthConfig(
            locale(yaml.locale),
            storage(database, configFile, fallbackJdbcUrl),
            authSettings,
            new ProxySettings(
                servers.requireAuthBeforeServer,
                authServerNames,
                backendServerNames,
                lowerCaseKeys(servers.forcedHosts),
                enumValue(servers.balancerMode, ServerBalancerMode.LEAST_PLAYERS),
                defaultServerLimit,
                serverLimits,
                serverTypes
            ),
            new AccessSettings(
                access.blockChat,
                access.unauthenticatedCommands != null ? Set.copyOf(access.unauthenticatedCommands) : Set.of()
            ),
            new FeatureSettings(
                premium.enabled,
                session.restoreOnSameIp,
                Duration.ofMinutes(session.lifetimeMinutes),
                Duration.ofSeconds(session.timeoutSeconds),
                Duration.ofSeconds(session.reminderSeconds),
                login.banOnFailedLogin,
                Duration.ofSeconds(login.banSeconds),
                limits.maxOnlineAccountsPerIp,
                limits.maxRegisteredAccountsPerIp,
                limits.excludedIps != null ? Set.copyOf(limits.excludedIps) : Set.of(),
                totp.enabled,
                totp.maxAttempts,
                Duration.ofSeconds(totp.lockoutSeconds),
                Duration.ofSeconds(totp.setupLifetimeSeconds),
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
                    Duration.ofSeconds(captcha.lifetimeSeconds),
                    captcha.maxAttempts
                ),
                ui.title,
                ui.actionbar
            ),
            new LimboSettings(
                limbo.provider,
                limbo.enabled,
                limbo.serverName,
                limbo.host,
                limbo.port,
                limbo.autoDownload,
                limbo.downloadBaseUrl,
                limbo.downloadSha256
            ),
            new PaperSettings(
                teleport.enabled,
                teleport.world,
                teleport.x,
                teleport.y,
                teleport.z,
                teleport.yaw,
                teleport.pitch,
                enumValue(successTeleport.destination, PaperSettings.SuccessDestination.ORIGINAL),
                successTeleport.world,
                successTeleport.x,
                successTeleport.y,
                successTeleport.z,
                successTeleport.yaw,
                successTeleport.pitch,
                successTeleport.delayMillis,
                restrictions.movement,
                restrictions.chat,
                restrictions.commands,
                restrictions.interaction,
                restrictions.breaking,
                restrictions.placing,
                restrictions.inventory
            ),
            messageFormat(yaml.messages),
            processingTitle(processingTitle),
            externalVerification(external),
            cluster(cluster)
        );
    }

    private static ClusterSettings cluster(PnAuthYamlConfig.Cluster source) {
        ClusterMode mode;
        try {
            mode = ClusterMode.valueOf(source.mode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("Unknown cluster.mode: " + source.mode, error);
        }
        PnAuthYamlConfig.Cluster.Redis redis =
            source.redis != null ? source.redis : new PnAuthYamlConfig.Cluster.Redis();
        PnAuthYamlConfig.Cluster.Hub hub =
            source.hub != null ? source.hub : new PnAuthYamlConfig.Cluster.Hub();
        return new ClusterSettings(
            mode,
            source.nodeId.trim(),
            new ClusterSettings.Redis(
                SecretResolver.resolve(redis.uri),
                redis.stream.trim()
            ),
            new ClusterSettings.Hub(
                trimEndSlashes(hub.url),
                hub.clientId.trim(),
                SecretResolver.resolve(hub.clientSecret),
                hub.connectTimeoutMillis
            )
        );
    }

    private static ExternalVerificationSettings externalVerification(PnAuthYamlConfig.ExternalVerification source) {
        Set<AuthOperation> operations = new HashSet<>();
        List<String> rawOperations = source.operations != null ? source.operations : List.of();
        for (String value : rawOperations) {
            try {
                operations.add(AuthOperation.valueOf(value.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("Unknown external-verification operation: " + value, error);
            }
        }
        PnAuthYamlConfig.ExternalVerification.Callback callback =
            source.callback != null ? source.callback : new PnAuthYamlConfig.ExternalVerification.Callback();
        PnAuthYamlConfig.ExternalVerification.Discord discord =
            source.discord != null ? source.discord : new PnAuthYamlConfig.ExternalVerification.Discord();
        PnAuthYamlConfig.ExternalVerification.Telegram telegram =
            source.telegram != null ? source.telegram : new PnAuthYamlConfig.ExternalVerification.Telegram();
        PnAuthYamlConfig.ExternalVerification.Vk vk =
            source.vk != null ? source.vk : new PnAuthYamlConfig.ExternalVerification.Vk();
        PnAuthYamlConfig.ExternalVerification.Custom custom =
            source.custom != null ? source.custom : new PnAuthYamlConfig.ExternalVerification.Custom();
        return new ExternalVerificationSettings(
            source.enabled,
            Set.copyOf(operations),
            Duration.ofSeconds(source.lifetimeSeconds),
            new ExternalVerificationSettings.Callback(
                callback.host.trim(),
                callback.port,
                trimEndSlashes(callback.publicUrl)
            ),
            new ExternalVerificationSettings.Discord(discord.enabled, discord.webhookUrl.trim()),
            new ExternalVerificationSettings.Telegram(
                telegram.enabled,
                telegram.botToken.trim(),
                telegram.chatId.trim()
            ),
            new ExternalVerificationSettings.Vk(
                vk.enabled,
                vk.accessToken.trim(),
                vk.peerId.trim(),
                vk.apiVersion.trim()
            ),
            new ExternalVerificationSettings.Custom(
                custom.enabled,
                custom.url.trim(),
                SecretResolver.resolve(custom.secret)
            )
        );
    }

    private record ParsedServerTarget(String name, int online, ServerTargetType type) {
    }

    private static List<ParsedServerTarget> serverTargets(
        List<PnAuthYamlConfig.ServerTarget> source,
        String path,
        boolean required,
        boolean allowLimbo,
        PnAuthYamlConfig.Limbo limbo
    ) throws IOException {
        List<PnAuthYamlConfig.ServerTarget> values = source != null ? source : List.of();
        if (required && values.isEmpty()) {
            throw new IOException(
                path + " must contain at least one server. Example:\n"
                    + path + ":\n  - server: auth\n    online: 100"
            );
        }
        List<ParsedServerTarget> result = new ArrayList<>(values.size());
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < values.size(); index++) {
            PnAuthYamlConfig.ServerTarget target = values.get(index);
            String name = target.server.trim();
            if (name.isEmpty()) {
                throw new IOException(path + "[" + index + "].server is empty; specify the route/server name");
            }
            if (target.online < 1) {
                throw new IOException(
                    path + "[" + index + "].online for server '" + name + "' must be greater than 0; got " + target.online
                );
            }
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException(path + " contains duplicate server '" + name + "'");
            }

            ServerTargetType type = (allowLimbo && limbo.enabled && name.equalsIgnoreCase(limbo.serverName))
                ? ServerTargetType.LIMBO
                : ServerTargetType.SERVER;

            if (!allowLimbo && limbo.enabled && name.equalsIgnoreCase(limbo.serverName)) {
                throw new IOException(
                    path + "[" + index + "] route '" + name + "' conflicts with enabled Limbo. "
                        + "Use a different backend server name or change limbo.server-name."
                );
            }

            result.add(new ParsedServerTarget(name, target.online, type));
        }
        return result;
    }

    private static StorageConfig storage(
        PnAuthYamlConfig.Database database,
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
                throw new IOException("database.file is empty");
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
            PnAuthYamlConfig.Connection connection;
            if ("POSTGRESQL".equals(type)) {
                connection = database.postgresql != null ? database.postgresql : new PnAuthYamlConfig.Connection(5432);
            } else {
                connection = database.mysql != null ? database.mysql : new PnAuthYamlConfig.Connection(3306);
            }
            if (connection.host == null || connection.host.isBlank()
                || connection.database == null || connection.database.isBlank()
                || connection.port < 1 || connection.port > 65_535) {
                throw new IOException("Invalid " + type.toLowerCase(Locale.ROOT) + " connection settings");
            }
            String scheme;
            if ("MARIADB".equals(type)) {
                scheme = "mariadb";
            } else if ("POSTGRESQL".equals(type)) {
                scheme = "postgresql";
            } else {
                scheme = "mysql";
            }
            String timezone = (connection.serverTimezone == null || connection.serverTimezone.isBlank())
                ? "UTC"
                : connection.serverTimezone;
            try {
                ZoneId.of(timezone);
            } catch (RuntimeException exception) {
                throw new IOException("Invalid database server timezone: " + timezone, exception);
            }
            String query = switch (type) {
                case "MYSQL" -> "sslMode=" + (connection.useSsl ? "VERIFY_IDENTITY" : "DISABLED")
                    + "&serverTimezone=" + timezone;
                case "MARIADB" -> "sslMode=" + (connection.useSsl ? "VERIFY_FULL" : "DISABLE")
                    + "&serverTimezone=" + timezone;
                case "POSTGRESQL" -> "sslmode=" + (connection.useSsl ? "verify-full" : "disable");
                default -> throw new IllegalStateException("Unexpected database type: " + type);
            };
            return new StorageConfig(
                "jdbc:" + scheme + "://" + connection.host + ":" + connection.port + "/" + connection.database + "?" + query,
                connection.username != null ? connection.username : "",
                connection.password != null ? connection.password : ""
            );
        }
        if ("JDBC".equals(type)) {
            if (database.url == null || database.url.isBlank()) {
                throw new IOException("database.url is empty");
            }
            return new StorageConfig(
                database.url,
                database.username != null ? database.username : "",
                database.password != null ? database.password : ""
            );
        }
        throw new IOException("Unknown database type: " + database.type);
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

    public static boolean migrateLegacyPicoLimboSource(PnAuthYamlConfig.Limbo limbo) {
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
            throw new IOException("Invalid enum value: " + value, exception);
        }
    }

    private static MessageFormat messageFormat(PnAuthYamlConfig.Messages messages) {
        return messages != null && messages.format != null ? messages.format : MessageFormat.LEGACY;
    }

    private static ProcessingTitleSettings processingTitle(PnAuthYamlConfig.Ui.ProcessingTitle value) throws IOException {
        PnAuthYamlConfig.Ui.ProcessingTitle.Animation animation =
            value.animation != null ? value.animation : new PnAuthYamlConfig.Ui.ProcessingTitle.Animation();
        PnAuthYamlConfig.Ui.ProcessingTitle.Timings timings =
            value.timings != null ? value.timings : new PnAuthYamlConfig.Ui.ProcessingTitle.Timings();
        try {
            return new ProcessingTitleSettings(
                value.enabled,
                new ProcessingTitleSettings.Animation(
                    ProcessingTitleSettings.Type.valueOf(animation.type.toUpperCase(Locale.ROOT)),
                    animation.colors != null ? animation.colors : List.of(),
                    animation.frameCount,
                    animation.frames != null ? animation.frames : List.of()
                ),
                new ProcessingTitleSettings.Timings(
                    Duration.ofMillis(Math.multiplyExact((long) timings.frameIntervalTicks, 50L)),
                    Duration.ofMillis(timings.minimumDisplayMillis),
                    Duration.ofMillis(timings.resultFadeInMillis),
                    Duration.ofMillis(timings.resultDisplayMillis),
                    Duration.ofMillis(timings.resultFadeOutMillis),
                    Duration.ofMillis(timings.fadeInMillis),
                    Duration.ofMillis(timings.stayMillis),
                    Duration.ofMillis(timings.fadeOutMillis)
                )
            );
        } catch (RuntimeException exception) {
            throw new IOException("Invalid ui.processing-title settings", exception);
        }
    }

    private static String locale(String value) throws IOException {
        String normalized = value != null ? value.trim().toLowerCase(Locale.ROOT) : "ru";
        if ("ru".equals(normalized) || "en".equals(normalized)) {
            return normalized;
        }
        throw new IOException("Unsupported locale: " + value + ". Supported locales: ru, en");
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
