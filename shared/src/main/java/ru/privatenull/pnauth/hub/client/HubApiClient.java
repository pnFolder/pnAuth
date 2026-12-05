package ru.privatenull.pnauth.hub.client;

import ru.privatenull.pnauth.config.files.NetworkFile;
import ru.privatenull.pnauth.hub.client.wire.HubAddonAckResult;
import ru.privatenull.pnauth.hub.client.wire.HubAddonDeleteResult;
import ru.privatenull.pnauth.hub.client.wire.HubAddonEntriesResult;
import ru.privatenull.pnauth.hub.client.wire.HubAddonValueResult;
import ru.privatenull.pnauth.hub.client.wire.HubEventBatch;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;
import ru.privatenull.pnauth.hub.client.wire.HubAdmissionResult;
import ru.privatenull.pnauth.hub.client.wire.HubCredentialResult;
import ru.privatenull.pnauth.hub.client.wire.HubEventAck;
import ru.privatenull.pnauth.hub.client.wire.HubPremiumResult;
import ru.privatenull.pnauth.hub.client.wire.HubTotpResult;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.config.settings.HttpSettings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import ru.privatenull.pnauth.hub.client.wire.HubAccounts;
import ru.privatenull.pnauth.hub.client.wire.HubConfigBundle;

/** Подписанный HTTPS-клиент Hub. Credential-ответы принципиально не содержат password hash. */
public class HubApiClient implements AutoCloseable {
    private final NetworkFile.HubAddress settings;
    private final Executor background;
    private final ObjectMapper json = new ObjectMapper();
    private final SecureRandom random = new SecureRandom();
    private final Set<CompletableFuture<?>> requests = ConcurrentHashMap.newKeySet();
    private final HttpClient client;

    public HubApiClient(NetworkFile.HubAddress settings) {
        this(settings, null);
    }

    public HubApiClient(NetworkFile.HubAddress settings, Executor background) {
        this.settings = settings;
        this.background = background;
        HttpSettings http = HttpSettings.active();
        long timeoutMillis = http.proxyFor(HttpSettings.HUB).isPresent()
            ? Math.max(settings.connectTimeoutMillis(), http.connectTimeout().toMillis())
            : settings.connectTimeoutMillis();
        this.client = http.client(HttpSettings.HUB, background)
            .connectTimeout(Duration.ofMillis(timeoutMillis))
            .build();
    }

    public CompletableFuture<HubCredentialResult> lookup(UUID uniqueId, String username) {
        return post("/api/v1/auth/lookup", Map.of("uniqueId", uniqueId.toString(), "username", username));
    }

    public CompletableFuture<HubCredentialResult> register(UUID uniqueId, String username, String password, String ip) {
        return post(
                "/api/v1/auth/register",
                Map.of(
                        "uniqueId", uniqueId.toString(),
                        "username", username,
                        "password", password,
                        "ip", ip != null ? ip : ""
                )
        );
    }

    public CompletableFuture<HubCredentialResult> verify(UUID uniqueId, String username, String password, String ip) {
        return post(
                "/api/v1/auth/verify",
                Map.of(
                        "uniqueId", uniqueId.toString(),
                        "username", username,
                        "password", password,
                        "ip", ip != null ? ip : ""
                )
        );
    }

    public CompletableFuture<HubCredentialResult> changePassword(UUID uniqueId, String current, String replacement) {
        return post(
                "/api/v1/auth/change-password",
                Map.of(
                        "uniqueId", uniqueId.toString(),
                        "currentPassword", current,
                        "newPassword", replacement
                )
        );
    }

    public CompletableFuture<HubTotpResult> beginTotp(UUID uniqueId, String password, String issuer) {
        return post(
                "/api/v1/totp/begin",
                Map.of(
                        "uniqueId", uniqueId.toString(),
                        "password", password,
                        "issuer", issuer
                ),
                HubTotpResult.class
        );
    }

    public CompletableFuture<HubCredentialResult> confirmTotp(UUID uniqueId, String code) {
        return post("/api/v1/totp/confirm", Map.of("uniqueId", uniqueId.toString(), "code", code));
    }

    public CompletableFuture<HubCredentialResult> verifyTotp(UUID uniqueId, String code) {
        return post("/api/v1/totp/verify", Map.of("uniqueId", uniqueId.toString(), "code", code));
    }

