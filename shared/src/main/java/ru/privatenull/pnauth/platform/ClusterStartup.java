package ru.privatenull.pnauth.platform;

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
        if (config.cluster().mode() == ClusterMode.HUB) {
            hubClient = resources.own(new HubApiClient(config.cluster().hub(), background.get()));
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
            ClusterTransport clusterTransport = switch (config.cluster().mode()) {
                case STANDALONE -> NoopClusterTransport.INSTANCE;
                case SHARED_DATABASE -> new DatabaseClusterTransport(
                    config.storage().url(),
                    config.storage().username(),
                    config.storage().password(),
                    config.cluster().nodeId(),
                    Duration.ofMillis(500),
                    background.get(),
                    logger.with("component", "cluster")
                );
                case REDIS -> new RedisClusterTransport(
                    config.cluster().redis().uri(),
                    config.cluster().redis().stream(),
                    config.cluster().nodeId(),
                    background.get(),
                    logger.with("component", "cluster")
                );
                case HUB -> new HubClusterTransport(
                    Objects.requireNonNull(hubClient),
                    config.cluster().nodeId(),
                    background.get(),
                    logger.with("component", "cluster")
                );
            };
            clusterCoordinator = new AuthClusterCoordinator(
                config.cluster().nodeId(),
                authService,
                clusterTransport,
                dataFolder.resolve("cluster-outbox"),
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
