package ru.privatenull.pnauth.paperagent;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.Location;
import org.bukkit.World;

/** Вставка готовой схематики обычным WorldEdit API — та же библиотека, какую сервер-администраторы уже используют руками. */
final class SchematicPaste {
    private SchematicPaste() {
    }

    static void paste(World world, Location at, Path file) throws IOException {
        ClipboardFormat format = ClipboardFormats.findByFile(file.toFile());
        if (format == null) {
            throw new IOException("Неизвестный формат схематики: " + file);
        }
        try (InputStream in = Files.newInputStream(file); var reader = format.getReader(in)) {
            Clipboard clipboard = reader.read();
            BlockVector3 position = BlockVector3.at(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            try (EditSession session = WorldEdit.getInstance().newEditSession(BukkitAdapter.adapt(world))) {
                Operation operation = new ClipboardHolder(clipboard)
                    .createPaste(session)
                    .to(position)
                    .ignoreAirBlocks(true)
                    .build();
                Operations.complete(operation);
            }
        } catch (com.sk89q.worldedit.WorldEditException broken) {
            throw new IOException("Не удалось вставить схематику " + file, broken);
        }
    }
}
