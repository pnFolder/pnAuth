package ru.privatenull.pnauth.limbo.picolimbo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PicoLimboConfigStoreTest {
    @Test
    void disablesForwardingForEmbeddedLoopbackServer(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("config.toml");
        Files.writeString(
                config,
                """
                bind = "127.0.0.1:25566"

                [forwarding]
                method = "LEGACY"
                secret = "old-secret"

                [world]
                dimension = "overworld"
                """.stripTrailing()
        );

        PicoLimboConfigStore store = new PicoLimboConfigStore();
        store.prepareEmbedded(config);
        PicoLimboConfig parsed = store.load(config);

        assertEquals("NONE", parsed.forwarding.method);
        assertEquals("", parsed.forwarding.secret);
        String migrated = Files.readString(config);
        assertTrue(migrated.contains("[world]"));
        assertTrue(migrated.contains("forwarding.method = 'NONE'"));
        store.prepareEmbedded(config);
        assertEquals(migrated, Files.readString(config));
    }

    @Test
    void removesConflictingDottedAndTableForwarding(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("config.toml");
        Files.writeString(
                config,
                """
                bind = '127.0.0.1:25566'
                forwarding.method = 'LEGACY'
                forwarding.secret = ''

                [forwarding]
                method = "NONE"
                secret = ""
                """.stripTrailing()
        );

        PicoLimboConfigStore store = new PicoLimboConfigStore();
        store.prepareEmbedded(config);

        PicoLimboConfig parsed = store.load(config);
        assertEquals("NONE", parsed.forwarding.method);
        assertEquals(1, Files.readString(config).split("forwarding.method", -1).length - 1);
    }

    @Test
    void createsAndSynchronizesEmbeddedEndpoint(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("config.toml");
        PicoLimboConfigStore store = new PicoLimboConfigStore();

        store.prepareEmbedded(config, "127.0.0.1", 25577);
        PicoLimboConfig created = store.load(config);
        assertEquals("127.0.0.1", created.endpoint().host());
        assertEquals(25577, created.endpoint().port());
        assertEquals("NONE", created.forwarding.method);

        Files.writeString(config, Files.readString(config) + "\n[world]\ndimension = \"overworld\"\n");
        store.prepareEmbedded(config, "127.0.0.1", 25578);
        PicoLimboConfig updated = store.load(config);
        assertEquals(25578, updated.endpoint().port());
        assertTrue(Files.readString(config).contains("[world]"));
    }

    @Test
    void disablesPicoLimboDefaultOverlaysWhenNotCustomized(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("pico_limbo.toml");
        PicoLimboConfigStore store = new PicoLimboConfigStore();

        store.prepareEmbedded(config, "127.0.0.1", 25566);
        PicoLimboConfig loaded = store.load(config);
        String text = Files.readString(config);

        assertEquals("", loaded.welcomeMessage);
        assertEquals("", loaded.actionBar);
        assertEquals(false, loaded.bossBar.enabled);
        assertEquals(false, loaded.title.enabled);
        assertTrue(text.contains("boss_bar.enabled = false"));
        assertTrue(text.contains("title.enabled = false"));
        assertTrue(text.contains("welcome_message = ''"));
        assertTrue(text.contains("action_bar = ''"));

        store.prepareEmbedded(config, "127.0.0.1", 25566);
        assertEquals(text, Files.readString(config));
    }

    @Test
    void preservesExplicitCustomBossBarInPicoLimboConfig(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("pico_limbo.toml");
        Files.writeString(
            config,
            """
            bind = "127.0.0.1:25566"

            [boss_bar]
            enabled = true
            title = "Custom"
            """.stripTrailing()
        );

        PicoLimboConfigStore store = new PicoLimboConfigStore();
        store.prepareEmbedded(config, "127.0.0.1", 25566);
        PicoLimboConfig loaded = store.load(config);
        String text = Files.readString(config);

        assertTrue(loaded.bossBar.enabled);
        assertEquals("Custom", loaded.bossBar.title);
        assertTrue(text.indexOf("forwarding.method = 'NONE'") < text.indexOf("[boss_bar]"));
    }
}
