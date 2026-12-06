package ru.privatenull.pnauth.config;

import ru.privatenull.pnauth.config.files.MessengersFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlinkRulesTest extends ConfigTestSupport {
    @Test
    void eachMessengerHasItsOwnPlaces(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("messengers"));
        Files.writeString(dir.resolve("messengers/common.yml"),
            "link:\n  unlink:\n    vk: [game]\n    discord: []\n  unlink-access: PERMISSION\n");
        MessengersFile.Link links = configuration(dir.resolve("config.yml")).load().files().messengers.LINK;
        assertTrue(links.unlinkInGame("telegram") && links.unlinkInBot("telegram"));
        assertTrue(links.unlinkInGame("vk"));
        assertFalse(links.unlinkInBot("vk"));
        assertFalse(links.unlinkInGame("discord") || links.unlinkInBot("discord"));
        assertEquals("pnauth.unlink.vk", MessengersFile.Link.unlinkNode("vk"));
        assertEquals(org.pnfolder.pnlibrary.api.audience.Access.PERMISSION, links.unlinkAccess());
    }

    @Test
    void accessUnderstandsAllThreeValuesAndSurvivesATypo(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("messengers"));
        for (String value : new String[] {"FALSE", "true", "Permission", "BANANA"}) {
            Files.writeString(dir.resolve("messengers/common.yml"), "link:\n  unlink-access: " + value + "\n");
            MessengersFile.Link links;
            try {
                links = configuration(dir.resolve("config.yml")).load().files().messengers.LINK;
            } catch (java.io.IOException error) {
                assertEquals("BANANA", value, "только опечатка может не загрузиться: " + error);
                assertTrue(error.getMessage().contains("link.unlink-access") && error.getMessage().contains("FALSE, TRUE, PERMISSION"), error.getMessage());
                return;
            }
            assertNotNull(links.unlinkAccess(), value);
        }
    }

    @Test
    void accessIsWrittenWithoutQuotes(@TempDir Path dir) throws Exception {
        configuration(dir.resolve("config.yml")).load();
        String text = Files.readString(dir.resolve("messengers/common.yml"));
        assertTrue(text.contains("unlink-access: TRUE"), text);
        assertTrue(text.contains("bypass-access: PERMISSION"), text);
        assertFalse(text.contains("'TRUE'") || text.contains("\"TRUE\""), text);
        assertEquals(org.pnfolder.pnlibrary.api.audience.Access.TRUE,
            configuration(dir.resolve("config.yml")).load().files().messengers.LINK.unlinkAccess());
    }
}
