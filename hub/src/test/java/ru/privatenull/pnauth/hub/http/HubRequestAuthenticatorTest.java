package ru.privatenull.pnauth.hub.http;

import com.sun.net.httpserver.Headers;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HubRequestAuthenticatorTest {
    private final Instant now = Instant.parse("2026-08-21T20:00:00Z");
    private final String secret = "a".repeat(32);
    private final HubRequestAuthenticator authenticator = new HubRequestAuthenticator(
            Map.of("proxy-1", secret),
            30,
            Clock.fixed(now, ZoneOffset.UTC)
    );

    @Test
    void acceptsValidRequestOnceAndRejectsReplay() throws NoSuchAlgorithmException {
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        Headers headers = signed(body, "unique-nonce-1234");
        assertEquals("proxy-1", authenticator.authenticate("POST", "/api/v1/auth/verify", headers, body));
        assertNull(authenticator.authenticate("POST", "/api/v1/auth/verify", headers, body));
    }

    @Test
    void rejectsChangedBody() throws NoSuchAlgorithmException {
        Headers headers = signed("{}".getBytes(StandardCharsets.UTF_8), "unique-nonce-5678");
        assertNull(authenticator.authenticate("POST", "/api/v1/auth/verify", headers, "{x}".getBytes(StandardCharsets.UTF_8)));
    }

    private Headers signed(byte[] body, String nonce) throws NoSuchAlgorithmException {
        String timestamp = Long.toString(now.getEpochSecond());
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        String canonical = "POST\n/api/v1/auth/verify\n" + timestamp + "\n" + nonce + "\n" + digest;
        Headers headers = new Headers();
        headers.set("X-PnAuth-Client", "proxy-1");
        headers.set("X-PnAuth-Timestamp", timestamp);
        headers.set("X-PnAuth-Nonce", nonce);
        headers.set("X-PnAuth-Signature", HubRequestAuthenticator.hmac(secret, canonical));
        return headers;
    }
}
