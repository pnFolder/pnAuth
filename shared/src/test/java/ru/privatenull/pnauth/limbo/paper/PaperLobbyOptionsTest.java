package ru.privatenull.pnauth.limbo.paper;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.LimboFile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperLobbyOptionsTest {
    @Test
    void schematicsNeedMinecraft113OrNewer() {
        assertFalse(PaperLimboProvider.supportsSchematics("1.8.8"));
        assertFalse(PaperLimboProvider.supportsSchematics("1.12.2"));
        assertTrue(PaperLimboProvider.supportsSchematics("1.16.5"));
        assertTrue(PaperLimboProvider.supportsSchematics("1.21.4"));
        assertFalse(PaperLimboProvider.supportsSchematics("latest"));
    }

    @Test
    void bookTravelsAsBase64PagesTheAgentCanDecode() {
        String encoded = PaperLimboProvider.encodeBook(List.of("Страница один", "Две, запятые"));
        String[] parts = encoded.split(",");
        assertEquals(2, parts.length);
        assertEquals("Страница один", new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8));
    }

    @Test
    void emptyBookPagesAreDropped() {
        LimboFile.World world = new LimboFile().WORLD;
        world.BOOK = java.util.Arrays.asList("первая", " ", null, "вторая");
        assertEquals(List.of("первая", "вторая"), world.book());
    }
}
