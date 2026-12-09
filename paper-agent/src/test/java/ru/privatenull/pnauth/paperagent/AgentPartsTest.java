package ru.privatenull.pnauth.paperagent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class AgentPartsTest {
    @Test
    void readsTheMinecraftMinorVersionFromEveryBukkitVersionString() {
        assertEquals(8, ServerVersion.minor("1.8.8-R0.1-SNAPSHOT"));
        assertEquals(12, ServerVersion.minor("1.12.2-R0.1-SNAPSHOT"));
        assertEquals(16, ServerVersion.minor("1.16.5-R0.1-SNAPSHOT"));
        assertEquals(21, ServerVersion.minor("1.21.4-R0.1-SNAPSHOT"));
        assertEquals(0, ServerVersion.minor("мусор"));
    }

    @Test
    void readsTheFileThatPnAuthWrites() throws Exception {
        File file = File.createTempFile("lobby", ".yml");
        try {
            String text = String.join("\n",
                "# Создаётся pnAuth при каждом запуске",
                "owner-pid: 4242",
                "time: noon",
                "lock-time: false",
                "weather: true",
                "spawn:",
                "  x: 1.5",
                "  y: 70.0",
                "  z: -2.5",
                "  yaw: 90.0",
                "  pitch: 10.0",
                "schematic: '/srv/lobby/auth.schem'",
                "book:",
                "- Первая страница",
                "- ''",
                "- 'Вторая, с запятой'",
                "");
            Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));

            LobbyAgentConfig config = LobbyAgentConfig.load(file);
            assertEquals(4242L, config.ownerProcessPid());
            assertEquals("noon", config.time());
            assertFalse(config.lockTime());
            assertTrue(config.weather());
            assertEquals(1.5, config.spawnX());
            assertEquals(70.0, config.spawnY());
            assertEquals(-2.5, config.spawnZ());
            assertEquals(90.0f, config.spawnYaw());
            assertEquals(10.0f, config.spawnPitch());
            assertEquals("auth.schem", config.schematic().getFileName().toString());
            assertEquals(Arrays.asList("Первая страница", "Вторая, с запятой"), config.bookPages());
        } finally {
            file.delete();
        }
    }

    @Test
    void missingFileMeansTheDefaults() {
        LobbyAgentConfig config = LobbyAgentConfig.load(new File("no-such-lobby-config.yml"));
        assertEquals(-1L, config.ownerProcessPid());
        assertEquals("day", config.time());
        assertTrue(config.lockTime());
        assertFalse(config.weather());
        assertEquals(64.0, config.spawnY());
        assertNull(config.schematic());
        assertTrue(config.bookPages().isEmpty());
    }

    @Test
    void ownerWatchFiresOnceWhenTheOwnerIsGone() throws Exception {
        AtomicInteger alive = new AtomicInteger(2);
        CountDownLatch gone = new CountDownLatch(1);
        AtomicInteger fired = new AtomicInteger();
        OwnerWatch.start(() -> alive.getAndDecrement() > 0, 0, () -> {
            fired.incrementAndGet();
            gone.countDown();
        });
        assertTrue(gone.await(5, TimeUnit.SECONDS));
        Thread.sleep(100);
        assertEquals(1, fired.get());
    }

    @Test
    void aMadeUpProcessIsNotAlive() {
        assertFalse(OwnerWatch.alive(2_000_000_000L));
    }

    @Test
    void ownCurrentProcessIsAlive() {
        long pid = Long.parseLong(ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
        assertTrue(OwnerWatch.alive(pid));
    }

    @Test
    void rulesAreStrictByDefaultAndReadFromTheFile() {
        LobbyRules strict = LobbyAgentConfig.from(new org.bukkit.configuration.file.YamlConfiguration()).rules();
        assertFalse(strict.chat());
        assertFalse(strict.commandAllowed("/rules"));

        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.set("rules.chat", true);
        yaml.set("rules.commands", java.util.Arrays.asList("Rules"));
        LobbyRules open = LobbyAgentConfig.from(yaml).rules();
        assertTrue(open.chat());
        assertTrue(open.commandAllowed("/RULES now"));
        assertFalse(open.commandAllowed("/op me"));
    }
}
