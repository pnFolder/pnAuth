package ru.privatenull.pnauth.limbo.paper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BungeeGuardInstallerTest {
    @Test
    void configHoldsTheTokensAsAYamlList() {
        String text = BungeeGuardInstaller.config(List.of("first-token", "second: token"));
        Map<?, ?> parsed = new Yaml().load(text);
        assertEquals(List.of("first-token", "second: token"), parsed.get("allowed-tokens"));
        assertTrue(parsed.containsKey("no-data-kick-message"));
        assertTrue(parsed.containsKey("invalid-token-kick-message"));
    }

    @Test
    void pinnedDownloadIsHttpsWithASha256() {
        assertTrue(BungeeGuardInstaller.URL.startsWith("https://"));
        assertTrue(BungeeGuardInstaller.SHA256.matches("[0-9a-f]{64}"));
    }

    @Test
    void leftoverPluginIsRemovedWhenTheModeIsNotBungeeGuard(@TempDir Path plugins) throws IOException {
        Files.writeString(plugins.resolve(BungeeGuardInstaller.FILE), "old");
        BungeeGuardInstaller.apply(plugins, false, List.of());
        assertFalse(Files.exists(plugins.resolve(BungeeGuardInstaller.FILE)));
        BungeeGuardInstaller.apply(plugins, false, List.of());
    }
}