    public CompletableFuture<HubCredentialResult> disableTotp(UUID uniqueId, String password, String code) {
        return post(
                "/api/v1/totp/disable",
                Map.of(
                        "uniqueId", uniqueId.toString(),
                        "password", password,
                        "code", code
                )
        );
    }

    public CompletableFuture<HubCredentialResult> unregister(UUID uniqueId, String password) {
        return post("/api/v1/account/unregister", Map.of("uniqueId", uniqueId.toString(), "password", password));
    }

    public CompletableFuture<HubAccounts> accounts(String by, String value) {
        return post("/api/v1/admin/accounts", Map.of("by", by, "value", value),
            HubAccounts.class);
    }

    public CompletableFuture<Map<?, ?>> backup(String action, String file) {
        return post("/api/v1/admin/backup", Map.of("action", action, "file", file), Map.class,
                Duration.ofMinutes(10))
            .thenApply(result -> (Map<?, ?>) result);
    }

    public CompletableFuture<Void> recordLogin(UUID uniqueId, String ip) {
        return post("/api/v1/account/record-login",
                Map.of("uniqueId", uniqueId.toString(), "ip", ip != null ? ip : ""))
            .thenApply(result -> null);
    }

    public CompletableFuture<HubCredentialResult> reassign(UUID uniqueId, String username) {
        return post("/api/v1/account/reassign", Map.of("uniqueId", uniqueId.toString(), "username", username));
    }

    public CompletableFuture<Void> forgetSession(UUID uniqueId) {
        return post("/api/v1/account/forget-session", Map.of("uniqueId", uniqueId.toString(), "username", ""))
            .thenApply(result -> null);
    }

    public CompletableFuture<HubCredentialResult> adminUnregister(String username) {
        return post("/api/v1/admin/unregister", Map.of("username", username));
    }

    public CompletableFuture<HubCredentialResult> adminChangePassword(String username, String password) {
        return post("/api/v1/admin/change-password", Map.of("username", username, "password", password));
    }

    public CompletableFuture<HubCredentialResult> forceRegister(String username, String password) {
        return post("/api/v1/admin/register", Map.of("username", username, "password", password));
    }

    public CompletableFuture<HubCredentialResult> togglePremium(String username) {
        return post("/api/v1/admin/toggle-premium", Map.of("username", username));
    }

    public CompletableFuture<HubPremiumResult> premiumTrial(String username, long seconds) {
        return post("/api/v1/account/premium-trial", Map.of("username", username, "seconds", Long.toString(seconds)),
            HubPremiumResult.class);
    }

    public CompletableFuture<HubPremiumResult> premium(String username) {
        return post("/api/v1/account/premium", Map.of("username", username), HubPremiumResult.class);
    }

    public CompletableFuture<HubAdmissionResult> admission(
            String username,
            String ip,
            int online,
            int maxOnline,
            int maxRegistered,
            boolean excluded
    ) {
        return post(
                "/api/v1/admission/check",
                Map.of(
                        "username", username,
                        "ip", ip,
                        "onlineAccounts", online,
                        "maxOnline", maxOnline,
                        "maxRegistered", maxRegistered,
                        "excluded", excluded
                ),
                HubAdmissionResult.class
        );
    }

    public CompletableFuture<Long> publishEvent(ClusterEvent event) {
        return post("/api/v1/events/publish", HubEventWire.from(event), HubEventAck.class)
                .thenApply(ack -> ack.sequence);
    }

    public CompletableFuture<Optional<String>> addonGet(String namespace, String owner, String key) {
        return post(
                "/api/v1/addon/get",
                Map.of(
                        "namespace", namespace,
                        "owner", owner != null ? owner : "",
                        "key", key
                ),
                HubAddonValueResult.class
        ).thenApply(result -> result.found ? Optional.ofNullable(result.value) : Optional.empty());
    }

