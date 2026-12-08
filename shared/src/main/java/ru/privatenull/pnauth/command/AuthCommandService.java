package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.flow.OnlinePresence;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.files.CommandsFile;
import static ru.privatenull.pnauth.command.CommandSupport.normalize;
import static ru.privatenull.pnauth.command.CommandSupport.completed;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.identity.Identity;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.commands.CommandContext;
import org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.security.CaptchaGuard;
import ru.privatenull.pnauth.security.password.CheckQueue;
import ru.privatenull.pnauth.security.password.PasswordHasher;
import ru.privatenull.pnauth.security.password.PasswordPolicy;
import ru.privatenull.pnauth.storage.AuthBackupService;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.verification.bot.GameLink;
import ru.privatenull.pnauth.message.Messages;

/** Команды pnAuth на всех платформах: настройки команд, права, очередь проверок и выбор исполнителя. */
public class AuthCommandService implements AutoCloseable {
    private final AuthApi api;
    private final AuthMessages messages;
    private final SecurityFile security;
    private final AuthPlatformEventAdapter platformEvents;
    private final AuthPlatformBridge platform;
    private final CommandSupport support;
    private final AccountLookup accounts;
    private final LinkCommand links;
    private final SecurityOffer offer;
    private final ErrorCards errorCards;
    private final AccountAdminCommands accountAdmin;
    private final ServerAdminCommands serverAdmin;
    private final AdminCommands admin;
    private final PlayerCommands players;
    private final CommandSuggestions suggestions;
    private volatile CommandsFile commandsFile = CommandsFile.plain();
    /** Когда игрок последний раз вызывал команду: «uuid команда» → миллисекунды. */
    private final Map<String, Long> lastUse = new ConcurrentHashMap<>();

    public AuthCommandService(AuthApi api, AuthMessages messages) {
        this(api, messages, AuthPlatformBridge.NONE, null, PnAuthYamlConfig.plain());
    }

    public AuthCommandService(AuthApi api, AuthMessages messages, AuthPlatformBridge actions) {
        this(api, messages, actions, null, PnAuthYamlConfig.plain());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration
    ) {
        this(api, messages, actions, migration, PnAuthYamlConfig.plain());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration,
        PnAuthYamlConfig files
    ) {
        this(api, messages, actions, migration, files, SecurityFile.plain());
    }

    public AuthCommandService(
        AuthApi api,
        AuthMessages messages,
        AuthPlatformBridge actions,
        AuthMigrationService migration,
        PnAuthYamlConfig files,
        SecurityFile security
    ) {
        this.security = security != null ? security : SecurityFile.plain();
        this.api = api;
        this.messages = messages;
        Messages.use(messages);
        this.platform = actions != null ? actions : AuthPlatformBridge.NONE;
        this.platformEvents = (actions == null || actions == AuthPlatformBridge.NONE)
            ? null
            : new AuthPlatformEventAdapter(api.events(), actions);
        this.support = new CommandSupport(api, messages);
        this.accounts = new AccountLookup(api);
        this.links = new LinkCommand(support);
        this.errorCards = new ErrorCards(support, this.security);
        this.accountAdmin = new AccountAdminCommands(support, accounts, links);
        this.serverAdmin = new ServerAdminCommands(support, accounts, migration);
        this.admin = new AdminCommands(support, accountAdmin, serverAdmin, new AuditCommands(support, accounts, links));
        PnAuthYamlConfig yaml = files != null ? files : PnAuthYamlConfig.plain();
        this.offer = new SecurityOffer(api, messages, links, yaml, SecurityOffer.realTime(), System::currentTimeMillis);
        this.players = new PlayerCommands(support, yaml, links, new SecurityCommand(support, accounts), offer,
            new PrefsCommand(support, accounts));
        this.suggestions = new CommandSuggestions(links, serverAdmin);
    }

    /** Алиасы, кулдауны, права и ярлыки из файле команды. Ставится до регистрации команд. */
    public AuthCommandService commands(CommandsFile file) {
        this.commandsFile = file != null ? file : CommandsFile.plain();
        return this;
    }

    /** Подключает ботов (Telegram, VK, Discord) к команде /link; пустой список — привязка выключена. */
    /** Предложение защиты после регистрации: нужно экрану, чтобы пропустить шаг и отправить карточку. */
    public SecurityOffer offer() {
        return offer;
    }

    public void bots(List<? extends GameLink> list) {
        links.bots(list);
    }

    /** Подключённые боты по id. */
    public Map<String, GameLink> bots() {
        return links.bots();
    }

    /** Подключает базу и резервные копии к /pnauth info, ip и backup. */
    public void admin(AuthRepository repository, AuthBackupService backups, Executor executor) {
        accounts.connect(repository, executor);
        serverAdmin.backups(backups);
    }

