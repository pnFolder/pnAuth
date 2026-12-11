package ru.privatenull.pnauth.limbo.picolimbo;

import ru.privatenull.pnauth.libs.Libraries;
import ru.privatenull.pnauth.platform.DataFolder;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class PicoLimboProvider implements LimboServerProvider {
    @Override
    public String id() {
        return "pico";
    }

    @Override
    public LimboServer create(LimboServerContext context) {
        // JNA нужен классам PicoLimbo уже при создании: качаем до них.
        Libraries.ensure(Libraries.Lib.JNA);
        try {
            PicoLimboConfigStore store = new PicoLimboConfigStore();
            Path limboFolder = DataFolder.hidden(context.dataDirectory(), "limbo");
            Files.createDirectories(limboFolder);
            Path configFile = limboFolder.resolve("pico_limbo.toml");
            PicoLimboConfig config = Files.exists(configFile) ? store.load(configFile) : new PicoLimboConfig();
            return new PicoLimboServer(limboFolder, limboFolder, context.dataDirectory(), context.settings(), config,
                // Свой поток: задачи модуля на Paper не начинаются, пока сервер не запустился, а ждём мы при запуске.
                null);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
