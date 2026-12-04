package ru.privatenull.pnauth.platform;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.api.config.ManagedConfig;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import ru.privatenull.pnauth.cluster.BotLeader;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.config.AddonConfigs;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.MessageLayout;
import ru.privatenull.pnauth.config.files.MessengersFile;
import ru.privatenull.pnauth.event.ClusterMessageEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.verification.bot.Banners;
import ru.privatenull.pnauth.verification.bot.BotAdmins;
import ru.privatenull.pnauth.verification.bot.BotNetwork;
import ru.privatenull.pnauth.verification.bot.BotTextsFile;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GamePlayers;
import ru.privatenull.pnauth.verification.discord.DiscordBot;
import ru.privatenull.pnauth.verification.discord.DiscordConfig;
import ru.privatenull.pnauth.verification.telegram.TelegramBot;
import ru.privatenull.pnauth.verification.telegram.TelegramConfig;
import ru.privatenull.pnauth.verification.vk.VkBot;
import ru.privatenull.pnauth.verification.vk.VkConfig;

/** Боты мессенджеров: сборка по настройкам, запуск и связь между прокси. */
public final class BotStartup {
    private BotStartup() {
    }

    /** Файлы texts/<бот>.yml на область конфигов: при перезагрузке они перечитываются, а не регистрируются заново. */
    private static final Map<ConfigScope, Map<String, ManagedConfig<?>>> BOT_CONFIGS =
        Collections.synchronizedMap(new WeakHashMap<>());

    @SuppressWarnings("unchecked")
    private static <T> T botConfig(ConfigScope scope, String path, Class<T> type, Supplier<T> defaults) {
        synchronized (BOT_CONFIGS) {
            Map<String, ManagedConfig<?>> files = BOT_CONFIGS.computeIfAbsent(scope, ignored -> new HashMap<>());
            ManagedConfig<T> document = (ManagedConfig<T>) files.get(path);
            if (document == null) {
                document = AddonConfigs.registerYaml(scope, path, type, defaults);
                files.put(path, document);
                return document.loadValue();
            }
            return document.reloadValue();
        }
    }

    /** Картинки сообщений ботов: свои из banners/ или встроенные. */
    private static Banners banners(Path dataFolder, AuthConfig config,
                                                                          PnLogger logger) {
        MessengersFile.Banners settings = config.messengers().BANNERS;
        Banners banners = new Banners(
            dataFolder.resolve("banners"), settings == null || settings.ENABLED, settings == null ? null : settings.OFF);
        try {
            List<String> unknown = banners.prepare();
            if (!unknown.isEmpty()) {
                logger.warning("messengers.yml → banners.off: нет таких картинок: " + String.join(", ", unknown));
            }
        } catch (IOException failure) {
            logger.warning("Не удалось создать папку banners/, берутся встроенные картинки: " + failure.getMessage());
        }
        return banners;
    }

    /** Несколько прокси: один принимает сообщения бота, действия уходят туда, где игрок. */
    private static void connectNetwork(
        List<ChatBot> bots,
        BotNetwork network,
        GamePlayers local,
        AuthService authService,
        AuthRepository repository,
        String node,
        PnLogger logger,
        ScheduledExecutorService executor,
        Consumer<AutoCloseable> own
    ) {
        String instance = node + "#" + UUID.randomUUID().toString().substring(0, 8);
        for (ChatBot bot : bots) {
            var leader = new BotLeader(repository, bot.id(), instance,
                BotLeader.configuredLease(),
                BotLeader.allows(node), Clock.systemUTC(),
                leads -> logger.info(bot.displayName() + ": сообщения бота "
                    + (leads ? "принимает этот прокси" : "принимает другой прокси")));
            leader.refresh();
            long every = leader.refreshEvery().toMillis();
            var renewal = executor.scheduleWithFixedDelay(leader::refresh, every, every,
                TimeUnit.MILLISECONDS);
            own.accept(leader);
            own.accept(() -> renewal.cancel(false));
            bot.network(network, leader::leads);
        }
        own.accept(authService.events().subscribe(UserAuthenticatedEvent.class,
            event -> executor.execute(() -> network.joined(event.uniqueId())))::close);
        own.accept(authService.events().subscribe(UserQuitEvent.class,
            event -> executor.execute(() -> network.left(event.uniqueId())))::close);
        own.accept(authService.events().subscribe(ClusterMessageEvent.class, event -> {
            if (!BotNetwork.CHANNEL.equals(event.channel())
                || !node.equals(event.targetNode())) {
                return;
            }
            executor.execute(() -> {
                var values = event.payload();
                switch (values.getOrDefault("op", "")) {
                    case "say" -> local.send(event.playerId(), values.get("text"));
                    case "kick" -> local.kick(event.playerId(), values.get("text"));
                    default -> bots.stream().filter(bot -> bot.id().equals(values.get("bot"))).findFirst()
                        .ifPresent(bot -> bot.forwarded(values.get("op"), event.playerId(), values));
                }
            });
        })::close);
    }

