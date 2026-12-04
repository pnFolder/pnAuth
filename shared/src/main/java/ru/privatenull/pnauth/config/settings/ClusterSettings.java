package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.cluster.ClusterMode;

import java.util.regex.Pattern;

public record ClusterSettings(ClusterMode mode, String nodeId, Redis redis, Hub hub) {
    private static final Pattern NODE_ID_PATTERN = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    public record Redis(String uri, String stream) {
    }

    public record Hub(String url, String clientId, String clientSecret, int connectTimeoutMillis) {
    }

    public ClusterSettings {
        if (nodeId == null || !NODE_ID_PATTERN.matcher(nodeId).matches()) {
            throw new IllegalArgumentException("cluster.node-id has invalid characters");
        }
        if (mode == ClusterMode.REDIS) {
            if (redis == null || redis.uri() == null
                || (!redis.uri().startsWith("redis://") && !redis.uri().startsWith("rediss://"))) {
                throw new IllegalArgumentException("cluster.redis.uri must use redis:// or rediss://");
            }
            if (redis.stream() == null || redis.stream().isBlank()) {
                throw new IllegalArgumentException("Redis stream is required");
            }
        }
        if (mode == ClusterMode.HUB) {
            // Без шифрования — только когда Hub на этой же машине.
            if (hub == null || hub.url() == null || !(hub.url().startsWith("https://")
                || hub.url().matches("http://(127[.]0[.]0[.]1|localhost)(:[0-9]+)?(/.*)?"))) {
                throw new IllegalArgumentException("cluster.hub.url must use HTTPS");
            }
            if (hub.clientId() == null || hub.clientId().isBlank()
                || hub.clientSecret() == null || hub.clientSecret().length() < 32) {
                throw new IllegalArgumentException("Hub client-id and a client-secret of at least 32 characters are required");
            }
        }
    }
}
