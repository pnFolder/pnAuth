package ru.privatenull.pnauth.platform;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.storage.AuthBackupService;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class BackupScheduleTest {
    /** На Paper задачи не начинаются до первого тика: запуск расписания не должен их ждать. */
    @Test
    void startDoesNotWaitForTasksThatHaveNotRunYet() throws Exception {
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        try {
            AuthBackupService backups = new AuthBackupService(null, Path.of("build", "no-backups"), null, task -> {
            });
            assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
                AutoCloseable schedule = BackupSchedule.start(backups, executor, null);
                assertNotNull(schedule);
                schedule.close();
            });
        } finally {
            executor.shutdownNow();
        }
    }
}
