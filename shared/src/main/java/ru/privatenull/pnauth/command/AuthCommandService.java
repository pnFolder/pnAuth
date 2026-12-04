package ru.privatenull.pnauth.command;

import net.kyori.adventure.identity.Identity;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.commands.CommandContext;
import org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition;
import ru.privatenull.pnauth.flow.AuthDeadlines;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GameLink;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.event.BroadcastRequestedEvent;
import ru.privatenull.pnauth.extension.AuthOperationRejectedException;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.GhastCard;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

/** Platform-independent command implementation used by both proxy adapters. */
public class AuthCommandService implements AutoCloseable {
    private static final List<String> ADMIN_SUBCOMMANDS = List.of(
        "info",
        "ip",
        "alerts",
        "security",
        "figures",
        "unlink",
        "unlock",
        "freeze",
        "unfreeze",
        "limbo",
        "config",
        "backup",
        "reload",
        "unregister",
        "changepassword",
        "forcelogin",
        "forceregister",
        "forcepremium",
        "broadcast",
        "migrate"
    );

    private final AuthApi api;
    private final AuthMessages messages;
    private final AuthMigrationService migration;
    private final FeatureSettings features;
    private final AuthPlatformEventAdapter platformEvents;
    private final AuthSettings security;
    private volatile Map<String, GameLink> bots = Map.of();
    private volatile AuthRepository repository;
    private volatile AuthBackupService backups;
    private volatile java.util.concurrent.Executor adminExecutor = Runnable::run;
    private volatile ru.privatenull.pnauth.config.settings.CommandSettings commandSettings =
        ru.privatenull.pnauth.config.settings.CommandSettings.PLAIN;
    /** Когда игрок последний раз вызывал команду: «uuid команда» → миллисекунды. */
    private volatile ru.privatenull.pnauth.limbo.LimboServer limbo;
    private volatile String limboProvider = "";
    private volatile java.util.concurrent.Executor limboExecutor = Runnable::run;
    private final Map<String, Long> lastUse = new java.util.concurrent.ConcurrentHashMap<>();

    /** Алиасы, кулдауны, права и ярлыки из commands.yml. Ставится до регистрации команд. */
    public AuthCommandService commands(ru.privatenull.pnauth.config.settings.CommandSettings settings) {
        this.commandSettings = settings != null ? settings : ru.privatenull.pnauth.config.settings.CommandSettings.PLAIN;
        return this;
    }

    private volatile ru.privatenull.pnauth.security.CaptchaGuard captchaGuard;

    /** Блокировки за капчу видны и снимаются через /auth unlock. */
    public void captchaGuard(ru.privatenull.pnauth.security.CaptchaGuard guard) {
        this.captchaGuard = guard;
    }

    /** Подключает встроенный сервер к /pnauth limbo; {@code null} — он выключен. */
    public void limbo(ru.privatenull.pnauth.limbo.LimboServer server, String provider,
                      java.util.concurrent.Executor executor) {
        this.limbo = server;
        this.limboProvider = provider;
        this.limboExecutor = executor;
    }

    private volatile java.nio.file.Path configFolder;

    /** Папка плагина для /pnauth config. */
    public void configFolder(java.nio.file.Path folder) {
        this.configFolder = folder;
    }

    /**
     * /pnauth config: все файлы настроек и текстов с описаниями. Файл только для Paper показывается, если он есть.
     */
    private CompletionStage<List<String>> configFiles() {
        java.nio.file.Path folder = configFolder;
        List<String> lines = new java.util.ArrayList<>();
        lines.add(messages.text("admin.files.header", Map.of("folder", folder != null ? folder.toString() : "")));
        for (ru.privatenull.pnauth.config.ConfigLayout.File file : ru.privatenull.pnauth.config.ConfigLayout.FILES) {
            boolean exists = folder != null && java.nio.file.Files.isRegularFile(folder.resolve(file.path()));
            if (file.paperOnly() && !exists) {
                continue;
            }
            lines.add(fileLine(file.path(), file.description(), exists));
        }
        lines.add(messages.text("admin.files.texts"));
        List<ru.privatenull.pnauth.config.MessageLayout.TextFile> texts = new java.util.ArrayList<>(
            ru.privatenull.pnauth.config.MessageLayout.FILES);
        texts.addAll(ru.privatenull.pnauth.config.MessageLayout.BOT_FILES);
        for (ru.privatenull.pnauth.config.MessageLayout.TextFile file : texts) {
            boolean exists = folder != null && java.nio.file.Files.isRegularFile(folder.resolve(file.path()));
            lines.add(fileLine(file.path(), file.description(), exists));
        }
        return CompletableFuture.completedFuture(lines);
    }

    private String fileLine(String path, String description, boolean exists) {
        return messages.text(exists ? "admin.files.line" : "admin.files.missing",
            Map.of("file", path, "description", description));
    }

    private CompletionStage<List<String>> limboCommand(List<String> args) {
        ru.privatenull.pnauth.limbo.LimboServer server = limbo;
        if (server == null) {
            return completed(messages.text("admin.limbo.off"));
        }
        if (args.isEmpty()) {
            return completed(messages.text("admin.limbo.status", Map.of(
                "type", limboProvider,
                "address", server.host() + ":" + server.port(),
                "state", server.state().name())));
        }
        if (args.size() != 1 || !"restart".equalsIgnoreCase(args.get(0))) {
            return completed(messages.text("admin.commands.limbo"));
        }
        // Остановка ждёт процесс, поэтому не в потоке команды.
        limboExecutor.execute(() -> {
            try {
                server.stop();
                server.start();
            } catch (RuntimeException error) {
                logFailure("limbo-restart", error);
            }
        });
        return completed(messages.text("admin.limbo.restarting"));
    }

    public ru.privatenull.pnauth.config.settings.CommandSettings commandSettings() {
        return commandSettings;
    }

    public AuthCommandService(AuthApi api, AuthMessages messages) {
        this(api, messages, AuthPlatformBridge.NONE, null, FeatureSettings.defaults());
    }

    public AuthCommandService(AuthApi api, AuthMessages messages, AuthPlatformBridge actions) {
        this(api, messages, actions, null, FeatureSettings.defaults());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration
    ) {
        this(api, messages, actions, migration, FeatureSettings.defaults());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration,
        FeatureSettings features
    ) {
        this(api, messages, actions, migration, features, AuthSettings.defaults());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration,
        FeatureSettings features,
        AuthSettings security
    ) {
        this.security = security != null ? security : AuthSettings.defaults();
        this.api = api;
        this.messages = messages;
        this.migration = migration;
        this.features = features != null ? features : FeatureSettings.defaults();
        this.platformEvents = (actions == null || actions == AuthPlatformBridge.NONE)
            ? null
            : new AuthPlatformEventAdapter(api.events(), actions);
    }

    /** Подключает ботов (Telegram, VK, Discord) к команде /link; пустой список — привязка выключена. */
    public void bots(List<? extends GameLink> list) {
        Map<String, GameLink> map = new java.util.LinkedHashMap<>();
        for (GameLink bot : list) {
            map.put(bot.id(), bot);
        }
        this.bots = java.util.Collections.unmodifiableMap(map);
    }

