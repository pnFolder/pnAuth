package ru.privatenull.pnauth.config.settings;

import java.time.Duration;

/**
 * Резервные копии базы.
 *
 * @param automatic делать копии сами по расписанию
 * @param interval  как часто
 * @param keep      сколько последних копий хранить
 * @param folder    папка относительно папки pnAuth
 */
public record BackupSettings(boolean automatic, Duration interval, int keep, String folder) {
    public BackupSettings {
        interval = interval == null || interval.toMinutes() < 10 ? Duration.ofHours(24) : interval;
        keep = Math.max(1, keep);
        folder = folder == null || folder.isBlank() ? "backups" : folder;
    }

    public static BackupSettings defaults() {
        return new BackupSettings(true, Duration.ofHours(24), 7, "backups");
    }
}
