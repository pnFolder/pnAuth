package ru.privatenull.pnauth.platform;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.event.UserJoinedEvent;
import ru.privatenull.pnauth.flow.AuthJournal;
import ru.privatenull.pnauth.flow.LinkRequirements;
import ru.privatenull.pnauth.flow.LoginHistory;
import ru.privatenull.pnauth.flow.MultiAccountAlerts;
import ru.privatenull.pnauth.flow.NewPlaceNotice;
import ru.privatenull.pnauth.flow.OnlinePresence;
import ru.privatenull.pnauth.flow.PresenceStore;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubPresenceStore;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.bot.ChatBot;
import ru.privatenull.pnauth.message.Messages;

/** Всё вокруг входа игрока: маршрут, одна сессия, журнал и предупреждения. */
final class FlowStartup {
    private FlowStartup() {
    }

    static ProxyAuthFlow start(AuthConfig config, Path dataFolder, NetworkProxy proxyAdapter, AuthService authService,
                               AuthMessages messages, JdbcAuthRepository repository, HubApiClient hubClient, List<ChatBot> bots,
                               ScheduledExecutorService backupExecutor, StartupResources resources, PnLogger logger) {
        ProxySettings proxySettings = config.proxy();
        ProxyAuthFlow proxyFlow = new ProxyAuthFlow(authService, proxySettings, config.access(), messages, proxyAdapter);
        LinkRequirements links = resources.own(new LinkRequirements(authService.events(), proxyAdapter,
            authService.verification(), messages, config.links(),
            !bots.isEmpty() || config.cluster().mode() == ClusterMode.HUB, backupExecutor));
        proxyFlow.links(links);
        // Работает при любом режиме: два прокси с одной базой защищены, даже если network.yml забыли настроить.
        if (config.singleSession() && proxyAdapter != null) {
            // В режиме HUB у каждого прокси своя база, поэтому отметки «ник занят» лежат в Hub.
            var places = hubClient != null
                ? new HubPresenceStore(hubClient)
                : PresenceStore.of(repository);
            var presence = new OnlinePresence(authService.events(), places,
                config.cluster().nodeId(), id -> proxyAdapter.player(id) != null, id -> {
                    var player = proxyAdapter.player(id);
                    if (player != null) {
                        player.disconnect(MessageComponents.deserialize(
                            Messages.ACCESS.ALREADY_ONLINE.text(), messages.format()));
                    }
                }, backupExecutor);
            var heartbeat = authService.platform().getTasks().schedule(
                TaskSpec.builder()
                    .delay(OnlinePresence.refreshEvery())
                    .interval(OnlinePresence.refreshEvery())
                    .action(context -> presence.refresh())
                    .build());
            resources.own(presence);
            resources.own((AutoCloseable) heartbeat::cancel);
            proxyFlow.presence(presence);
            // Перезагрузка плагина: кто уже в игре, тот и держит свой ник.
            for (var online : proxyAdapter.getPlayers()) {
                if (authService.isAuthenticated(online.getUniqueId())) {
                    presence.adopt(online.getUniqueId(),
                        AudienceExtensions.name(online));
                }
            }
            logger.info("single-session: один аккаунт — один прокси, узел " + presence.instance());
        }
        PnLogger journalLogger = logger.with("component", "journal");
        resources.own(new AuthJournal(authService.events(), dataFolder, config.journal(),
            config.formats(), backupExecutor, journalLogger::info,
            id -> authService.user(id).map(user -> user.lastIp()).orElse("")));
        List<ChatBot> alertBots = bots;
        alertBots.forEach(bot -> bot.securityAcknowledge(id -> LoginHistory
            .acknowledge(authService.sharedData(), id, System.currentTimeMillis())));
        boolean botsInHub = config.cluster().mode() == ClusterMode.HUB;
        resources.own(new NewPlaceNotice(authService.events(), authService.protection(),
            id -> authService.verification().bindings(id).thenApply(all -> all.stream().anyMatch(binding ->
                !"false".equals(binding.metadata().get(
                    DefaultVerificationService.CONFIRM_LOGIN)))),
            (id, ip) -> {
                alertBots.forEach(bot -> bot.newPlace(id, ip));
                if (botsInHub) {
                    HubBotLink.tell(authService, id, Map.of("op", "place", "ip", ip));
                }
            }, backupExecutor));
        resources.own(new LoginHistory(authService.events(), proxyAdapter,
            authService.sharedData(), messages, config.securityAlerts(), (id, ip, count) -> {
                alertBots.forEach(bot -> bot.securityAlert(id, ip, count));
                if (botsInHub) {
                    HubBotLink.tell(authService, id,
                        Map.of("op", "alert", "ip", ip, "count", Integer.toString(count)));
                }
            }, backupExecutor));
        PnLogger altsLogger = logger.with("component", "multi-accounts");
        ScheduledExecutorService viewLoader = backupExecutor;
        resources.own(authService.events().subscribe(UserJoinedEvent.class,
            event -> viewLoader.execute(() -> messages.views().preload(event.uniqueId())))::close);
        resources.own(new MultiAccountAlerts(authService.events(), proxyAdapter,
            authService.directory(),
            messages, config.features(), backupExecutor, altsLogger::info));
        return proxyFlow;
    }
}
