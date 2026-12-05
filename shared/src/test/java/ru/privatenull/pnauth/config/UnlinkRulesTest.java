package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.files.MessengersFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlinkRulesTest extends ConfigTestSupport {
    @Test
    void eachMessengerHasItsOwnPlaces(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("messengers"));
        Files.writeString(dir.resolve("messengers/common.yml"),
            "link:\n  unlink:\n    vk: [game]\n    discord: []\n  unlink-permission: 'pnauth.unlink.{service}'\n");
        MessengersFile.Link links = configuration(dir.resolve("config.yml")).load().files().messengers.LINK;
        assertTrue(links.unlinkInGame("telegram") && links.unlinkInBot("telegram"));
        assertTrue(links.unlinkInGame("vk"));
        assertFalse(links.unlinkInBot("vk"));
        assertFalse(links.unlinkInGame("discord") || links.unlinkInBot("discord"));
        assertEquals("pnauth.unlink.vk", links.unlinkPermission("vk"));
    }
}