    /** Подключает встроенный сервер к /pnauth limbo; {@code null} — он выключен. */
    public void limbo(LimboServer server, String provider, Executor executor) {
        serverAdmin.limbo(server, provider, executor);
    }

    /** Папка плагина для /pnauth config. */
    public void configFolder(Path folder) {
        serverAdmin.configFolder(folder);
    }

    /** Подключает отметки «ник занят» к /pnauth presence и release; {@code null} — защита выключена. */
    public void presence(OnlinePresence value) {
        admin.presence(value);
    }

    public void protection(AccountProtection value) {
        accountAdmin.protection(value);
    }

    /** Блокировки за капчу видны и снимаются через /auth unlock. */
    public void captchaGuard(CaptchaGuard guard) {
        accountAdmin.captchaGuard(guard);
    }

    /** Капча: пока не пройдена, пароль не проверяется, как бы команду ни написали. */
    public void passwordGate(Predicate<UUID> gate) {
        players.passwordGate(gate);
    }

    /** Аккаунт из базы с ником в том виде, как при регистрации: нужен ботам для игроков не в сети. */
    public Optional<AuthUser> account(UUID playerId) {
        return accounts.account(playerId);
    }

    /** UUID аккаунта по нику: нужен админ-панели ботов. */
    public Optional<UUID> accountId(String name) {
        return accounts.accountId(name);
    }

    /** Консоль ({@code null}) может всегда, игрок — только после входа. */
    public boolean mayAdminister(UUID player) {
        return admin.allowed(player);
    }

