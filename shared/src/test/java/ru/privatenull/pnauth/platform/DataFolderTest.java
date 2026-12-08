package ru.privatenull.pnauth.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataFolderTest {
    @Test
    void servicePathsLiveUnderDotData(@TempDir Path root) {
        assertEquals(root.resolve(".data").resolve("limbo"), DataFolder.hidden(root, "limbo"));
    }

    @Test
    void oldFolderIsMovedOnceWithItsFiles(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("limbo"));
        Files.writeString(root.resolve("limbo/pico_limbo.toml"), "x");

        Path moved = DataFolder.hidden(root, "limbo");
        assertTrue(Files.isRegularFile(moved.resolve("pico_limbo.toml")));
        assertFalse(Files.exists(root.resolve("limbo")), "в папке плагина остаются только настройки");
        assertEquals(moved, DataFolder.hidden(root, "limbo"), "второй раз ничего не двигает");
    }

    @Test
    void doesNotOverwriteAnExistingNewFolder(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve(".data/limbo"));
        Files.createDirectories(root.resolve("limbo"));
        Files.writeString(root.resolve("limbo/old.txt"), "old");

        Path folder = DataFolder.hidden(root, "limbo");
        assertFalse(Files.exists(folder.resolve("old.txt")));
        assertTrue(Files.exists(root.resolve("limbo/old.txt")), "старое не пропадает");
    }
}
