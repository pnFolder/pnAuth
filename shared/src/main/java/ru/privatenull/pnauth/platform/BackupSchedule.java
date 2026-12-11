package ru.privatenull.pnauth.platform;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.config.Config;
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
        ScheduledExecutorService executor,
        PnLogger logger
    ) {
        if (!Config.DATABASE.BACKUP.ENABLED) {
            return null;
        }
        long interval = Config.DATABASE.BACKUP.interval().toMillis();
        int keep = Config.DATABASE.BACKUP.keep();
        CompletableFuture<ScheduledFuture<?>> task = new CompletableFuture<>();
        // Ждать список здесь нельзя: на Paper задачи начинаются только после первого тика, а это главный поток.
        backups.list().whenComplete((existing, failure) -> {
            long delay = 60_000L;
            if (failure == null) {
                long age = existing.isEmpty() ? Long.MAX_VALUE
                    : System.currentTimeMillis() - existing.get(0).createdAt().toEpochMilli();
                delay = Math.max(60_000L, interval - age);
            }
            synchronized (task) {
                if (task.isCancelled() || executor.isShutdown()) {
                    return;
                }
                task.complete(executor.scheduleAtFixedRate(() -> backups.create()
                    .thenCompose(backup -> backups.prune(keep).thenApply(removed -> backup))
                    .whenComplete((backup, error) -> {
                        if (error != null) {
                            logger.warning("Автокопия базы не удалась: " + error.getMessage());
                        } else {
                            logger.info("Автокопия базы: " + backup.name() + " (" + backup.accounts() + " акк.)");
                        }
                    }), delay, interval, TimeUnit.MILLISECONDS));
            }
        });
        return () -> {
            synchronized (task) {
                if (!task.cancel(false)) {
                    task.join().cancel(false);
                }
            }
        };
    }
}
