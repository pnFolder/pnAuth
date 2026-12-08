package ru.privatenull.pnauth.platform;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.DatabaseFile;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.cluster.AuthClusterCoordinator;
import ru.privatenull.pnauth.cluster.ClusterMode;
import ru.privatenull.pnauth.cluster.transport.ClusterTransport;
import ru.privatenull.pnauth.cluster.transport.DatabaseClusterTransport;
import ru.privatenull.pnauth.cluster.transport.HubClusterTransport;
import ru.privatenull.pnauth.cluster.transport.NoopClusterTransport;
import ru.privatenull.pnauth.cluster.transport.redis.RedisClusterTransport;
import ru.privatenull.pnauth.config.AuthConfig;
import ru.privatenull.pnauth.config.HubConfigSync;
import ru.privatenull.pnauth.hub.client.HubApiClient;
import ru.privatenull.pnauth.hub.client.HubCredentialAuthority;
import ru.privatenull.pnauth.service.AuthService;

/** Сеть из нескольких прокси: Hub и синхронизация. */
final class ClusterStartup {
    private ClusterStartup() {
    }

    /** В режиме HUB пароли, 2FA и общие данные берутся у Hub; в других режимах возвращает {@code null}. */
    static HubApiClient hub(AuthConfig config, AuthService authService, Supplier<ScheduledExecutorService> background,
                            StartupResources resources) {
        HubApiClient hubClient = null;
        if (Config.NETWORK.CLUSTER.mode() == ClusterMode.HUB) {
            hubClient = resources.own(new HubApiClient(Config.NETWORK.CLUSTER.HUB.address(), background.get()));
            HubCredentialAuthority authority = new HubCredentialAuthority(hubClient);
            authService.installCredentialAuthority(authority);
            authService.installSecondFactorAuthority(authority);
            authService.installCentralAccountAuthority(authority);
            authService.installAddonDataAuthority(authority);
            authService.enableHubVerificationDelegation();
        }
        return hubClient;
    }

    /** Синхронизация между прокси по выбранному режиму. */
    static AuthClusterCoordinator coordinator(AuthConfig config, Path dataFolder, AuthService authService, HubApiClient hubClient,
                                              Supplier<ScheduledExecutorService> background, StartupResources resources,
                                              PnLogger logger) {
        var hubInterval = HubConfigSync.interval();
        if (hubClient != null && !hubInterval.isZero()) {
            HubApiClient client = hubClient;
            var check = background.get().scheduleWithFixedDelay(
                () -> HubConfigSync.check(client),
                hubInterval.toMillis(), hubInterval.toMillis(), TimeUnit.MILLISECONDS);
            resources.own(() -> check.cancel(false));
        }

        AuthClusterCoordinator clusterCoordinator;
        try {
            DatabaseFile.Address database = Config.DATABASE.address(dataFolder);
            ClusterTransport clusterTransport = switch (Config.NETWORK.CLUSTER.mode()) {
                case STANDALONE -> NoopClusterTransport.INSTANCE;
                case SHARED_DATABASE -> new DatabaseClusterTransport(
                    database.url(),
                    database.username(),
                    database.password(),
                    Config.NETWORK.CLUSTER.nodeId(),
                    Duration.ofMillis(500),
                    background.get(),
                    logger.with("component", "cluster")
                );
                case REDIS -> new RedisClusterTransport(
                    Config.NETWORK.CLUSTER.REDIS.uri(),
                    Config.NETWORK.CLUSTER.REDIS.stream(),
                    Config.NETWORK.CLUSTER.nodeId(),
                    background.get(),
                    logger.with("component", "cluster")
                );
                case HUB -> new HubClusterTransport(
                    Objects.requireNonNull(hubClient),
                    Config.NETWORK.CLUSTER.nodeId(),
                    background.get(),
                    logger.with("component", "cluster")
                );
            };
            clusterCoordinator = new AuthClusterCoordinator(
                Config.NETWORK.CLUSTER.nodeId(),
                authService,
                clusterTransport,
                DataFolder.hidden(dataFolder, "cluster-outbox"),
                background.get(),
                logger.with("component", "cluster")
            );
        } catch (Exception error) {
            throw new IllegalStateException("Не удалось запустить синхронизацию pnAuth.", error);
        }
        resources.own(clusterCoordinator);
        return clusterCoordinator;
    }
}
