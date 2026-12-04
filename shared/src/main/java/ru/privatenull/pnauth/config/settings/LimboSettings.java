package ru.privatenull.pnauth.config.settings;

import java.net.URI;
import java.util.regex.Pattern;

public record LimboSettings(
    String provider,
    boolean enabled,
    String serverName,
    String host,
    int port,
    boolean autoDownload,
    String downloadBaseUrl,
    String downloadSha256,
    LimboWorld world,
    LimboForwarding forwarding,
    boolean customToml,
    LimboProcess process
) {
    public static final String OFFICIAL_DOWNLOAD_BASE_URL =
        "https://github.com/Quozul/PicoLimbo/releases/download/v1.13.2%2Bmc26.2/";
    public static final String OFFICIAL_DOWNLOAD_SHA256 =
        "1ba19f3ba52179a5eb20336bded8efa5f7967fea198927d1de49ebf190f3a527";

    private static final Pattern SHA256_PATTERN = Pattern.compile("(?i)[a-f0-9]{64}");

    public LimboSettings(String provider, boolean enabled, String serverName, String host, int port,
                         boolean autoDownload, String downloadBaseUrl, String downloadSha256) {
        this(provider, enabled, serverName, host, port, autoDownload, downloadBaseUrl, downloadSha256,
            LimboWorld.defaults(), LimboForwarding.auto(), false, LimboProcess.defaults());
    }

    public LimboSettings {
        process = process == null ? LimboProcess.defaults() : process;
        world = world == null ? LimboWorld.defaults() : world;
        forwarding = forwarding == null ? LimboForwarding.auto() : forwarding;
        if (provider == null || provider.isBlank()
            || serverName == null || serverName.isBlank()
            || host == null || host.isBlank()
            || port < 0 || port > 65_535
            || downloadBaseUrl == null || downloadBaseUrl.isBlank()
            || downloadSha256 == null || !SHA256_PATTERN.matcher(downloadSha256).matches()) {
            throw new IllegalArgumentException("Invalid limbo settings");
        }

        // The limbo wrapper is downloaded and later used to load a native library.
        // Restrict to HTTPS to prevent trivial MITM and local scheme abuse.
        URI uri;
        try {
            uri = URI.create(downloadBaseUrl);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid limbo download URL", exception);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("Limbo download URL must be https:// and contain a host");
        }
    }

    public static LimboSettings defaults() {
        return new LimboSettings(
            "pico",
            false,
            "auth",
            "127.0.0.1",
            25_566,
            true,
            OFFICIAL_DOWNLOAD_BASE_URL,
            OFFICIAL_DOWNLOAD_SHA256
        );
    }
}
