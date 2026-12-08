package ru.privatenull.pnauth.hub.bot;

import ru.privatenull.pnauth.platform.DataFolder;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.config.Config;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.config.YamlConfigurations;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.config.PnAuthConfiguration;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.hub.service.HubEventBroker;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.Messages;
import ru.privatenull.pnauth.message.ViewPreferences;
import ru.privatenull.pnauth.platform.BackupSchedule;
import ru.privatenull.pnauth.platform.BotStartup;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthMigrationService;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.bot.BotNetwork;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;
import ru.privatenull.pnauth.verification.bot.RemoteBot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.event.ClusterMessageEvent;
import ru.privatenull.pnauth.flow.LoginHistory;
import ru.privatenull.pnauth.storage.AuthBackupService;

/**
 * Боты внутри Hub. Настройки и тексты те же, что у плагина, и лежат в папке {@code pnauth/} рядом с hub.yml.
 * Прокси ботов не запускают: они сообщают, где игрок, и выполняют «напиши» и «выкинь».
 */
public final class HubBots implements AutoCloseable {
    private final ScheduledExecutorService executor;
    private final YamlConfigurations yaml;
    private final AuthConfig config;
    private final PnAuthConfiguration configuration;
    private final PnLogger logger;
    private final AuthBackupService backups;
    private final AutoCloseable backupTask;
    private final AuthService auth;
    private final AuthClusterCoordinator coordinator;
    private final AuthCommandService commands;
    private final List<ChatBot> bots;
    private final GamePlayers players;

    public HubBots(Path folder, AuthRepository repository, TotpService totp, HubHttpServer server,
                   PnLogger logger) throws IOException {
        Files.createDirectories(folder);
        this.executor = Executors.newScheduledThreadPool(2, task -> {
            Thread thread = new Thread(task, "pnauth-hub-bots");
            thread.setDaemon(true);
            return thread;
        });
        this.yaml = new YamlConfigurations(new PlatformOwnership() {
            @Override
            public Path ownerDataFolder(Object owner) {
                return folder;
            }

            @Override
            public Map<String, String> ownerDetails(Object owner) {
                return Map.of("id", "pnauth");
            }
        });
        var scope = yaml.scope(this);
        this.configuration = new PnAuthConfiguration(scope, folder.resolve("config.yml"), logger);
        this.logger = logger;
        AuthConfig config = configuration.load();
        this.config = config;
        Config.use(config.files());
        HttpSettings.activate(config.http());
        var events = new EventDispatcher((listener, event, failure) ->
            logger.error("Ошибка обработчика события", failure)).scope(PluginId.of("pnauth-hub"));
        this.auth = new AuthService(repository, config.security(), totp, config.files(), events,
            new DefaultAuthExtensionRegistry(logger), executor);
        AuthMessages messages = AuthMessagesYamlConfig.compose(config.locale(), config.texts(), config.messageFormat());
        Messages.use(messages);
        messages.views(new ViewPreferences(repository));
        messages.formats(config.formats());
        auth.installMessages(messages);
        this.coordinator = new AuthClusterCoordinator("hub", auth, transport(server.events()),
            DataFolder.hidden(folder, "cluster-outbox"), executor, logger);
        this.commands = new AuthCommandService(auth, messages, AuthPlatformBridge.NONE,
            new AuthMigrationService(repository, auth::migrationWork), config.files(), config.security())
            .commands(Config.COMMANDS);
        // Без этого боты не находят аккаунты по нику; заодно отсюда копии базы.
        this.backups = new AuthBackupService(repository,
            folder.resolve(Config.DATABASE.BACKUP.folder()), Clock.systemUTC(), executor);
        commands.admin(repository, backups, executor);
        this.backupTask = BackupSchedule.start(backups, executor, logger);
        BotNetwork network = new BotNetwork(repository, "hub", (target, playerId, payload) ->
            auth.publishClusterEvent(BotNetwork.CHANNEL, target, playerId, payload), Clock.systemUTC());
        this.players = new GamePlayers() {
            @Override
            public boolean online(UUID playerId) {
                return network.playerNode(playerId).isPresent();
            }

            @Override
            public boolean send(UUID playerId, String message) {
                return relay("say", playerId, message);
            }

            @Override
            public boolean kick(UUID playerId, String message) {
                return relay("kick", playerId, message);
            }

            private boolean relay(String operation, UUID playerId, String message) {
                var node = network.playerNode(playerId);
                node.ifPresent(target -> network.forward(target, "", operation, playerId, Map.of("text", message)));
                return node.isPresent();
            }
        };
        this.bots = BotStartup.createBots(folder, scope, config, auth, messages, commands, players, logger,
            executor);
        // Игрок на прокси: туда уходит «привязка ждёт», оттуда приходят «подтвердить», «отменить», «отвязать».
        bots.forEach(bot -> bot.pendingListener((playerId, account) -> network.playerNode(playerId)
            .ifPresent(node -> network.forward(node, bot.id(), "pending", playerId, Map.of("account", account)))));
        bots.forEach(bot -> bot.securityAcknowledge(id -> LoginHistory
            .acknowledge(repository, id, System.currentTimeMillis())));
        events.subscribe(ClusterMessageEvent.class, event -> {
            if (BotNetwork.CHANNEL.equals(event.channel()) && "hub".equals(event.targetNode())) {
                executor.execute(() -> fromProxy(event.playerId(), event.payload()));
            }
        });
        bots.forEach(ChatBot::start);
        executor.scheduleWithFixedDelay(() -> announce(repository), 0, 10, TimeUnit.SECONDS);
        logger.info("Боты Hub: " + (bots.isEmpty() ? "не настроены, см. " + folder.resolve("messengers/common.yml")
            : bots.stream().map(ChatBot::displayName).collect(Collectors.joining(", "))));
    }

