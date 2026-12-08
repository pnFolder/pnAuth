package ru.privatenull.pnauth.platform;

import ru.privatenull.pnauth.config.Config;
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
import ru.privatenull.pnauth.event.UserJoinedEvent;
import ru.privatenull.pnauth.flow.AuthJournal;
import ru.privatenull.pnauth.flow.LinkRequirements;
import ru.privatenull.pnauth.flow.LoginHistory;
import ru.privatenull.pnauth.flow.MultiAccountAlerts;
import ru.privatenull.pnauth.flow.LoginLog;
import ru.privatenull.pnauth.flow.LoginNotice;
import ru.privatenull.pnauth.flow.NewPlaceNotice;
import ru.privatenull.pnauth.flow.OnlinePresence;
import ru.privatenull.pnauth.flow.PresenceStore;
import ru.privatenull.pnauth.flow.ProxyAuthFlow;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubPresenceStore;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.service.preference.PlayerPrefs;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.bot.ChatBot;

/** Всё вокруг входа игрока: маршрут, одна сессия, журнал и предупреждения. */
final class FlowStartup {
    private FlowStartup() {
    }

    static ProxyAuthFlow start(AuthConfig config, Path dataFolder, NetworkProxy proxyAdapter, AuthService authService,
                               AuthMessages messages, JdbcAuthRepository repository, HubApiClient hubClient, List<ChatBot> bots,
                               ScheduledExecutorService backupExecutor, StartupResources resources, PnLogger logger) {
        ProxyAuthFlow proxyFlow = new ProxyAuthFlow(authService, messages, proxyAdapter);
        LinkRequirements links = resources.own(new LinkRequirements(authService.events(), proxyAdapter,
            authService.verification(), messages,
            !bots.isEmpty() || Config.NETWORK.CLUSTER.mode() == ClusterMode.HUB, backupExecutor));
        proxyFlow.links(links);
        PnLogger journalLogger = logger.with("component", "journal");
        AuthJournal journal = resources.own(new AuthJournal(authService.events(), dataFolder,
            config.formats(), backupExecutor, journalLogger::info,
            id -> authService.user(id).map(user -> user.lastIp()).orElse("")));
        // Работает при любом режиме: два прокси с одной базой защищены, даже если config.yml → network забыли настроить.
        if (Config.NETWORK.CLUSTER.SINGLE_SESSION && proxyAdapter != null) {
            if (OnlinePresence.proxyTimeoutProblem() != null) {
                throw new IllegalStateException("single-session: " + OnlinePresence.proxyTimeoutProblem());
            }
            // В режиме HUB у каждого прокси своя база, поэтому отметки «ник занят» лежат в Hub.
            var places = hubClient != null
                ? new HubPresenceStore(hubClient)
                : PresenceStore.of(repository);
            var presence = new OnlinePresence(authService.events(), places,
                Config.NETWORK.CLUSTER.nodeId(), id -> proxyAdapter.player(id) != null, id -> {
                    var player = proxyAdapter.player(id);
                    if (player != null) {
                        player.disconnect(MessageComponents.deserialize(
                            Config.TEXTS.LOGIN.ACCESS.ALREADY_ONLINE.text(), messages.format()));
                    }
                }, backupExecutor);
            // Каждый сбой: в консоль, в logs/security.log, в диагностику pnLibrary и, если можно, администраторам в бота.
            PnLogger presenceLogger = logger.with("component", "presence");
            presence.incidents(incident -> {
                authService.incidents().add(incident);
                presenceLogger.warning(incident.line());
                journal.security(incident.line());
                if (incident.kind().alerts() && Config.NETWORK.CLUSTER.ALERT_ADMINS) {
                    String detail = (incident.player().isEmpty() ? "" : incident.player() + ": ") + incident.detail();
                    bots.forEach(bot -> bot.adminAlert(incident.kind().name(), detail));
                    // Боты Hub получают просьбу через очередь прокси: она дойдёт, даже если связь пропадала.
                    if (Config.NETWORK.CLUSTER.mode() == ClusterMode.HUB) {
                        HubBotLink.tell(authService, new java.util.UUID(0, 0),
                            Map.of("op", "admin", "kind", incident.kind().name(), "detail", detail));
                    }
                }
            });
            var heartbeat = authService.platform().getTasks().schedule(
                TaskSpec.builder()
                    .delay(OnlinePresence.refreshEvery())
                    .interval(OnlinePresence.refreshEvery())
                    .action(context -> presence.refresh())
                    .build());
            resources.own(presence);
            resources.own((AutoCloseable) heartbeat::cancel);
            proxyFlow.presence(presence);
            logger.info("single-session: один аккаунт — один прокси, узел " + presence.instance() + ", срок отметки "
                + OnlinePresence.lifetimeMillis() / 1000 + " с");
            // Сначала снимаем отметки прошлого запуска этого узла, и только потом занимаем ники теми, кто уже в игре
            // (перезагрузка плагина). Иначе игрок видел бы отметку своего же прошлого запуска и его выгоняло бы
            // сообщением «Аккаунт уже в игре».
            var alreadyOnline = new java.util.ArrayList<java.util.Map.Entry<java.util.UUID, String>>();
            for (var online : proxyAdapter.getPlayers()) {
                if (authService.isAuthenticated(online.getUniqueId())) {
                    alreadyOnline.add(java.util.Map.entry(online.getUniqueId(), AudienceExtensions.name(online)));
                }
            }
            backupExecutor.execute(() -> {
                int freed = presence.cleanLeftovers();
                if (freed > 0) {
                    logger.warning("single-session: освобождено ников от прошлого запуска этого узла: " + freed
                        + " (если у двух прокси один node-id, задайте разные)");
                }
                alreadyOnline.forEach(entry -> presence.adopt(entry.getKey(), entry.getValue()));
            });
            if (OnlinePresence.lifetimeNote() != null) {
                logger.warning("single-session: " + OnlinePresence.lifetimeNote());
            }
        }
        List<ChatBot> alertBots = bots;
        alertBots.forEach(bot -> bot.securityAcknowledge(id -> LoginHistory
            .acknowledge(authService.sharedData(), id, System.currentTimeMillis())));
        boolean botsInHub = Config.NETWORK.CLUSTER.mode() == ClusterMode.HUB;
        resources.own(new LoginLog(authService.events(), authService.addonStorage(LoginLog.NAMESPACE)));
        // Личный переключатель /auth notices; не прочиталось — берём значение по умолчанию из настроек.
        java.util.function.Predicate<java.util.UUID> wantsNotices = id -> {
            boolean byDefault = Config.MESSENGERS.PROTECTION.NOTICES_DEFAULT_ON;
            try {
                return PlayerPrefs.enabled(authService.sharedData(), id, PlayerPrefs.NOTICES, byDefault,
                    System.currentTimeMillis());
            } catch (RuntimeException unavailable) {
                return byDefault;
            }
        };
        resources.own(new LoginNotice(authService.events(),
            () -> Config.MESSENGERS.PROTECTION.LOGIN_NOTICE,
            id -> authService.verification().bindings(id).thenApply(all -> all.stream().anyMatch(binding ->
                !"false".equals(binding.metadata().get(DefaultVerificationService.CONFIRM_LOGIN)))),
            notice -> {
                if (!wantsNotices.test(notice.player())) {
                    return;
                }
                alertBots.forEach(bot -> bot.loggedIn(notice.player(), notice.ip(), notice.method()));
                if (botsInHub) {
                    HubBotLink.tell(authService, notice.player(),
                        Map.of("op", "login", "ip", notice.ip(), "method", notice.method()));
                }
            }));
        resources.own(new NewPlaceNotice(authService.events(), authService.protection(),
            id -> authService.verification().bindings(id).thenApply(all -> all.stream().anyMatch(binding ->
                !"false".equals(binding.metadata().get(
                    DefaultVerificationService.CONFIRM_LOGIN)))),
            (id, ip) -> {
                if (!wantsNotices.test(id)) {
                    return;
                }
                alertBots.forEach(bot -> bot.newPlace(id, ip));
                if (botsInHub) {
                    HubBotLink.tell(authService, id, Map.of("op", "place", "ip", ip));
                }
            }, backupExecutor));
        resources.own(new LoginHistory(authService.events(), proxyAdapter,
            authService.sharedData(), messages, (id, ip, count) -> {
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
            messages, config.files(), backupExecutor, altsLogger::info));
        return proxyFlow;
    }
}
