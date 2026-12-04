package ru.privatenull.pnauth.hub.http;

import com.sun.net.httpserver.Headers;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class HubRequestAuthenticator {
    private static final Pattern NONCE_PATTERN = Pattern.compile("[A-Za-z0-9_-]{16,128}");

    private final Map<String, String> clients;
    private final int toleranceSeconds;
    private final Clock clock;
    private final ConcurrentHashMap<String, Long> nonces = new ConcurrentHashMap<>();

    public HubRequestAuthenticator(Map<String, String> clients, int toleranceSeconds) {
        this(clients, toleranceSeconds, Clock.systemUTC());
    }

    public HubRequestAuthenticator(Map<String, String> clients, int toleranceSeconds, Clock clock) {
        this.clients = clients;
        this.toleranceSeconds = toleranceSeconds;
        this.clock = clock;
    }

    public String authenticate(String method, String path, Headers headers, byte[] body) {
        String clientId = headers.getFirst("X-PnAuth-Client");
        if (clientId == null) {
            return null;
        }
        Long timestamp = parseLongOrNull(headers.getFirst("X-PnAuth-Timestamp"));
        if (timestamp == null) {
            return null;
        }
        String nonce = headers.getFirst("X-PnAuth-Nonce");
        if (nonce == null) {
            return null;
        }
        String signature = headers.getFirst("X-PnAuth-Signature");
        if (signature == null) {
            return null;
        }
        String secret = clients.get(clientId);
        if (secret == null) {
            return null;
        }
        if (!NONCE_PATTERN.matcher(nonce).matches()) {
            return null;
        }
        long now = clock.instant().getEpochSecond();
        if (Math.abs(now - timestamp) > toleranceSeconds) {
            return null;
        }
        cleanup(now);
        String digest = sha256Hex(body);
        String canonical = method + "\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + digest;
        String expected = hmac(secret, canonical);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        return nonces.putIfAbsent(clientId + ":" + nonce, timestamp + toleranceSeconds) == null ? clientId : null;
    }

    private void cleanup(long now) {
        if (nonces.size() > 10_000) {
            nonces.entrySet().removeIf(entry -> entry.getValue() < now);
        }
    }

    public static String hmac(String secret, String canonical) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("HmacSHA256 failed", exception);
        }
    }

    private static String sha256Hex(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static Long parseLongOrNull(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