    /** Описывает запущенных ботов, чтобы прокси показали их в /link. Запись гаснет, если Hub выключен. */
    private void announce(AuthRepository repository) {
        long now = System.currentTimeMillis();
        for (ChatBot bot : bots) {
            if (bot.ready()) {
                repository.putAddonData(RemoteBot.NAMESPACE, "", bot.id(), RemoteBot.describe(bot), now + 30_000, now);
            }
        }
    }

    private void fromProxy(UUID playerId, Map<String, String> values) {
        String ip = values.getOrDefault("ip", "");
        switch (values.getOrDefault("op", "")) {
            case "alert" -> bots.forEach(bot -> bot.securityAlert(playerId, ip,
                Integer.parseInt(values.getOrDefault("count", "1"))));
            case "place" -> bots.forEach(bot -> bot.newPlace(playerId, ip));
            case "login" -> bots.forEach(bot -> bot.loggedIn(playerId, ip, values.getOrDefault("method", "PASSWORD")));
            case "admin" -> bots.forEach(bot -> bot.adminAlert(values.getOrDefault("kind", ""), values.getOrDefault("detail", "")));
            default -> {
            }
        }
        bots.stream().filter(bot -> bot.id().equals(values.get("bot"))).findFirst().ifPresent(bot -> {
            switch (values.getOrDefault("op", "")) {
                case "accept" -> bot.accept(playerId);
                case "deny" -> bot.deny(playerId);
                case "unlink" -> bot.unlink(playerId);
                default -> {
                }
            }
        });
    }

    /** События Hub для самого Hub: свои уходят в очередь прокси, чужие приходят сюда. */
    private static ClusterTransport transport(HubEventBroker broker) {
        return new ClusterTransport() {
            @Override
            public void publish(ClusterEvent event) {
                broker.publish(HubEventWire.from(event));
            }

            @Override
            public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
                return broker.subscribe(event -> {
                    if (!"hub".equals(event.sourceNode())) {
                        listener.accept(event);
                    }
                });
            }

            @Override
            public boolean healthy() {
                return true;
            }

            @Override
            public void close() {
            }
        };
    }

    public AuthBackupService backups() {
        return backups;
    }

    /** Раз в 30 секунд перечитывает файлы: прокси получают правки сами, Hub не должен отставать от них. */
    public void watchSecurity(BiConsumer<SecurityFile,
        LoginMethodsFile> apply) {
        var last = new AtomicReference<>(config);
        executor.scheduleWithFixedDelay(() -> {
            try {
                AuthConfig fresh = configuration.reload();
                AuthConfig before = last.getAndSet(fresh);
                if (!fresh.security().sameAs(before.security()) || !fresh.files().methods.sameAs(before.files().methods)) {
                    Config.use(fresh.files());
                    apply.accept(fresh.security(), fresh.files().methods);
                    logger.info("Hub: правила паролей и входа перечитаны");
                }
            } catch (Exception broken) {
                logger.warning("Hub: настройки не перечитаны, действуют прежние: " + broken.getMessage());
            }
        }, 30, 30, TimeUnit.SECONDS);
    }

    /** Настройки из {@code pnauth/}: по ним Hub проверяет пароли. */
    public AuthConfig config() {
        return config;
    }

    /** Проверка подтверждений в Hub: аддоны и боты должны делить одну. */
    public DefaultVerificationService verification() {
        return (DefaultVerificationService) auth.verification();
    }

    public GamePlayers players() {
        return players;
    }

    @Override
    public void close() {
        bots.forEach(ChatBot::close);
        try {
            if (backupTask != null) {
                backupTask.close();
            }
        } catch (Exception ignored) {
            // Hub выключается.
        }
        coordinator.close();
        commands.close();
        auth.close();
        executor.shutdownNow();
        try {
            yaml.close();
        } catch (Exception ignored) {
            // Hub выключается.
        }
    }
}
