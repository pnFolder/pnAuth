package ru.privatenull.pnauth.dependency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PacketEventsBootstrapTest {
    @TempDir
    Path root;

    @Test
    void usesInstalledPluginUnderAnyNameAndRemovesOldFile() throws Exception {
        Path data = Files.createDirectories(root.resolve("pnauth"));
        Path old = Files.writeString(data.resolve("dependencies.yml"), "auto-install: true");
        jar("custom.jar", "velocity-plugin.json", "{\"id\": \"packetevents\", \"version\": \"2.12.1\"}");

        var result = PacketEventsBootstrap.ensure(PacketEventsBootstrap.Platform.VELOCITY, data, root, line -> { });

        assertEquals(PacketEventsBootstrap.Result.AVAILABLE, result);
        assertFalse(Files.exists(old));
    }

    @Test
    void readsPluginYmlAndIgnoresOtherPlugins() throws IOException {
        jar("other.jar", "plugin.yml", "name: Other\nversion: 9.0\ndepend: [packetevents]\n");
        jar("pe.jar", "plugin.yml", "name: packetevents\nversion: '2.13.1-SNAPSHOT'\n");

        assertEquals("2.13.1", PacketEventsBootstrap.installedVersion(root, PacketEventsBootstrap.Platform.PAPER));
    }

    @Test
    void comparesVersionsByNumbers() {
        assertTrue(PacketEventsBootstrap.older("2.9.0", "2.13.0"));
        assertFalse(PacketEventsBootstrap.older("2.13", "2.13.0"));
    }

    private void jar(String name, String entry, String content) throws IOException {
        try (var zip = new ZipOutputStream(Files.newOutputStream(root.resolve(name)))) {
            zip.putNextEntry(new ZipEntry(entry));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}
