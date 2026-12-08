package ru.privatenull.pnauth.paperagent;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.World;

/**
 * Вставка готовой схематики обычным WorldEdit API. Этот класс грузится только на Minecraft 1.13+ и только если
 * WorldEdit стоит: на старых версиях API WorldEdit другой, и класс туда не доходит (см. {@link LobbyListener}).
 */
public final class SchematicPasteImpl implements SchematicPaster {
    public SchematicPasteImpl() {
    }

    @Override
    public void paste(World world, Path file) throws IOException {
        ClipboardFormat format = ClipboardFormats.findByFile(file.toFile());
        if (format == null) {
            throw new IOException("Неизвестный формат схематики: " + file);
        }
        try (InputStream in = Files.newInputStream(file); ClipboardReader reader = format.getReader(in)) {
            Clipboard clipboard = reader.read();
            // Вставка ставит в точку «опорную» клетку схематики; сдвигаем так, чтобы в 0 0 0 оказался минимальный угол.
            BlockVector3 position = clipboard.getOrigin().subtract(clipboard.getMinimumPoint());
            try (EditSession session = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(world))) {
                Operation operation = new ClipboardHolder(clipboard)
                    .createPaste(session)
                    .to(position)
                    .ignoreAirBlocks(true)
                    .build();
                Operations.complete(operation);
            }
        } catch (WorldEditException broken) {
            throw new IOException("Не удалось вставить схематику " + file, broken);
        }
    }
}
