package ru.privatenull.pnauth.limbo;


import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.platform.DataFolder;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;

/** {@code instance} — имя дополнительного сервера; пусто у основного. Нужно, чтобы у каждого была своя папка. */
public record LimboServerContext(Path dataDirectory, LimboFile settings, ExecutorService executor, String instance) {
    public LimboServerContext(Path dataDirectory, LimboFile settings, ExecutorService executor) {
        this(dataDirectory, settings, executor, "");
    }

    public LimboServerContext(Path dataDirectory, LimboFile settings) {
        this(dataDirectory, settings, null, "");
    }

    /** Папка файлов Limbo: {@code .data/limbo} у основного, {@code .data/limbo/extra/<имя>} у дополнительного. */
    public Path limboFolder() {
        Path folder = DataFolder.hidden(dataDirectory.toAbsolutePath(), "limbo");
        return instance == null || instance.isEmpty() ? folder : folder.resolve("extra").resolve(instance);
    }
}
