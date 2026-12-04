package ru.privatenull.pnauth.platform;

import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.config.settings.BackupSettings;
import ru.privatenull.pnauth.storage.AuthBackupService;

/** Копии базы по расписанию: на прокси и в Hub. */
public final class BackupSchedule {
    private BackupSchedule() {
    }

    /**
     * Автокопии базы: первая — когда с прошлой копии прошёл интервал (но не раньше чем через минуту после
     * запуска), дальше раз в интервал. После каждой копии лишние старые удаляются.
     */
    public static AutoCloseable start(
        AuthBackupService backups,
        BackupSettings settings,
        ScheduledExecutorService executor,
        PnLogger logger
    ) {
        if (!settings.automatic()) {
            return null;
        }
        long interval = settings.interval().toMillis();
        long delay = interval;
        try {
            List<AuthBackupService.Backup> existing = backups.list().join();
            long age = existing.isEmpty() ? Long.MAX_VALUE
                : System.currentTimeMillis() - existing.get(0).createdAt().toEpochMilli();
            delay = Math.max(60_000L, interval - age);
        } catch (RuntimeException failure) {
            delay = 60_000L;
        }
        ScheduledFuture<?> task = executor.scheduleAtFixedRate(() -> backups.create()
            .thenCompose(backup -> backups.prune(settings.keep()).thenApply(removed -> backup))
            .whenComplete((backup, error) -> {
                if (error != null) {
                    logger.warning("Автокопия базы не удалась: " + error.getMessage());
                } else {
                    logger.info("Автокопия базы: " + backup.name() + " (" + backup.accounts() + " акк.)");
                }
            }), delay, interval, TimeUnit.MILLISECONDS);
        return () -> task.cancel(false);
    }
}