    /** Запускает ботов из messengers.yml; их тексты — в texts/telegram.yml, vk.yml, discord.yml. */
    static List<ChatBot> start(
        Path dataFolder,
        AuthEnvironment environment,
        AuthConfig config,
        AuthService authService,
        AuthMessages messages,
        AuthCommandService commands,
        PnLogger logger,
        ScheduledExecutorService executor,
        AuthRepository repository,
        Consumer<AutoCloseable> own
    ) {
        ConfigScope scope = environment.module().getConfigs();
        if (scope == null) {
            return List.of();
        }
        String node = config.cluster().nodeId();
        var network = new BotNetwork(repository, node,
            (target, playerId, payload) -> authService.publishClusterEvent(
                BotNetwork.CHANNEL, target, playerId, payload),
            Clock.systemUTC());
        GamePlayers local = new GamePlayers() {
            @Override
            public boolean online(UUID playerId) {
                Audiences audiences = environment.getAudiences();
                return audiences != null && audiences.player(playerId) != null;
            }

            @Override
            public boolean send(UUID playerId, String message) {
                Audiences audiences = environment.getAudiences();
                OnlinePlayer player = audiences != null ? audiences.player(playerId) : null;
                if (player == null) {
                    return false;
                }
                player.sendMessage(MessageComponents.deserialize(message, messages.format()));
                return true;
            }

            @Override
            public boolean kick(UUID playerId, String message) {
                NetworkProxy proxy = environment.getProxy();
                NetworkPlayer player = proxy != null ? proxy.player(playerId) : null;
                if (player == null) {
                    return false;
                }
                player.disconnect(MessageComponents.deserialize(message, messages.format()));
                return true;
            }
        };
        // Игрок может быть на другом прокси: тогда сообщение и отключение отдаются ему.
        GamePlayers players = new GamePlayers() {
            @Override
            public boolean online(UUID playerId) {
                return local.online(playerId) || network.playerNode(playerId).isPresent();
            }

            @Override
            public boolean send(UUID playerId, String message) {
                return local.send(playerId, message) || relay("say", playerId, message);
            }

            @Override
            public boolean kick(UUID playerId, String message) {
                return local.kick(playerId, message) || relay("kick", playerId, message);
            }

            private boolean relay(String operation, UUID playerId, String message) {
                var there = network.playerNode(playerId);
                there.ifPresent(target -> network.forward(target, "", operation, playerId,
                    Map.of("text", message)));
                return there.isPresent();
            }
        };
        List<ChatBot> bots = createBots(dataFolder, scope, config, authService, messages, commands, players,
            logger, executor);
        if (!bots.isEmpty()) {
            connectNetwork(bots, network, local, authService, repository, node, logger, executor, own);
        }
        bots.forEach(ChatBot::start);
        return List.copyOf(bots);
    }

    /** Боты по {@code messengers.yml}, ещё не запущенные. Одни и те же на прокси и в Hub. */
    public static List<ChatBot> createBots(
        Path dataFolder,
        ConfigScope scope,
        AuthConfig config,
        AuthService authService,
        AuthMessages messages,
        AuthCommandService commands,
        GamePlayers players,
        PnLogger logger,
        ScheduledExecutorService executor
    ) {
        TelegramConfig telegram = TelegramConfig.of(config.messengers().TELEGRAM,
            botConfig(scope, MessageLayout.TELEGRAM, BotTextsFile.class, () -> TelegramConfig.defaultTexts(config.locale())))
            .miniApp(config.messengers().TELEGRAM_MINI_APP)
            .widget(config.messengers().TELEGRAM_WIDGET)
            .rich(config.messengers().TELEGRAM_RICH)
            .banners(banners(dataFolder, config, logger));
        VkConfig vk = VkConfig.of(config.messengers().VK,
            botConfig(scope, MessageLayout.VK, BotTextsFile.class, () -> VkConfig.defaultTexts(config.locale())));
        DiscordConfig discord = DiscordConfig.of(config.messengers().DISCORD,
            botConfig(scope, MessageLayout.DISCORD, BotTextsFile.class, () -> DiscordConfig.defaultTexts(config.locale())));
        List<ChatBot> bots = new ArrayList<>();
        if (TelegramBot.usable(telegram)) {
            bots.add(new TelegramBot(telegram, authService, authService.addonStorage(TelegramBot.CHATS_NAMESPACE),
                players, messages, logger.with("component", "telegram"), executor));
        }
        if (VkBot.usable(vk)) {
            bots.add(new VkBot(vk, authService, authService.addonStorage(VkBot.CHATS_NAMESPACE),
                players, messages, logger.with("component", "vk"), executor));
        }
        if (DiscordBot.usable(discord)) {
            bots.add(new DiscordBot(discord, authService, authService.addonStorage(DiscordBot.CHATS_NAMESPACE),
                players, messages, logger.with("component", "discord"), executor));
        }
        bots.forEach(bot -> bot.passwordRules(config.security().passwordRules()));
        bots.forEach(bot -> bot.unlinkRules(config.links()));
        commands.linkRules(config.links());
        for (ChatBot bot : bots) {
            bot.records(commands::account);
            MessengersFile.Bot settings = switch (bot.id()) {
                case "vk" -> config.messengers().VK;
                case "discord" -> config.messengers().DISCORD;
                default -> config.messengers().TELEGRAM;
            };
            bot.admins(new BotAdmins(
                    settings.ADMINS == null ? null : new BotAdmins.Config(
                        settings.ADMINS.OWNERS, settings.ADMINS.SUPER_ADMINS, settings.ADMINS.ADMINS),
                    authService.addonStorage("pnauth-bot-admins-" + bot.id())),
                commands::accountId);
        }
        MessengersFile.Protection rules = config.messengers().PROTECTION;
        if (rules != null) {
            authService.protection().settings(new AccountProtection.Settings(
                rules.FREEZE, rules.NEW_PLACE_NOTICE, rules.REMEMBER_PLACE, rules.REMEMBER_BUTTON, rules.KNOWN_PLACE));
        }
        bots.forEach(bot -> bot.protection(authService.protection()));
        commands.protection(authService.protection());
        commands.bots(bots);
        return bots;
    }
}
