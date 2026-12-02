package ru.privatenull.pnauth.cluster.transport.redis;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

record RedisEndpoint(String host, int port, boolean tls, String username, String password, int database) {
    static RedisEndpoint parse(String value) {
        URI uri = URI.create(value);
        String scheme = uri.getScheme();
        if (!"redis".equals(scheme) && !"rediss".equals(scheme)) {
            throw new IllegalArgumentException("Unsupported Redis URI scheme");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Redis host is required");
        }
        String rawUserInfo = uri.getRawUserInfo();
        String[] userInfo = rawUserInfo != null ? rawUserInfo.split(":", 2) : null;
        String username = (userInfo != null && userInfo.length > 0 && !userInfo[0].isBlank()) ? decode(userInfo[0]) : null;
        String password = (userInfo != null && userInfo.length > 1) ? decode(userInfo[1]) : null;
        String rawPath = uri.getPath();
        String trimmedPath = rawPath != null && rawPath.startsWith("/")
                ? rawPath.substring(1)
                : (rawPath != null ? rawPath : "");
        int database = !trimmedPath.isBlank() ? Integer.parseInt(trimmedPath) : 0;
        if (database < 0) {
            throw new IllegalArgumentException("Redis database must not be negative");
        }
        int port = uri.getPort() > 0 ? uri.getPort() : 6379;
        return new RedisEndpoint(host, port, "rediss".equals(scheme), username, password, database);
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
