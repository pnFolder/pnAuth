package ru.privatenull.pnauth.platform;

import ru.privatenull.pnauth.config.Config;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.event.ClusterMessageEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.bot.BotNetwork;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.verification.bot.GameLink;
import ru.privatenull.pnauth.verification.bot.RemoteBot;

/** Режим HUB: боты живут в Hub, прокси сообщает, где игрок, и выполняет его просьбы. */
final class HubBotLink {
    private HubBotLink() {
    }

    /** Просит Hub написать игроку или про игрока. */
    static void tell(AuthService authService, UUID playerId, Map<String, String> values) {
        authService.publishClusterEvent(BotNetwork.CHANNEL, "hub",
            playerId, values);
    }

    /** Режим HUB: боты живут в Hub, прокси говорит ему, где игрок, и выполняет «напиши» и «выкинь». */
    static void connect(AuthService authService, AuthEnvironment environment, AuthConfig config,
                                AuthCommandService commands, List<ChatBot> localBots,
                                ScheduledExecutorService executor, Consumer<AutoCloseable> own) {
        String node = Config.NETWORK.CLUSTER.nodeId();
        // Боты Hub появляются в /link сами; свой бот на прокси, если включён, важнее.
        var remote = new ConcurrentHashMap<String, RemoteBot>();
        var catalog = authService.addonStorage(RemoteBot.NAMESPACE);
        var refresh = executor.scheduleWithFixedDelay(() -> catalog.entries("").thenAccept(entries -> {
            remote.keySet().retainAll(entries.keySet());
            entries.forEach((id, description) -> remote.computeIfAbsent(id, key ->
                new RemoteBot(key, authService.verification(),
                    (playerId, values) -> authService.publishClusterEvent(
                        BotNetwork.CHANNEL, "hub", playerId, values)))
                .update(description));
            var all = new LinkedHashMap<String, GameLink>(remote);
            localBots.forEach(bot -> all.put(bot.id(), bot));
            commands.bots(List.copyOf(all.values()));
        }), 0, 10, TimeUnit.SECONDS);
        own.accept(() -> refresh.cancel(false));
        ((DefaultVerificationService) authService.verification())
            .remoteTimeout(id -> {
                var bot = remote.get(id);
                return bot != null ? bot.loginTimeout() : Duration.ofMinutes(2);
            });
        var where = authService.addonStorage(BotNetwork.PLAYERS);
        own.accept(authService.events().subscribe(UserAuthenticatedEvent.class,
            event -> where.put(event.uniqueId(), BotNetwork.KEY, node,
                Duration.ofDays(1)))::close);
        own.accept(authService.events().subscribe(UserQuitEvent.class,
            event -> where.get(event.uniqueId(), BotNetwork.KEY)
                .thenAccept(found -> {
                    // Игрок мог уже зайти через другой прокси: его отметку не трогаем.
                    if (found.filter(node::equals).isPresent()) {
                        where.delete(event.uniqueId(), BotNetwork.KEY);
                    }
                }))::close);
        var heartbeat = executor.scheduleWithFixedDelay(() -> {
            if (environment.getProxy() != null) {
                environment.getProxy().getPlayers().stream().map(player -> player.getUniqueId())
                    .filter(authService::isAuthenticated)
                    .forEach(id -> where.put(id, BotNetwork.KEY, node,
                        Duration.ofDays(1)));
            }
        }, 1, 1, TimeUnit.HOURS);
        own.accept(() -> heartbeat.cancel(false));
        own.accept(authService.events().subscribe(ClusterMessageEvent.class, event -> {
            if (!BotNetwork.CHANNEL.equals(event.channel())
                || !node.equals(event.targetNode())) {
                return;
            }
            if ("pending".equals(event.payload().get("op"))) {
                var bot = remote.get(event.payload().getOrDefault("bot", ""));
                if (bot != null) {
                    bot.pending(event.playerId(), event.payload().get("account"));
                }
                return;
            }
            executor.execute(() -> {
                Audiences audiences = environment.getAudiences();
                OnlinePlayer player = audiences != null ? audiences.player(event.playerId()) : null;
                String text = event.payload().get("text");
                if (player == null || text == null) {
                    return;
                }
                var component = MessageComponents.deserialize(text, authService.messages().format());
                String operation = event.payload().getOrDefault("op", "");
                if ("say".equals(operation)) {
                    player.sendMessage(component);
                } else if ("kick".equals(operation) && environment.getProxy() != null
                    && environment.getProxy().player(event.playerId()) != null) {
                    environment.getProxy().player(event.playerId()).disconnect(component);
                }
            });
        })::close);
    }
}
