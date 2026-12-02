package ru.privatenull.pnauth.limbo;

import ru.privatenull.pnauth.config.settings.LimboSettings;

import java.nio.file.Path;
import java.util.concurrent.ExecutorService;

public record LimboServerContext(Path dataDirectory, LimboSettings settings, ExecutorService executor) {
    public LimboServerContext(Path dataDirectory, LimboSettings settings) {
        this(dataDirectory, settings, null);
    }
}
