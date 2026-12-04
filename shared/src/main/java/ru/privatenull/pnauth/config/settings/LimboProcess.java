package ru.privatenull.pnauth.config.settings;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Настройки встроенных серверов, которые запускаются отдельным процессом Java (nanolimbo и paper).
 *
 * @param java     {@code automatic}, {@code current} или путь к исполняемому файлу java
 * @param memoryMb лимит памяти; 0 — по типу сервера
 */
public record LimboProcess(String version, String java, int memoryMb, List<String> jvmFlags,
                           boolean acceptEula, boolean weather) {
    private static final Set<String> PAPER_VERSIONS = Set.of("1.8.8", "1.12.2", "1.16.5", "latest");

    public LimboProcess {
        version = version == null || version.isBlank() ? "latest" : version.trim().toLowerCase(Locale.ROOT);
        java = java == null || java.isBlank() ? "automatic" : java.trim();
        jvmFlags = jvmFlags == null ? List.of() : jvmFlags.stream().filter(f -> f != null && !f.isBlank()).toList();
        if (!PAPER_VERSIONS.contains(version)) {
            throw new IllegalArgumentException("version: нужно 1.8.8, 1.12.2, 1.16.5 или latest, а не '" + version + "'");
        }
        if (memoryMb != 0 && memoryMb < 64) {
            throw new IllegalArgumentException("memory-mb: нужно 0 или не меньше 64, а не " + memoryMb);
        }
    }

    public static LimboProcess defaults() {
        return new LimboProcess("latest", "automatic", 0, List.of(), false, false);
    }
}
