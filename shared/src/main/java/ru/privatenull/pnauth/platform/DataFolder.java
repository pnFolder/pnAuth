package ru.privatenull.pnauth.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Служебные папки pnAuth лежат в {@code .data/}, чтобы в папке плагина были видны только настройки. */
public final class DataFolder {
    private DataFolder() {
    }

    /** Путь {@code .data/<name>}; папка со старого места переносится туда один раз. */
    public static Path hidden(Path root, String name) {
        Path old = root.resolve(name);
        Path target = root.resolve(".data").resolve(name);
        if (Files.isDirectory(old) && Files.notExists(target)) {
            try {
                Files.createDirectories(target.getParent());
                Files.move(old, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException busy) {
                return old; // занято другим процессом: работаем по старому пути, перенесём в следующий раз
            }
        }
        return target;
    }
}