    public List<CommandDefinition> definitions() {
        CommandsFile settings = commandsFile;
        List<CommandDefinition> result = new ArrayList<>();
        Set<String> taken = new HashSet<>();
        for (String name : CommandsFile.NAMES) {
            CommandsFile.Command command = settings.command(name);
            if (!command.ENABLED && !"auth".equals(name)) {
                continue;
            }
            String[] aliases = command.aliases().stream().filter(taken::add).toArray(String[]::new);
            taken.add(name);
            result.add(CommandDefinition.command(name, builder -> builder.aliases(aliases)));
        }
        settings.shortcuts().forEach((shortcut, target) -> {
            if (taken.add(shortcut)
                && (settings.canonical(ExternalShortcuts.root(target)).isPresent() || ExternalShortcuts.allowed(settings, shortcut))) {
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
        String alias = commandsFile.canonical(normalize(context.getInvokedAlias())).orElse(normalize(context.getInvokedAlias()));
        CompletionStage<List<String>> result = execute(
            new AuthCommandRequest(
                uniqueId,
                AudienceExtensions.name(context.getSender()),
                context.getInvokedAlias(),
                context.getArguments(),
                permission -> AudienceExtensions.hasPermission(context.getSender(), permission),
                permission -> AudienceExtensions.permissionValue(context.getSender(), permission)
            )
        );
        // Карточки только для команд из чата: окно авторизации показывает ошибку своим текстом.
        return result.thenApply(output -> errorCards.apply(alias, uniqueId, AudienceExtensions.name(context.getSender()), output));
    }

    /** Команда, собранная из сообщения в чате: ошибки оформляются так же, как у набранной команды. */
    public CompletionStage<List<String>> executeFromChat(AuthCommandRequest request) {
        return execute(request)
            .thenApply(output -> errorCards.apply(request.command(), request.uniqueId(), request.username(), output));
    }

    /**
     * Проверяет новый пароль сразу после первого ввода, чтобы не просить повторять негодный.
     * Возвращает сообщение об отказе или {@code null}, если пароль подходит.
     */
    public CompletionStage<String> checkNewPassword(UUID uniqueId, String player, String password) {
        return CompletableFuture.supplyAsync(() -> {
            AuthResult refusal = password.length() < security.PASSWORD.MIN_LENGTH
                || password.length() > security.PASSWORD.MAX_LENGTH
                ? AuthResult.INVALID_PASSWORD_FORMAT
                : PasswordPolicy.check(security.PASSWORD, player, password);
            return refusal == null ? null
                : String.join("\n", errorCards.apply("register", uniqueId, player, List.of(support.resultMessage(refusal))));
        });
    }

    /** Почему игроку нельзя эту команду сейчас: выключена, нет права или не прошёл кулдаун; {@code null} — можно. */
    private String refusal(AuthCommandRequest request, String name) {
        CommandsFile.Command rules = commandsFile.command(name);
        if (!rules.ENABLED && !"auth".equals(name)) {
            return Config.TEXTS.COMMANDS.NO_PERMISSION.text();
        }
        if (!request.allows(rules.access(), "pnauth.command." + name)) {
            return Config.TEXTS.COMMANDS.NO_PERMISSION.text();
        }
        if (request.isPlayer() && !rules.cooldown().isZero()) {
            String key = request.uniqueId() + " " + name;
            long now = System.currentTimeMillis();
            Long last = lastUse.get(key);
            long left = last == null ? 0 : last + rules.cooldown().toMillis() - now;
            if (left > 0) {
                return Config.TEXTS.COMMANDS.COMMAND_COOLDOWN.text(Map.of("seconds", Long.toString((left + 999) / 1000)));
            }
            lastUse.put(key, now);
            if (lastUse.size() > 10_000) {
                lastUse.values().removeIf(time -> now - time > 60_000);
            }
        }
        return null;
    }

    /** Чей пароль или код сейчас проверяется. */
    private final Set<UUID> checking = ConcurrentHashMap.newKeySet();
    private final CheckQueue queue =
        new CheckQueue(
            PasswordHasher::parallelism);
    private volatile Function<UUID, Consumer<Boolean>> progress =
        id -> success -> { };

    /** Что показывать, пока идёт проверка; возвращённое вызывается с итогом. */
    public void progress(Function<UUID, Consumer<Boolean>> value) {
        this.progress = value;
    }

    /**
     * Вход, регистрация и код: у игрока считается не больше одной проверки сразу, поэтому спам паролем
     * не нагружает сервер.
     */
    public CompletionStage<List<String>> execute(AuthCommandRequest request) {
        String typed = normalize(request.command());
        if (ExternalShortcuts.allowed(commandsFile, typed)) {
            return completed(ExternalShortcuts.run(commandsFile.shortcuts().get(typed), request, api, platform));
        }
        UUID id = request.uniqueId();
        String effective = effectiveCommand(request);
        if (!request.isPlayer() || id == null || request.arguments().isEmpty()
            || !checksPassword(effective) || api.isAuthenticated(id)) {
            return run(request);
        }
        if (!checking.add(id)) {
            return completed(Config.TEXTS.COMMANDS.RESULT.CHECKING.text());
        }
        Consumer<Boolean> done;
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
        return commandsFile.canonical(name).orElse(name);
    }

    /** Какая команда выполнится на самом деле: с учётом сокращений и {@code /auth <команда>}. */
    private String effectiveCommand(AuthCommandRequest request) {
        String command = normalize(request.command());
        List<String> args = request.arguments();
        String shortcut = commandsFile.shortcuts().get(command);
        if (shortcut != null && commandsFile.canonical(command).isEmpty()) {
            List<String> parts = new ArrayList<>(List.of(shortcut.trim().split("\\s+")));
            command = normalize(parts.remove(0));
            parts.addAll(args);
            args = parts;
        }
        command = canonicalName(command);
        if (("auth".equals(command) || "pnauth".equals(command)) && !args.isEmpty()) {
            String sub = normalize(args.get(0));
            // /auth register — команда администратора, а не регистрация игрока.
            command = AdminCommands.handles(sub) ? "auth" : canonicalName(sub);
        }
        return command;
    }

    private boolean checksPassword(String canonical) {
        return "login".equals(canonical) || "l".equals(canonical) || "register".equals(canonical)
            || "reg".equals(canonical) || "totp".equals(canonical) || "2fa".equals(canonical);
    }

    private CompletionStage<List<String>> run(AuthCommandRequest request) {
        CommandsFile settings = commandsFile;
        String command = normalize(request.command());
        List<String> args = request.arguments();
        String shortcut = settings.shortcuts().get(command);
        if (shortcut != null && settings.canonical(command).isEmpty()) {
            List<String> parts = new ArrayList<>(List.of(shortcut.trim().split("\\s+")));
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
                return completed(messages.lines(request.isPlayer() ? Config.TEXTS.COMMANDS.HELP : Config.TEXTS.ADMIN.ADMIN_HELP));
            }
            command = normalize(args.get(0));
            args = args.subList(1, args.size());
        }

        // /auth login, /auth totp и т.п. — те же команды: выключение, право и кулдаун действуют и здесь.
        if (adminRoot && !AdminCommands.handles(command)) {
            String sub = settings.canonical(command).orElse(null);
            if (sub != null && !"auth".equals(sub)) {
                String refusal = refusal(request, sub);
                if (refusal != null) {
                    return completed(refusal);
                }
                command = sub;
            }
        }
        if (adminRoot && AdminCommands.handles(command)) {
            return admin.run(request, command, args);
        }
        if (!request.isPlayer()) {
            return completed(Config.TEXTS.COMMANDS.ONLY_PLAYER.text());
        }
        return players.run(request, command, args);
    }

    public List<String> suggest(CommandContext context) {
        return suggest(context.getInvokedAlias(), context.getArguments());
    }

    public List<String> suggest(String command, List<String> arguments) {
        return suggestions.suggest(command, arguments);
    }

    public String prompt(AuthStatus status) {
        return messages.prompt(status);
    }

    @Override
    public void close() {
        if (platformEvents != null) {
            platformEvents.close();
        }
    }
}