    public CompletableFuture<Map<String, String>> addonEntries(String namespace, String owner) {
        return post(
                "/api/v1/addon/entries",
                Map.of(
                        "namespace", namespace,
                        "owner", owner != null ? owner : ""
                ),
                HubAddonEntriesResult.class
        ).thenApply(result -> result.entries != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(result.entries))
                : Map.of());
    }

    public CompletableFuture<Void> addonPut(String namespace, String owner, String key, String value, Duration ttl) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("namespace", namespace);
        body.put("owner", owner != null ? owner : "");
        body.put("key", key);
        body.put("value", value);
        if (ttl != null) {
            body.put("ttlMillis", ttl.toMillis());
        }
        return post("/api/v1/addon/put", body, HubAddonAckResult.class).thenApply(ignored -> null);
    }

    public CompletableFuture<Boolean> addonDelete(String namespace, String owner, String key) {
        return post(
                "/api/v1/addon/delete",
                Map.of(
                        "namespace", namespace,
                        "owner", owner != null ? owner : "",
                        "key", key
                ),
                HubAddonDeleteResult.class
        ).thenApply(result -> result.deleted);
    }

    /** Занимает запись одним действием; возвращает того, кто её держит. */
    public CompletableFuture<String> claim(Map<String, String> request) {
        return post("/api/v1/addon/claim", request, Map.class).thenApply(result -> (String) result.get("holder"));
    }

    public CompletableFuture<Void> release(Map<String, String> request) {
        return post("/api/v1/addon/release", request, Map.class).thenApply(result -> null);
    }

    /** Настройки и тексты этого прокси. */
    public CompletableFuture<HubConfigBundle> config() {
        return post("/api/v1/config", Map.of("proxy", settings.clientId()),
            HubConfigBundle.class);
    }

    public CompletableFuture<HubEventBatch> pollEvents(long after) {
        return pollEvents(after, null);
    }

    public CompletableFuture<HubEventBatch> pollEvents(long after, String nodeId) {
        String path = "/api/v1/events/poll";
        SignedRequest signed = signature("GET", path, new byte[0]);
        String query = "after=" + after;
        if (nodeId != null && !nodeId.isBlank()) {
            query += "&node=" + URLEncoder.encode(nodeId, StandardCharsets.UTF_8);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url() + path + "?" + query))
                .timeout(Duration.ofSeconds(30))
                .header("X-PnAuth-Client", settings.clientId())
                .header("X-PnAuth-Timestamp", signed.timestamp())
                .header("X-PnAuth-Nonce", signed.nonce())
                .header("X-PnAuth-Signature", signed.value())
                .GET()
                .build();
        return track(client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())).thenApply(response -> {
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Hub poll failed with HTTP " + response.statusCode());
            }
            try {
                return json.readValue(response.body(), HubEventBatch.class);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }

    private CompletableFuture<HubCredentialResult> post(String path, Object value) {
        return post(path, value, HubCredentialResult.class);
    }

    private <T> CompletableFuture<T> post(String path, Object value, Class<T> responseType) {
        return post(path, value, responseType,
            Duration.ofMillis(Math.max((long) settings.connectTimeoutMillis(), 1000L) * 2L));
    }

    private <T> CompletableFuture<T> post(String path, Object value, Class<T> responseType, Duration timeout) {
        byte[] body;
        try {
            body = json.writeValueAsBytes(value);
        } catch (JsonProcessingException exception) {
            throw new UncheckedIOException(exception);
        }
        SignedRequest signed = signature("POST", path, body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url() + path))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("X-PnAuth-Client", settings.clientId())
                .header("X-PnAuth-Timestamp", signed.timestamp())
                .header("X-PnAuth-Nonce", signed.nonce())
                .header("X-PnAuth-Signature", signed.value())
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return track(client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())).thenApply(response -> {
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Hub request failed with HTTP " + response.statusCode());
            }
            try {
                return json.readValue(response.body(), responseType);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }

    private SignedRequest signature(String method, String path, byte[] body) {
        String timestamp = Long.toString(System.currentTimeMillis() / 1000L);
        byte[] nonceBytes = new byte[24];
        random.nextBytes(nonceBytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes);
        String digest;
        try {
            digest = toHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
        String canonical = method + "\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + digest;
        return new SignedRequest(timestamp, nonce, hmac(settings.clientSecret(), canonical));
    }

    private String hmac(String secret, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return toHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("HmacSHA256 failed", exception);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    private <T> CompletableFuture<T> track(CompletableFuture<T> future) {
        requests.add(future);
        future.whenComplete((ignored, failure) -> requests.remove(future));
        return future;
    }

    @Override
    public void close() {
        for (CompletableFuture<?> future : List.copyOf(requests)) {
            future.cancel(false);
        }
        if (background instanceof ExecutorService executorService) {
            executorService.shutdownNow();
        }
    }

    private record SignedRequest(String timestamp, String nonce, String value) {
    }
}
