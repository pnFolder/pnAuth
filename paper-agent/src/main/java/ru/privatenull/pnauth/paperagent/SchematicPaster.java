package ru.privatenull.pnauth.paperagent;

import java.io.IOException;
import java.nio.file.Path;
import org.bukkit.World;

/**
 * Вставка схематики. Реализация лежит отдельно ({@code SchematicPasteImpl}) и собрана под WorldEdit 7 и новый
 * Bukkit API, поэтому грузится по имени и только когда схематика нужна и сервер её умеет.
 */
interface SchematicPaster {
    /** Кладёт схематику так, чтобы её минимальный угол оказался в точке 0 0 0 мира. */
    void paste(World world, Path file) throws IOException;

    /** Реализация, или {@code null}, если её не удалось загрузить (старый сервер, нет WorldEdit). */
    static SchematicPaster load() {
        try {
            return (SchematicPaster) Class.forName("ru.privatenull.pnauth.paperagent.SchematicPasteImpl")
                .getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }
}
