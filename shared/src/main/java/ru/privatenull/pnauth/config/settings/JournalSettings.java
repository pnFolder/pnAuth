package ru.privatenull.pnauth.config.settings;

/**
 * Журналы действий игроков в файлах {@code logs/*.log}.
 *
 * @param folder        папка относительно папки pnAuth
 * @param rotateBytes   с какого размера файл сжимается в .gz и начинается новый
 * @param registrations регистрации
 * @param logins        входы
 * @param passwords     смены пароля
 */
public record JournalSettings(String folder, long rotateBytes, Part registrations, Part logins, Part passwords) {
    /** Куда писать одну часть журнала. */
    public record Part(boolean file, boolean console) {
        public static final Part OFF = new Part(false, false);

        public boolean any() {
            return file || console;
        }
    }

    public static final JournalSettings OFF = new JournalSettings("logs", 50L << 20, Part.OFF, Part.OFF, Part.OFF);

    public JournalSettings {
        folder = folder == null || folder.isBlank() ? "logs" : folder.trim();
        rotateBytes = Math.max(1L << 20, rotateBytes);
        registrations = registrations != null ? registrations : Part.OFF;
        logins = logins != null ? logins : Part.OFF;
        passwords = passwords != null ? passwords : Part.OFF;
    }
}
