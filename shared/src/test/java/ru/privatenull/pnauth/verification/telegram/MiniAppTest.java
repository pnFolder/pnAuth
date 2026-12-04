package ru.privatenull.pnauth.verification.telegram;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.verification.bot.BotAdmins;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiniAppTest {
    private static String signed(String token, long when) throws Exception {
        String user = "{\"id\":4242}";
        String check = "auth_date=" + when + "\nuser=" + user;
        byte[] hash = MiniApp.hmac(MiniApp.hmac("WebAppData".getBytes(StandardCharsets.UTF_8), token), check);
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) {
            hex.append(String.format("%02x", b));
        }
        return "auth_date=" + when + "&user=" + URLEncoder.encode(user, StandardCharsets.UTF_8) + "&hash=" + hex;
    }

    @Test
    void trustsOnlyTelegramSignature() throws Exception {
        Instant now = Instant.now();
        String data = signed("secret", now.getEpochSecond());
        assertEquals("4242", MiniApp.user(data, "secret", now));
        assertNull(MiniApp.user(data, "other", now));
        assertNull(MiniApp.user(data.replace("4242", "1"), "secret", now));
        assertNull(MiniApp.user(data, "secret", now.plusSeconds(7200)));
        assertNull(MiniApp.user("", "secret", now));
    }

    @Test
    void widgetFitsTelegramLimits() throws Exception {
        byte[] html = MiniAppTest.class.getResourceAsStream("/pnauth-widget.html").readAllBytes();
        java.util.zip.Deflater deflater = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION);
        deflater.setInput(html);
        deflater.finish();
        int packed = deflater.deflate(new byte[65536]);
        assertTrue(html.length <= 32768 && packed <= 4096, html.length + " / " + packed);
    }

    @Test
    void rolesManageOnlyLowerOnes() {
        assertTrue(BotAdmins.Role.OWNER.manages(BotAdmins.Role.SUPER));
        assertTrue(BotAdmins.Role.SUPER.manages(BotAdmins.Role.ADMIN));
        assertTrue(!BotAdmins.Role.SUPER.manages(BotAdmins.Role.SUPER));
        assertTrue(!BotAdmins.Role.ADMIN.manages(BotAdmins.Role.ADMIN));
        BotAdmins admins = new BotAdmins(new BotAdmins.Config(List.of("1"), List.of(), List.of("2")), null);
        assertEquals(BotAdmins.Role.OWNER, admins.role("1").join());
        assertEquals(BotAdmins.Role.ADMIN, admins.role("2").join());
        assertEquals(BotAdmins.Role.NONE, admins.role("3").join());
    }
}
