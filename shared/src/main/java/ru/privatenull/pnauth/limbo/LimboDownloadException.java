package ru.privatenull.pnauth.limbo;

import java.io.IOException;
import java.nio.file.Path;

/** Файл виртуального лобби не скачался: известно, откуда его взять и куда положить вручную. */
public final class LimboDownloadException extends IOException {
    private final String url;
    private final Path target;

    public LimboDownloadException(String url, Path target, Throwable cause) {
        super("Не удалось скачать " + url + ": " + cause.getMessage(), cause);
        this.url = url;
        this.target = target;
    }

    public String url() {
        return url;
    }

    public Path target() {
        return target;
    }
}
