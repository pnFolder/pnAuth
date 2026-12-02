package ru.privatenull.pnauth.config.yaml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigDocumentTest {
    @Test
    void opensAndSavesYamlDocument(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("config.yml");
        ConfigDocument document = ConfigDocument.open(file);
        document.node().node("answer").raw(42);
        document.save();

        ConfigDocument reloaded = ConfigDocument.open(file);
        assertEquals(42, reloaded.node().node("answer").getInt());
    }

    @Test
    void atomicallyReplacesAndBacksUpDocuments(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("config.yml");
        ConfigDocument document = ConfigDocument.open(file);
        document.node().node("schema").raw(2);
        document.saveAtomically();

        Path backup = document.backup();
        document.node().node("schema").raw(3);
        document.saveAtomically();

        assertEquals(3, ConfigDocument.open(file).node().node("schema").getInt());
        assertEquals(2, ConfigDocument.open(backup).node().node("schema").getInt());
        assertTrue(backup.getFileName().toString().endsWith(".bak"));
    }
}
