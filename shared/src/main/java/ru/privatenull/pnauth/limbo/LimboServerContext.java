package ru.privatenull.pnauth.limbo;


import ru.privatenull.pnauth.config.files.LimboFile;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;

public record LimboServerContext(Path dataDirectory, LimboFile settings, ExecutorService executor) {
    public LimboServerContext(Path dataDirectory, LimboFile settings) {
        this(dataDirectory, settings, null);
    }
}
