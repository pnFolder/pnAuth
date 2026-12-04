package ru.privatenull.pnauth.verification;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.verification.bot.Banners;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BannersTest {
    @Test
    void ownFileWinsAndOffHidesTheBanner(@TempDir Path dir) throws Exception {
        Path folder = dir.resolve("banners");
        Banners banners = new Banners(folder, true, List.of("admin.png", "typo"));
        assertEquals(List.of("typo"), banners.prepare());
        for (Banners.Banner banner : Banners.Banner.values()) {
            assertTrue(Files.exists(folder.resolve(banner.file() + ".jpg")), "built-in " + banner.file());
        }
        assertTrue(banners.find(Banners.Banner.ADMIN).isEmpty());

        Files.write(folder.resolve("login.png"), new byte[] {1, 2, 3});
        assertArrayEquals(new byte[] {1, 2, 3}, banners.find(Banners.Banner.LOGIN).orElseThrow().bytes());
        Files.delete(folder.resolve("welcome.jpg"));
        assertTrue(banners.find(Banners.Banner.WELCOME).isPresent(), "falls back to the built-in one");
        assertTrue(new Banners(folder, false, List.of()).find(Banners.Banner.LOGIN).isEmpty());
        assertTrue(Banners.NONE.find(Banners.Banner.LOGIN).isEmpty());
    }
}