    /** Подключает базу и резервные копии к /pnauth info, ip и backup. */
    public void admin(AuthRepository repository, AuthBackupService backups, java.util.concurrent.Executor executor) {
        this.repository = repository;
        this.backups = backups;
        this.adminExecutor = executor != null ? executor : Runnable::run;
    }

    /** Подключённые боты по id. */
    public Map<String, GameLink> bots() {
        return bots;
    }

    private volatile ru.privatenull.pnauth.config.settings.LinkSettings linkRules =
        ru.privatenull.pnauth.config.settings.LinkSettings.DEFAULTS;

    public void linkRules(ru.privatenull.pnauth.config.settings.LinkSettings rules) {
        this.linkRules = rules;
    }

    /** Можно ли этому игроку отвязать мессенджер командой: настройка и право. */
    private boolean mayUnlink(String service, java.util.function.Predicate<String> permissions) {
        String permission = linkRules.unlinkPermission(service);
        return linkRules.unlinkInGame(service) && (permission.isEmpty() || permissions != null && permissions.test(permission));
    }

    /** Строка привязки: с кнопкой «Отвязать», только если это разрешено в игре. */
    private String linkedLine(GameLink bot, ru.privatenull.pnauth.verification.VerificationBinding binding,
                              java.util.function.Predicate<String> permissions) {
        return messages.text(mayUnlink(bot.id(), permissions) ? "link.status_linked" : "link.status_locked", Map.of(
            "service", bot.displayName(),
            "id", bot.id(),
            "account", binding.metadata().getOrDefault(ChatBot.ACCOUNT, bot.displayName())));
    }

    /** Аккаунт из базы с ником в том виде, как при регистрации: нужен ботам для игроков не в сети. */
    public java.util.Optional<ru.privatenull.pnauth.api.AuthUser> account(UUID playerId) {
        var repo = directory();
        return repo == null ? java.util.Optional.empty() : repo.findByUniqueId(playerId).map(record -> {
            ru.privatenull.pnauth.api.AuthUser user = record.toApiUser();
            return new ru.privatenull.pnauth.api.AuthUser(user.uniqueId(), record.realName(), user.registeredAt(),
                user.lastLoginAt(), user.premium(), user.totpEnabled(), user.lastIp(), user.dialogPreference());
        });
    }

    /** UUID аккаунта по нику: нужен админ-панели ботов. */
    public java.util.Optional<UUID> accountId(String name) {
        var repo = directory();
        return repo == null || name == null || name.isBlank() ? java.util.Optional.empty()
            : repo.findByUsername(name.toLowerCase(Locale.ROOT)).map(AuthRecord::uniqueId);
    }

    /** Короткие имена мессенджеров в /link. */
    private static String service(String argument) {
        return switch (argument) {
            case "tg", "тг", "telegram", "телеграм" -> "telegram";
            case "vk", "вк", "vkontakte" -> "vk";
            case "ds", "discord", "дискорд" -> "discord";
            default -> argument;
        };
    }

    public List<CommandDefinition> definitions() {
        ru.privatenull.pnauth.config.settings.CommandSettings settings = commandSettings;
        List<CommandDefinition> result = new java.util.ArrayList<>();
        java.util.Set<String> taken = new java.util.HashSet<>();
        for (String name : ru.privatenull.pnauth.config.settings.CommandSettings.NAMES) {
            ru.privatenull.pnauth.config.settings.CommandSettings.Command command = settings.command(name);
            if (!command.enabled() && !"auth".equals(name)) {
                continue;
            }
            String[] aliases = command.aliases().stream().filter(taken::add).toArray(String[]::new);
            taken.add(name);
            result.add(CommandDefinition.command(name, builder -> builder.aliases(aliases)));
        }
        settings.shortcuts().forEach((shortcut, target) -> {
            if (taken.add(shortcut) && settings.canonical(target.split("\s+")[0]).isPresent()) {
                result.add(CommandDefinition.command(shortcut, builder -> {
                }));
            }
        });
        return List.copyOf(result);
    }

    public List<CommandDefinition> commands() {
        return definitions();
    }

    public CompletionStage<List<String>> execute(CommandContext context) {
        UUID uniqueId = context.getSender().get(Identity.UUID).orElse(null);
        String alias = commandSettings.canonical(normalize(context.getInvokedAlias())).orElse(normalize(context.getInvokedAlias()));
        CompletionStage<List<String>> result = execute(
            new AuthCommandRequest(
                uniqueId,
                AudienceExtensions.name(context.getSender()),
                context.getInvokedAlias(),
                context.getArguments(),
                permission -> AudienceExtensions.hasPermission(context.getSender(), permission)
            )
        );
        // Карточки только для команд из чата: окно авторизации показывает ошибку своим текстом.
        return result.thenApply(output -> errorCard(alias, uniqueId, AudienceExtensions.name(context.getSender()), output));
    }

    /** Команда, собранная из сообщения в чате: ошибки оформляются так же, как у набранной команды. */
    public CompletionStage<List<String>> executeFromChat(AuthCommandRequest request) {
        return execute(request)
            .thenApply(output -> errorCard(request.command(), request.uniqueId(), request.username(), output));
    }

