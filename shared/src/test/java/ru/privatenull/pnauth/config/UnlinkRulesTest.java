package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.config.settings.LinkSettings;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlinkRulesTest extends ConfigTestSupport {
    @Test
    void eachMessengerHasItsOwnPlaces(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("messengers.yml"),
            "link:\n  unlink:\n    vk: [game]\n    discord: []\n  unlink-permission: 'pnauth.unlink.{service}'\n");
        LinkSettings links = configuration(dir.resolve("config.yml")).load().links();
        assertTrue(links.unlinkInGame("telegram") && links.unlinkInBot("telegram"));
        assertTrue(links.unlinkInGame("vk"));
        assertFalse(links.unlinkInBot("vk"));
        assertFalse(links.unlinkInGame("discord") || links.unlinkInBot("discord"));
        assertEquals("pnauth.unlink.vk", links.unlinkPermission("vk"));
    }
}