    /**
     * Проверяет новый пароль сразу после первого ввода, чтобы не просить повторять негодный.
     * Возвращает сообщение об отказе или {@code null}, если пароль подходит.
     */
    public CompletionStage<String> checkNewPassword(UUID uniqueId, String player, String password) {
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            AuthResult refusal = password.length() < security.minPasswordLength()
                || password.length() > security.maxPasswordLength()
                ? AuthResult.INVALID_PASSWORD_FORMAT
                : ru.privatenull.pnauth.security.password.PasswordPolicy.check(security.passwordRules(), player, password);
            return refusal == null ? null
                : String.join("\n", errorCard("register", uniqueId, player, List.of(resultMessage(refusal))));
        });
    }

    /** Заменяет строку частой ошибки входа или регистрации на карточку с гастом. */
    private List<String> errorCard(String alias, UUID uniqueId, String player, List<String> output) {
        boolean login = "login".equals(alias) || "l".equals(alias);
        boolean register = "register".equals(alias) || "reg".equals(alias);
        boolean totp = "totp".equals(alias) || "2fa".equals(alias);
        if (uniqueId == null || output.size() != 1 || !login && !register && !totp) {
            return output;
        }
        String line = output.get(0);
        String key = null;
        GhastCard.Mood mood = GhastCard.Mood.ERROR;
        if (totp && is(line, AuthResult.TOTP_INVALID)) {
            key = "auth.totp_invalid";
        } else if (login && is(line, AuthResult.INVALID_PASSWORD)) {
            key = "auth.wrong_password";
        } else if (login && (is(line, AuthResult.TOO_MANY_ATTEMPTS) || is(line, AuthResult.LOCKED_OUT))) {
            key = "auth.locked";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORDS_DO_NOT_MATCH)) {
            key = "auth.passwords_mismatch";
        } else if (register && is(line, AuthResult.INVALID_PASSWORD_FORMAT)) {
            key = "auth.password_format";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_CONTAINS_USERNAME)) {
            key = "auth.password_name";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_TOO_COMMON)) {
            key = "auth.password_common";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_LEAKED)) {
            key = "auth.password_leaked";
        } else if (register && is(line, AuthResult.PASSWORD_ONLY_DIGITS)) {
            key = "auth.password_only_digits";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_NEEDS_DIGITS)) {
            key = "auth.password_needs_digits";
            mood = GhastCard.Mood.URGENT;
        } else if (register && is(line, AuthResult.PASSWORD_NEEDS_LETTERS)) {
            key = "auth.password_needs_letters";
            mood = GhastCard.Mood.URGENT;
        }
        if (key == null) {
            // Своё сообщение не должно сразу уехать под повторную карточку этапов.
            messages.steps().postpone(uniqueId);
            return output;
        }
        messages.play(uniqueId, key, Map.of());
        Map<String, String> values = Map.of(
            "min", Integer.toString(security.minPasswordLength()),
            "max", Integer.toString(security.maxPasswordLength()),
            "digits", Integer.toString(security.passwordRules().minDigits()),
            "letters", Integer.toString(security.passwordRules().minLetters()));
        String column = messages.steps().enabled()
            ? messages.steps().error(key.substring("auth.".length()), api.status(uniqueId), player, uniqueId, values)
            : null;
        if (column != null) {
            return List.of(column);
        }
        // Для кода 2FA отдельной карточки нет: вне этапов остаётся обычная строка.
        return totp ? output : List.of(messages.card(key, uniqueId, mood, values));
    }

    private boolean is(String line, AuthResult result) {
        return line.equals(resultMessage(result));
    }

    /** Почему игроку нельзя эту команду сейчас: выключена, нет права или не прошёл кулдаун; {@code null} — можно. */
    private String refusal(AuthCommandRequest request, String name) {
        ru.privatenull.pnauth.config.settings.CommandSettings.Command rules = commandSettings.command(name);
        if (!rules.enabled() && !"auth".equals(name)) {
            return messages.text("no-permission");
        }
        if (!rules.permission().isEmpty() && !request.hasPermission(rules.permission())) {
            return messages.text("no-permission");
        }
        if (request.isPlayer() && !rules.cooldown().isZero()) {
            String key = request.uniqueId() + " " + name;
            long now = System.currentTimeMillis();
            Long last = lastUse.get(key);
            long left = last == null ? 0 : last + rules.cooldown().toMillis() - now;
            if (left > 0) {
                return messages.text("command-cooldown", Map.of("seconds", Long.toString((left + 999) / 1000)));
            }
            lastUse.put(key, now);
            if (lastUse.size() > 10_000) {
                lastUse.values().removeIf(time -> now - time > 60_000);
            }
        }
        return null;
    }

    /** Чей пароль или код сейчас проверяется. */
    private final java.util.Set<UUID> checking = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final ru.privatenull.pnauth.security.password.CheckQueue queue =
        new ru.privatenull.pnauth.security.password.CheckQueue(
            ru.privatenull.pnauth.security.password.PasswordHasher::parallelism);
    private volatile java.util.function.Function<UUID, java.util.function.Consumer<Boolean>> progress =
        id -> success -> { };

    /** Что показывать, пока идёт проверка; возвращённое вызывается с итогом. */
    public void progress(java.util.function.Function<UUID, java.util.function.Consumer<Boolean>> value) {
        this.progress = value;
    }

    /**
     * Вход, регистрация и код: у игрока считается не больше одной проверки сразу, поэтому спам паролем
     * не нагружает сервер.
     */
    public CompletionStage<List<String>> execute(AuthCommandRequest request) {
        UUID id = request.uniqueId();
        String effective = effectiveCommand(request);
        if (!request.isPlayer() || id == null || request.arguments().isEmpty()
            || !checksPassword(effective) || api.isAuthenticated(id)) {
            return run(request);
        }
        if (!checking.add(id)) {
            return completed(messages.text("result.checking"));
        }
        java.util.function.Consumer<Boolean> done;
        CompletionStage<List<String>> result;
        try {
            done = progress.apply(id);
            // Код 2FA проверяется мгновенно и в очереди паролей не стоит.
            result = "totp".equals(effective)
                ? run(request) : queue.run(() -> run(request));
        } catch (RuntimeException failure) {
            checking.remove(id);
            throw failure;
        }
        return result.whenComplete((output, error) -> {
            checking.remove(id);
            done.accept(error == null && api.isAuthenticated(id));
        });
    }

    private String canonicalName(String command) {
        String name = normalize(command);
        return commandSettings.canonical(name).orElse(name);
    }

    /** Какая команда выполнится на самом деле: с учётом сокращений и {@code /auth <команда>}. */
    private String effectiveCommand(AuthCommandRequest request) {
        String command = normalize(request.command());
        List<String> args = request.arguments();
        String shortcut = commandSettings.shortcuts().get(command);
        if (shortcut != null && commandSettings.canonical(command).isEmpty()) {
            List<String> parts = new java.util.ArrayList<>(List.of(shortcut.trim().split("\\s+")));
            command = normalize(parts.remove(0));
            parts.addAll(args);
            args = parts;
        }
        command = canonicalName(command);
        if (("auth".equals(command) || "pnauth".equals(command)) && !args.isEmpty()) {
            String sub = normalize(args.get(0));
            // /auth register — команда администратора, а не регистрация игрока.
            command = isAdminCommand(sub) ? "auth" : canonicalName(sub);
        }
        return command;
    }

    private volatile java.util.function.Predicate<UUID> passwordGate = id -> true;

    /** Капча: пока не пройдена, пароль не проверяется, как бы команду ни написали. */
    public void passwordGate(java.util.function.Predicate<UUID> gate) {
        this.passwordGate = gate;
    }

    private boolean checksPassword(String canonical) {
        return "login".equals(canonical) || "l".equals(canonical) || "register".equals(canonical)
            || "reg".equals(canonical) || "totp".equals(canonical) || "2fa".equals(canonical);
    }

    private CompletionStage<List<String>> run(AuthCommandRequest request) {
        ru.privatenull.pnauth.config.settings.CommandSettings settings = commandSettings;
        String command = normalize(request.command());
        List<String> args = request.arguments();
        String shortcut = settings.shortcuts().get(command);
        if (shortcut != null && settings.canonical(command).isEmpty()) {
            List<String> parts = new java.util.ArrayList<>(List.of(shortcut.trim().split("\s+")));
            command = normalize(parts.remove(0));
            parts.addAll(args);
            args = List.copyOf(parts);
        }
        String canonical = settings.canonical(command).orElse(null);
        if (canonical != null) {
            String refusal = refusal(request, canonical);
            if (refusal != null) {
                return completed(refusal);
            }
            command = canonical;
        }
        boolean adminRoot = "auth".equals(command) || "pnauth".equals(command);
        if (adminRoot) {
            if (args.isEmpty()) {
                return completed(request.isPlayer() ? help() : adminHelp(request));
            }
            command = normalize(args.get(0));
            args = args.subList(1, args.size());
        }

        // /auth login, /auth totp и т.п. — те же команды: выключение, право и кулдаун действуют и здесь.
        if (adminRoot && !isAdminCommand(command)) {
            String sub = settings.canonical(command).orElse(null);
            if (sub != null && !"auth".equals(sub)) {
                String refusal = refusal(request, sub);
                if (refusal != null) {
                    return completed(refusal);
                }
                command = sub;
            }
        }
        if (adminRoot && isAdminCommand(command)) {
            return executeAdmin(request, command, args);
        }
        if (!request.isPlayer()) {
            return completed(messages.text("only-player"));
        }

        UUID uniqueId = request.uniqueId();
        if (("register".equals(command) || "reg".equals(command) || "login".equals(command) || "l".equals(command))
            && !passwordGate.test(uniqueId)) {
            return completed(List.of());
        }
        String username = request.username() != null ? request.username() : "";
        String executedCommand = command;
        boolean waitingBefore = api.verification() != null && api.verification().findPlayerRequest(uniqueId).isPresent();
        CompletionStage<AuthResult> operation;
        switch (command) {
            case "register", "reg" -> {
                int expectedArguments = features.repeatPasswordWhenRegister() ? 2 : 1;
                if (args.size() != expectedArguments) {
                    return completed(
                        messages.text(
                            features.repeatPasswordWhenRegister() ? "usage.register" : "usage.register-single"
                        )
                    );
                }
                operation = api.register(
                    uniqueId,
                    username,
                    args.get(0),
                    features.repeatPasswordWhenRegister() ? args.get(1) : args.get(0)
                );
            }
            case "login", "l" -> {
                if (args.size() != 1) {
                    return completed(messages.text("usage.login"));
                }
                operation = api.login(uniqueId, args.get(0));
            }
            case "logout" -> {
                if (!args.isEmpty()) {
                    return completed(messages.text("usage.logout"));
                }
                operation = api.logout(uniqueId);
            }
            case "changepassword", "changepass" -> {
                if (args.size() != 2) {
                    return completed(messages.text("usage.changepassword"));
                }
                operation = api.changePassword(uniqueId, args.get(0), args.get(1));
            }
            case "unregister", "unreg" -> {
                if (args.size() != 1) {
                    return completed(messages.text("usage.unregister"));
                }
                operation = api.unregister(uniqueId, args.get(0));
            }
            case "link" -> {
                return link(uniqueId, args, request.permissionChecker());
            }
            case "premium" -> {
                return completed(messages.text("no-permission"));
            }
            case "ui", "dialogs" -> {
                if (args.size() != 1) {
                    return completed(messages.text("usage.ui"));
                }
                DialogPreference preference = switch (normalize(args.get(0))) {
                    case "auto" -> DialogPreference.AUTO;
                    case "on", "enable", "enabled" -> DialogPreference.ENABLED;
                    case "off", "disable", "disabled", "command", "commands" -> DialogPreference.DISABLED;
                    default -> null;
                };
                if (preference == null) {
                    return completed(messages.text("usage.ui"));
                }
                operation = api.setDialogPreference(uniqueId, preference);
            }
            case "totp", "2fa" -> {
                if (args.isEmpty()) {
                    return completed(messages.text("usage.totp"));
                }
                String action = normalize(args.get(0));
                if ("enable".equals(action)) {
                    if (args.size() != 2) {
                        return completed(messages.text("usage.totp"));
                    }
                    String password = args.get(1);
                    return api.beginTotpSetup(uniqueId, password, features.totpIssuer())
                        .thenApply(this::totpSetupMessages)
                        .exceptionally(error -> {
                            Throwable cause = (error instanceof CompletionException) ? error.getCause() : error;
                            if (cause instanceof AuthOperationRejectedException rejected) {
                                return List.of(resultMessage(rejected.result()));
                            }
                            logFailure("totp", error);
                            return List.of(messages.text("operation-error"));
                        });
                }
                if ("verify".equals(action) && args.size() == 2) {
                    operation = api.verifyTotp(uniqueId, args.get(1));
                } else if ("disable".equals(action) && args.size() == 3) {
                    operation = api.disableTotp(uniqueId, args.get(1), args.get(2));
                } else {
                    return completed(messages.text("usage.totp"));
                }
            }
            case "security" -> {
                return security(request, args);
            }
            case "status" -> {
                if (!args.isEmpty()) {
                    return completed(messages.text("usage.status"));
                }
                return completed(statusMessage(api.status(uniqueId)));
            }
            default -> {
                return completed(help());
            }
        }

        String registeredPassword = "register".equals(command) || "reg".equals(command) ? args.get(0) : null;
        return operation.handle((result, error) -> {
            if (error != null) {
                logFailure(executedCommand, error);
                return List.of(messages.text("operation-error"));
            }
            if (result == AuthResult.ADDITIONAL_VERIFICATION_REQUIRED && messages.formats().steps().waiting().enabled()) {
                var pending = api.verification().findPlayerRequest(uniqueId);
                if (pending.isPresent()) {
                    // Первый раз экран ожидания уже показан; на повтор отвечаем коротко.
                    return waitingBefore ? List.of(messages.text("verification.still_waiting",
                        Map.of("service", AuthDeadlines.serviceName(api, pending.get().binding().providerId())))) : List.<String>of();
                }
            }
            boolean entered = result == AuthResult.SUCCESS && api.isAuthenticated(uniqueId);
            messages.play(uniqueId, entered
                ? registeredPassword != null ? "auth.registered" : "auth.success"
                : "result." + result.name().toLowerCase(Locale.ROOT), Map.of("player", username));
            if (entered) {
                String done = messages.steps().done(registeredPassword != null, username, uniqueId);
                if (done != null) {
                    return List.of(done);
                }
                return List.of(registeredPassword != null
                    ? messages.registered(username, registeredPassword, uniqueId)
                    : messages.text("auth.success"));
            }
            return List.of(resultMessage(result));
        });
    }

    public List<String> suggest(CommandContext context) {
        return suggest(context.getInvokedAlias(), context.getArguments());
    }

    public List<String> suggest(String command, List<String> arguments) {
        String normalized = normalize(command);
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.isEmpty()) {
            return ADMIN_SUBCOMMANDS;
        }
        if ("link".equals(normalized) && arguments.size() <= 2) {
            String prefix = arguments.isEmpty() ? "" : normalize(arguments.get(arguments.size() - 1));
            List<String> options = new java.util.ArrayList<>();
            if (arguments.size() <= 1) {
                options.addAll(bots.keySet());
                options.add("accept");
                options.add("deny");
                options.add("remove");
            } else if ("remove".equals(normalize(arguments.get(0))) || "unlink".equals(normalize(arguments.get(0)))) {
                options.addAll(bots.keySet());
            }
            return options.stream().filter(entry -> entry.startsWith(prefix)).toList();
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() == 2
            && "backup".equals(normalize(arguments.get(0)))) {
            String prefix = normalize(arguments.get(1));
            return List.of("list", "restore").stream().filter(entry -> entry.startsWith(prefix)).toList();
        }
        if (("auth".equals(normalized) || "pnauth".equals(normalized)) && arguments.size() == 3
            && "backup".equals(normalize(arguments.get(0))) && "restore".equals(normalize(arguments.get(1)))) {
            AuthBackupService service = backups;
            if (service == null) {
                return List.of();
            }
            String prefix = arguments.get(2);
            try {
                return service.list().join().stream().map(AuthBackupService.Backup::name)
                    .filter(name -> name.startsWith(prefix)).limit(20).toList();
            } catch (RuntimeException failure) {
                return List.of();
            }
        }
        if ("auth".equals(normalized) || "pnauth".equals(normalized)) {
            String prefix = arguments.isEmpty() ? "" : normalize(arguments.get(arguments.size() - 1));
            return ADMIN_SUBCOMMANDS.stream()
                .filter(entry -> entry.startsWith(prefix))
                .toList();
        }
        return List.of();
    }

    public String prompt(AuthStatus status) {
        return messages.prompt(status);
    }

    /** /link: статус привязок, /link <мессенджер>, /link accept, /link deny, /link remove <мессенджер>. */
    private CompletionStage<List<String>> link(UUID uniqueId, List<String> args,
                                              java.util.function.Predicate<String> permissions) {
        if (!api.isAuthenticated(uniqueId)) {
            return completed(messages.text("result.not_authenticated"));
        }
        Map<String, GameLink> all = bots;
        if (all.isEmpty()) {
            return completed(messages.text("link.disabled"));
        }
        String action = args.isEmpty() ? "" : normalize(args.get(0));
        String services = String.join(" | ", all.keySet());
        switch (action) {
            case "" -> {
                return api.verification().bindings(uniqueId).thenApply(bindings -> {
                    List<String> lines = new java.util.ArrayList<>();
                    for (GameLink bot : all.values()) {
                        Map<String, String> values = new java.util.HashMap<>();
                        values.put("service", bot.displayName());
                        values.put("id", bot.id());
                        bindings.stream().filter(found -> bot.id().equals(found.providerId())).findFirst().ifPresentOrElse(
                            found -> lines.add(linkedLine(bot, found, permissions)),
                            () -> lines.add(messages.text("link.status_free", values)));
                    }
                    return lines;
                });
            }
            case "accept" -> {
                GameLink waiting = all.values().stream().filter(bot -> bot.hasPending(uniqueId)).findFirst().orElse(null);
                if (waiting == null) {
                    return completed(messages.text("link.no_pending"));
                }
                return waiting.accept(uniqueId).thenApply(accepted -> accepted
                    ? List.<String>of()
                    : List.of(messages.text("link.no_pending")));
            }
            case "deny" -> {
                boolean denied = false;
                for (GameLink bot : all.values()) {
                    denied |= bot.deny(uniqueId);
                }
                return completed(messages.text(denied ? "link.denied" : "link.no_pending"));
            }
            case "remove", "unlink" -> {
                GameLink bot = args.size() == 2 ? all.get(service(normalize(args.get(1)))) : null;
                if (bot == null) {
                    return completed(messages.text("link.usage", Map.of("services", services)));
                }
                Map<String, String> values = Map.of("service", bot.displayName(), "id", bot.id());
                if (!mayUnlink(bot.id(), permissions)) {
                    // Запрещено настройкой — говорим, где можно; не хватает права — обычный отказ.
                    return completed(linkRules.unlinkInGame(bot.id()) ? messages.text("no-permission") : messages.text(
                        linkRules.unlinkInBot(bot.id()) ? "link.unlink_in_bot" : "link.unlink_by_admin", values));
                }
                return bot.unlink(uniqueId).thenApply(removed ->
                    List.of(messages.text(removed ? "link.removed" : "link.not_linked", values)));
            }
            default -> {
                GameLink bot = args.size() == 1 ? all.get(service(action)) : null;
                if (bot == null) {
                    return completed(messages.text("link.usage", Map.of("services", services)));
                }
                if (!bot.ready()) {
                    return completed(messages.text("link.starting", Map.of("service", bot.displayName())));
                }
                // Уже привязан — показываем привязку, а не новый код; код ещё действует — тот же самый.
                return bot.binding(uniqueId).thenCompose(found -> {
                    if (found.isPresent()) {
                        return CompletableFuture.completedFuture(List.of(linkedLine(bot, found.get(), permissions)));
                    }
                    String waiting = bot.pendingAccount(uniqueId);
                    if (waiting != null) {
                        return CompletableFuture.completedFuture(List.of(messages.linkCard("link.confirm", uniqueId, GhastCard.Mood.IDLE,
                            Map.of("account", waiting, "service", bot.displayName(), "id", bot.id()), linkRules.figure())));
                    }
                    return bot.issueCode(uniqueId).thenApply(code -> List.of(messages.linkCard("link.code", uniqueId,
                        GhastCard.Mood.IDLE, Map.of(
                            "code", code,
                            "service", bot.displayName(),
                            "id", bot.id(),
                            "url", bot.openUrl(code),
                            "hint", bot.openHint(),
                            "minutes", Integer.toString(bot.codeMinutesLeft(uniqueId))), linkRules.figure())));
                });
            }
        }
    }

    private String resultMessage(AuthResult result) {
        return messages.text("result." + result.name().toLowerCase(Locale.ROOT));
    }

    private String statusMessage(AuthStatus status) {
        return messages.text("status." + status.name().toLowerCase(Locale.ROOT));
    }

    private List<String> help() {
        return messages.lines("help");
    }

    private List<String> totpSetupMessages(TotpSetup setup) {
        return List.of(
            messages.text("totp.secret", Map.of("secret", setup.secret())),
            messages.text("totp.uri", Map.of("uri", setup.provisioningUri())),
            messages.text("totp.recovery", Map.of("codes", String.join(", ", setup.recoveryCodes()))),
            messages.text("totp.confirm")
        );
    }

    /** Консоль ({@code null}) может всегда, игрок — только после входа. */
    public boolean mayAdminister(UUID player) {
        return player == null || api.isAuthenticated(player);
    }

    private CompletionStage<List<String>> executeAdmin(AuthCommandRequest request, String command, List<String> args) {
        String permissionSuffix = switch (command) {
            case "unregister", "unreg" -> "unregister";
            case "changepassword", "changepass" -> "changepassword";
            case "forcelogin" -> "forcelogin";
            case "forceregister", "forcereg", "register" -> "forceregister";
            case "forcepremium", "premium" -> "forcepremium";
            case "backups" -> "backup";
            default -> command;
        };
        String permission = "pnauth.admin.commands." + permissionSuffix;
        if (!request.hasPermission(permission)) {
            return completed(messages.text("no-permission"));
        }
        // Права достаются по нику: на пиратском сервере зайти под ником админа может кто угодно.
        if (!mayAdminister(request.uniqueId())) {
            return completed(messages.text("result.not_authenticated"));
        }
        if ("info".equals(command)) {
            return args.size() == 1 ? info(args.get(0)) : completed(messages.text("admin.commands.info"));
        }
        if ("ip".equals(command)) {
            return args.size() == 1 ? ip(args.get(0)) : completed(messages.text("admin.commands.ip"));
        }
        if ("backup".equals(command) || "backups".equals(command)) {
            return backup(args);
        }
        if ("unlink".equals(command)) {
            return adminUnlink(args);
        }
        if ("figures".equals(command)) {
            return CompletableFuture.completedFuture(messages.steps().figures(args.isEmpty() ? null : args.get(0)));
        }
        if ("alerts".equals(command)) {
            return alerts(request);
        }
        if ("freeze".equals(command) || "unfreeze".equals(command)) {
            return freeze(command, args);
        }
        if ("unlock".equals(command)) {
            ru.privatenull.pnauth.security.CaptchaGuard guard = captchaGuard;
            if (args.size() != 1) {
                List<String> lines = new java.util.ArrayList<>();
                lines.add(messages.text("admin.commands.unlock"));
                if (guard != null) {
                    guard.blocked().forEach(block -> lines.add(messages.text("admin.unlock.captcha_entry", Map.of(
                        "player", block.name().isEmpty() ? block.ip() : block.name(),
                        "ip", block.ip(),
                        "seconds", Long.toString(block.seconds())))));
                }
                return CompletableFuture.completedFuture(lines);
            }
            String target = args.get(0);
            boolean captchaLifted = guard != null && guard.reset(target);
            return api.unlock(target).thenApply(lifted -> {
                if (!lifted.any() && !captchaLifted) {
                    return List.of(messages.text("admin.unlock.nothing", Map.of("target", target)));
                }
                List<String> parts = new java.util.ArrayList<>();
                if (lifted.any()) {
                    parts.add(blocksText(lifted));
                }
                if (captchaLifted) {
                    parts.add(messages.text("admin.unlock.captcha"));
                }
                return List.of(messages.text("admin.unlock.done",
                    Map.of("target", target, "blocks", String.join(", ", parts))));
            });
        }
        if ("limbo".equals(command)) {
            return limboCommand(args);
        }
        if ("config".equals(command)) {
            return configFiles();
        }
        if ("broadcast".equals(command)) {
            if (args.isEmpty()) {
                return completed(messages.text("admin.commands.broadcast"));
            }
            api.events().callEvent(new BroadcastRequestedEvent(String.join(" ", args)));
            return completed(messages.text("admin.broadcast.success"));
        }
        if ("unregister".equals(command) || "unreg".equals(command)) {
            if (args.size() != 1) {
                return completed(messages.text("admin.commands.unregister"));
            }
            String username = args.get(0);
            return api.unregister(username).thenApply(result ->
                List.of(adminResult("unregister", result, username))
            );
        }
        if ("changepassword".equals(command) || "changepass".equals(command)) {
            if (args.size() != 2) {
                return completed(messages.text("admin.commands.changepassword"));
            }
            return api.adminChangePassword(args.get(0), args.get(1))
                .thenApply(result -> List.of(adminResult("changepassword", result, args.get(0))));
        }
        if ("forcelogin".equals(command)) {
            if (args.size() != 1) {
                return completed(messages.text("admin.commands.forcelogin"));
            }
            String username = args.get(0);
            return api.forceLogin(username).thenApply(result ->
                List.of(adminResult("forcelogin", result, username))
            );
        }
        if ("forcepremium".equals(command) || "premium".equals(command)) {
            if (args.size() != 1) {
                return completed(messages.text("admin.commands.forcepremium"));
            }
            return api.togglePremium(args.get(0))
                .thenApply(result -> List.of(adminResult("forcepremium", result, args.get(0))));
        }
        if ("forceregister".equals(command) || "forcereg".equals(command) || "register".equals(command)) {
            if (args.size() != 2) {
                return completed(messages.text("admin.commands.forceregister"));
            }
            return api.forceRegister(args.get(0), args.get(1))
                .thenApply(result -> List.of(adminResult("forceregister", result, args.get(0))));
        }
        if ("migrate".equals(command)) {
            if (api instanceof ru.privatenull.pnauth.service.AuthService service
                && service.directory() != repository && repository != null) {
                // Режим HUB: своя база прокси не используется, перенос в неё ничего не даст.
                logFailure("migrate", new IllegalStateException(
                    "В режиме HUB переносите аккаунты в базу Hub на отдельном прокси без Hub"));
                return completed(messages.text("admin.migrate.error"));
            }
            if (migration == null || args.size() < 2) {
                return completed(messages.text("admin.commands.migrate"));
            }
            try {
                AuthMigrationService.Source source = AuthMigrationService.Source.valueOf(args.get(0).toUpperCase(Locale.ROOT));
                String user = args.size() > 2 ? args.get(2) : "";
                String password = args.size() > 3 ? args.get(3) : "";
                return migration.migrate(source, args.get(1), user, password)
                    .thenApply(count -> List.of(messages.text("admin.migrate.success", Map.of("count", count.toString()))))
                    .exceptionally(error -> {
                        logFailure("migrate", error);
                        return List.of(messages.text("admin.migrate.error"));
                    });
            } catch (IllegalArgumentException exception) {
                return completed(messages.text("admin.migrate.error"));
            }
        }
        return completed(help());
    }

    private volatile ru.privatenull.pnauth.security.AccountProtection protection;

    public void protection(ru.privatenull.pnauth.security.AccountProtection value) {
        this.protection = value;
    }

    /** /pnauth freeze | unfreeze <игрок>. */
    private CompletionStage<List<String>> freeze(String command, List<String> args) {
        ru.privatenull.pnauth.security.AccountProtection guard = protection;
        if (guard == null || args.size() != 1) {
            return completed(messages.text("admin.freeze.usage"));
        }
        String target = args.get(0);
        return CompletableFuture.supplyAsync(() -> {
            UUID id = accountId(target).orElse(null);
            if (id == null) {
                return List.of(messages.text("player-not-found"));
            }
            Map<String, String> values = Map.of("target", target);
            if ("unfreeze".equals(command)) {
                return List.of(messages.text(guard.unfreeze(id) ? "admin.freeze.unfrozen" : "admin.freeze.not_frozen", values));
            }
            guard.freeze(id);
            AuthEnvironment platform = api.platform();
            var proxy = platform == null ? null : platform.getProxy();
            var player = proxy == null ? null : proxy.player(id);
            if (player != null) {
                player.disconnect(ru.privatenull.pnauth.message.render.MessageComponents.deserialize(
                    messages.text("kick.frozen", Map.of("service", "pnAuth")), messages.format()));
            }
            return List.of(messages.text("admin.freeze.frozen", values));
        }, adminExecutor).exceptionally(error -> {
            logFailure(command, error);
            return List.of(messages.text("operation-error"));
        });
    }

    private void logFailure(String operation, Throwable error) {
        AuthEnvironment platform = api.platform();
        if (platform != null) {
            platform.getModule().getLogger()
                .with("component", "commands")
                .with("operation", operation)
                .error("Authentication command failed", error);
        }
    }

    private boolean isAdminCommand(String command) {
        return "unregister".equals(command)
            || "unreg".equals(command)
            || "changepassword".equals(command)
            || "changepass".equals(command)
            || "forcelogin".equals(command)
            || "forceregister".equals(command)
            || "forcereg".equals(command)
            || "forcepremium".equals(command)
            || "premium".equals(command)
            || "register".equals(command)
            || "broadcast".equals(command)
            || "migrate".equals(command)
            || "info".equals(command)
            || "ip".equals(command)
            || "alerts".equals(command)
            || "figures".equals(command)
            || "unlink".equals(command)
            || "unlock".equals(command)
            || "freeze".equals(command)
            || "unfreeze".equals(command)
            || "limbo".equals(command)
            || "config".equals(command)
            || "backup".equals(command)
            || "backups".equals(command);
    }

    private List<String> adminHelp(AuthCommandRequest request) {
        return messages.lines("admin-help");
    }

    private String date(long epochMillis) {
        return messages.formats().date(epochMillis);
    }

    /** /pnauth info <игрок>: всё об аккаунте одним сообщением с кнопками действий. */
    /** /pnauth unlink <ник> — что привязано; /pnauth unlink <ник> <мессенджер|all> — отвязать, где бы это ни было запрещено. */
    private CompletionStage<List<String>> adminUnlink(List<String> args) {
        var repo = directory();
        if (repo == null || bots.isEmpty()) {
            return completed(messages.text("link.disabled"));
        }
        if (args.isEmpty() || args.size() > 2) {
            return completed(messages.text("admin.commands.unlink"));
        }
        String name = args.get(0);
        String wanted = args.size() == 2 ? service(normalize(args.get(1))) : null;
        return CompletableFuture
            .supplyAsync(() -> repo.findByUsername(name.toLowerCase(Locale.ROOT)), adminExecutor)
            .thenCompose(found -> {
                if (found.isEmpty()) {
                    return CompletableFuture.completedFuture(List.of(messages.text("player-not-found")));
                }
                UUID playerId = found.get().uniqueId();
                String player = found.get().realName();
                return api.verification().bindings(playerId).thenCompose(bindings -> {
                    List<GameLink> linked = bots.values().stream()
                        .filter(bot -> bindings.stream().anyMatch(binding -> bot.id().equals(binding.providerId())))
                        .filter(bot -> wanted == null || "all".equals(wanted) || bot.id().equals(wanted))
                        .toList();
                    if (linked.isEmpty()) {
                        return CompletableFuture.completedFuture(
                            List.of(messages.text("admin.unlink.nothing", Map.of("player", player))));
                    }
                    if (wanted == null) {
                        return CompletableFuture.completedFuture(linked.stream().map(bot -> messages.text(
                            "admin.unlink.entry", Map.of("player", player, "service", bot.displayName(), "id", bot.id(),
                                "account", bindings.stream().filter(binding -> bot.id().equals(binding.providerId()))
                                    .map(binding -> binding.metadata().getOrDefault(ChatBot.ACCOUNT, "—"))
                                    .findFirst().orElse("—")))).toList());
                    }
                    CompletableFuture<?>[] removals = linked.stream().map(bot -> bot.unlink(playerId))
                        .toArray(CompletableFuture[]::new);
                    return CompletableFuture.allOf(removals).thenApply(done -> linked.stream().map(bot -> messages.text(
                        "admin.unlink.done", Map.of("player", player, "service", bot.displayName()))).toList());
                });
            });
    }

    private CompletionStage<List<String>> info(String name) {
        var repo = directory();
        if (repo == null) {
            return completed(messages.text("admin.backup.disabled"));
        }
        return CompletableFuture.supplyAsync(() -> {
            java.util.Optional<AuthRecord> found = repo.findByUsername(name.toLowerCase(Locale.ROOT));
            int sameIp = found.map(record -> {
                String ip = blank(record.lastIp()) ? record.registeredIp() : record.lastIp();
                return blank(ip) ? 0 : repo.findByIp(ip).size();
            }).orElse(0);
            return java.util.Map.entry(found, sameIp);
        }, adminExecutor).thenCompose(entry -> {
            if (entry.getKey().isEmpty()) {
                return CompletableFuture.completedFuture(List.of(messages.text("player-not-found")));
            }
            AuthRecord record = entry.getKey().get();
            String accountName = record.realName() != null ? record.realName() : record.username();
            return api.verification().bindings(record.uniqueId()).thenCombine(api.blocks(accountName), (bindings, blocks) -> {
                AuthStatus status = api.status(record.uniqueId());
                String state = switch (status) {
                    case AUTHENTICATED -> messages.text("admin.info.state_authenticated");
                    case UNAUTHENTICATED, TOTP_PENDING, UNREGISTERED -> messages.text("admin.info.state_waiting");
                    default -> messages.text("admin.info.state_offline");
                };
                String links = bindings.isEmpty() ? messages.text("admin.info.none") : bindings.stream()
                    .map(binding -> {
                        GameLink bot = bots.get(binding.providerId());
                        String service = bot != null ? bot.displayName() : binding.providerId();
                        String account = binding.metadata().get(ChatBot.ACCOUNT);
                        return account == null || account.isBlank() ? service : service + " " + account;
                    })
                    .collect(java.util.stream.Collectors.joining(", "));
                String lastIp = blank(record.lastIp()) ? "—" : record.lastIp();
                Map<String, String> values = new java.util.HashMap<>();
                values.put("player", record.realName() != null ? record.realName() : record.username());
                values.put("state", state);
                values.put("uuid", record.uniqueId().toString());
                values.put("registered_at", date(record.registeredAt()));
                values.put("registered_ip", blank(record.registeredIp()) ? "—" : record.registeredIp());
                values.put("last_login", record.lastLoginAt() != null
                    ? date(record.lastLoginAt())
                    : messages.text("admin.info.never"));
                values.put("last_ip", lastIp);
                values.put("totp", messages.text(record.totpSecret() != null ? "admin.info.on" : "admin.info.off"));
                values.put("premium", messages.text(record.premium() ? "admin.info.yes" : "admin.info.no"));
                values.put("links", links);
                values.put("count", Integer.toString(entry.getValue()));
                List<String> lines = new java.util.ArrayList<>();
                for (String key : List.of("header", "uuid", "registered", "last_login", "protection", "links")) {
                    lines.add(messages.text("admin.info." + key, values));
                }
                if (entry.getValue() > 1) {
                    lines.add(messages.text("admin.info.same_ip", values));
                }
                if (blocks.any()) {
                    values.put("blocks", blocksText(blocks));
                    lines.add(messages.text("admin.info.blocks", values));
                }
                lines.add(messages.text("admin.info.actions", values));
                return lines;
            });
        }).exceptionally(error -> {
            logFailure("info", error);
            return List.of(messages.text("operation-error"));
        });
    }

    /** /pnauth ip <IP | игрок>: все аккаунты, которые регистрировались или входили с этого IP. */
    private CompletionStage<List<String>> ip(String target) {
        var repo = directory();
        if (repo == null) {
            return completed(messages.text("admin.backup.disabled"));
        }
        return CompletableFuture.supplyAsync(() -> {
            String ip = target;
            if (!target.contains(".") && !target.contains(":")) {
                java.util.Optional<AuthRecord> player = repo.findByUsername(target.toLowerCase(Locale.ROOT));
                if (player.isEmpty()) {
                    return List.of(messages.text("player-not-found"));
                }
                ip = blank(player.get().lastIp()) ? player.get().registeredIp() : player.get().lastIp();
                if (blank(ip)) {
                    return List.of(messages.text("admin.ip.empty", Map.of("ip", "—")));
                }
            }
            List<AuthRecord> accounts = repo.findByIp(ip);
            if (accounts.isEmpty()) {
                return List.of(messages.text("admin.ip.empty", Map.of("ip", ip)));
            }
            List<String> lines = new java.util.ArrayList<>();
            lines.add(messages.text("admin.ip.header", Map.of("ip", ip, "count", Integer.toString(accounts.size()))));
            for (AuthRecord record : accounts) {
                boolean registered = ip.equals(record.registeredIp());
                boolean logged = ip.equals(record.lastIp());
                String how = messages.text(registered && logged ? "admin.ip.both"
                    : registered ? "admin.ip.registered_here" : "admin.ip.logged_here");
                lines.add(messages.text("admin.ip.entry", Map.of(
                    "player", record.realName() != null ? record.realName() : record.username(),
                    "how", how,
                    "last_login", record.lastLoginAt() != null
                        ? date(record.lastLoginAt())
                        : messages.text("admin.info.never"))));
            }
            return lines;
        }, adminExecutor).exceptionally(error -> {
            logFailure("ip", error);
            return List.of(messages.text("operation-error"));
        });
    }

    /** Блокировки одной строкой: «перезаход 4 с, вход 50 с, IP 30 с». */
    private String blocksText(ru.privatenull.pnauth.api.AccessBlocks blocks) {
        List<String> parts = new java.util.ArrayList<>();
        if (blocks.rejoinSeconds() > 0) {
            parts.add(messages.text("admin.unlock.rejoin", Map.of("seconds", Long.toString(blocks.rejoinSeconds()))));
        }
        if (blocks.lockoutSeconds() > 0) {
            parts.add(messages.text("admin.unlock.lockout", Map.of("seconds", Long.toString(blocks.lockoutSeconds()))));
        }
        if (blocks.banSeconds() > 0) {
            parts.add(messages.text("admin.unlock.ban", Map.of("seconds", Long.toString(blocks.banSeconds()))));
        }
        return String.join(", ", parts);
    }

    /** /pnauth alerts: включить или выключить себе уведомления о мультиаккаунтах. */
    private CompletionStage<List<String>> alerts(AuthCommandRequest request) {
        if (!request.isPlayer()) {
            return completed(messages.text("only-player"));
        }
        var repo = directory();
        if (repo == null) {
            return completed(messages.text("admin.backup.disabled"));
        }
        return CompletableFuture.supplyAsync(() -> {
            boolean on = ru.privatenull.pnauth.flow.MultiAccountAlerts.toggle(repo, request.uniqueId(), System.currentTimeMillis());
            return List.of(messages.text(on ? "admin.alts.on" : "admin.alts.off"));
        }, adminExecutor).exceptionally(error -> {
            logFailure("alerts", error);
            return List.of(messages.text("operation-error"));
        });
    }

    /** Аккаунты всей сети; {@code null}, пока команды администратора не подключены. */
    private ru.privatenull.pnauth.storage.AccountDirectory directory() {
        AuthRepository local = repository;
        if (local == null) {
            return null;
        }
        return api instanceof ru.privatenull.pnauth.service.AuthService service ? service.directory() : local;
    }

    /** /pnauth security [ok | show | hide | <ник>]: кто пытался войти в аккаунт. Чужой — только с правом на уведомления. */
    private CompletionStage<List<String>> security(AuthCommandRequest request, List<String> args) {
        var repo = directory();
        if (repo == null) {
            return completed(messages.text("admin.backup.disabled"));
        }
        UUID own = request.uniqueId();
        if (!api.isAuthenticated(own)) {
            return completed(messages.text("result.not_authenticated"));
        }
        String argument = args.isEmpty() ? "" : args.get(0);
        boolean show = "show".equalsIgnoreCase(argument);
        boolean toggle = show || "hide".equalsIgnoreCase(argument);
        if (!argument.isEmpty() && !"ok".equalsIgnoreCase(argument) && !toggle
                && !request.permissionChecker().test(ru.privatenull.pnauth.flow.MultiAccountAlerts.PERMISSION)) {
            return completed(messages.text("no-permission"));
        }
        return CompletableFuture.supplyAsync(() -> {
            long now = System.currentTimeMillis();
            if ("ok".equalsIgnoreCase(argument)) {
                ru.privatenull.pnauth.flow.LoginHistory.acknowledge(repo, own, now);
                return List.of(messages.text("security.acknowledged"));
            }
            if (toggle) {
                messages.views().revealSecurity(own, show);
            }
            UUID target = argument.isEmpty() || toggle ? own : accountId(argument).orElse(null);
            if (target == null) {
                return List.of(messages.text("security.unknown_player"));
            }
            List<String> lines = new java.util.ArrayList<>(ru.privatenull.pnauth.flow.LoginHistory.describe(
                ru.privatenull.pnauth.flow.LoginHistory.read(repo, target, now), messages,
                messages.views().revealsSecurity(own)));
            if (toggle) {
                // Сразу показываем список в новом виде и подтверждаем, что выбор запомнен.
                lines.add(messages.text(show ? "security.shown" : "security.hidden"));
            }
            return lines;
        }, adminExecutor).exceptionally(error -> {
            logFailure("security", error);
            return List.of(messages.text("operation-error"));
        });
    }

    /** /pnauth backup [list | restore <файл>]. */
    private CompletionStage<List<String>> backup(List<String> args) {
        AuthBackupService service = backups;
        if (service == null) {
            return completed(messages.text("admin.backup.disabled"));
        }
        String action = args.isEmpty() ? "create" : normalize(args.get(0));
        switch (action) {
            case "create", "now", "make" -> {
                return service.create().thenApply(backup -> List.of(messages.text("admin.backup.created", Map.of(
                    "file", backup.name(),
                    "accounts", Integer.toString(backup.accounts()),
                    "size", size(backup.size()))))).exceptionally(error -> {
                        logFailure("backup", error);
                        return List.of(messages.text("admin.backup.error"));
                    });
            }
            case "list" -> {
                return service.list().thenApply(all -> {
                    if (all.isEmpty()) {
                        return List.of(messages.text("admin.backup.empty"));
                    }
                    List<String> lines = new java.util.ArrayList<>();
                    lines.add(messages.text("admin.backup.header", Map.of(
                        "folder", service.folder().getFileName().toString(), "count", Integer.toString(all.size()))));
                    for (AuthBackupService.Backup backup : all.subList(0, Math.min(10, all.size()))) {
                        lines.add(messages.text("admin.backup.entry", Map.of(
                            "file", backup.name(),
                            "date", messages.formats().date(backup.createdAt()),
                            "size", size(backup.size()))));
                    }
                    return lines;
                });
            }
            case "restore" -> {
                if (args.size() != 2) {
                    return completed(messages.text("admin.commands.backup"));
                }
                return service.restore(args.get(1)).thenApply(restored -> List.of(messages.text("admin.backup.restored", Map.of(
                    "accounts", Integer.toString(restored.accounts()),
                    "skipped", Integer.toString(restored.skipped()),
                    "data", Integer.toString(restored.addonRows()))))).exceptionally(error -> {
                        Throwable root = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                        if (root instanceof IllegalArgumentException) {
                            return List.of(messages.text("admin.backup.not_found"));
                        }
                        logFailure("backup restore", error);
                        return List.of(messages.text("admin.backup.error"));
                    });
            }
            default -> {
                return completed(messages.text("admin.commands.backup"));
            }
        }
    }

    private static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return (bytes / 1024) + " KB";
        }
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private String adminResult(String command, AuthResult result, String player) {
        if (result == AuthResult.SUCCESS) {
            return messages.text("admin." + command + ".success", Map.of("player", player));
        }
        if (result == AuthResult.PLAYER_NOT_FOUND) {
            return messages.text("player-not-found");
        }
        return resultMessage(result);
    }

    private static CompletionStage<List<String>> completed(String... messages) {
        return CompletableFuture.completedFuture(List.of(messages));
    }

    private static CompletionStage<List<String>> completed(List<String> messages) {
        return CompletableFuture.completedFuture(messages);
    }

    private static String normalize(String value) {
        String normalized = value != null ? value.trim().toLowerCase(Locale.ROOT) : "";
        return normalized.startsWith("/") ? normalized.substring(1) : normalized;
    }

    @Override
    public void close() {
        if (platformEvents != null) {
            platformEvents.close();
        }
    }
}
