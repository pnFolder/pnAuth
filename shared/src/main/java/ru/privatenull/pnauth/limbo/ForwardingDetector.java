package ru.privatenull.pnauth.limbo;

import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Locale;

/** Определяет forwarding по настройкам самого прокси: {@code velocity.toml} или {@code config.yml} BungeeCord. */
public final class ForwardingDetector {
    private static final Pattern MODE = Pattern.compile("(?m)^\\s*player-info-forwarding-mode\\s*=\\s*[\"']([^\"']*)[\"']");
    private static final Pattern SECRET_FILE = Pattern.compile("(?m)^\\s*forwarding-secret-file\\s*=\\s*[\"']([^\"']*)[\"']");

    private ForwardingDetector() {
    }

    /** @param proxyRoot папка прокси (на два уровня выше {@code plugins/pnAuth}) */
    public static LimboForwarding detect(Path proxyRoot) throws IOException {
        Path velocity = proxyRoot.resolve("velocity.toml");
        if (Files.isRegularFile(velocity)) {
            return velocity(proxyRoot, Files.readString(velocity));
        }
        Path bungee = proxyRoot.resolve("config.yml");
        if (Files.isRegularFile(bungee)
            && SafeYaml.create().load(Files.readString(bungee)) instanceof Map<?, ?> map
            && Boolean.TRUE.equals(map.get("ip_forward"))) {
            return new LimboForwarding(LimboForwarding.Mode.LEGACY, "", List.of());
        }
        return new LimboForwarding(LimboForwarding.Mode.NONE, "", List.of());
    }

    private static LimboForwarding velocity(Path root, String toml) throws IOException {
        Matcher mode = MODE.matcher(toml);
        String name = mode.find() ? mode.group(1).toLowerCase(Locale.ROOT) : "none";
        if ("legacy".equals(name)) {
            return new LimboForwarding(LimboForwarding.Mode.LEGACY, "", List.of());
        }
        if (!"modern".equals(name) && !"bungeeguard".equals(name)) {
            return new LimboForwarding(LimboForwarding.Mode.NONE, "", List.of());
        }
        Matcher file = SECRET_FILE.matcher(toml);
        Path secretFile = root.resolve(file.find() ? file.group(1) : "forwarding.secret");
        String secret = Files.isRegularFile(secretFile) ? Files.readString(secretFile).trim() : "";
        if (secret.isEmpty()) {
            throw new IOException("Velocity использует forwarding " + name + ", но секрет не найден: " + secretFile);
        }
        return "modern".equals(name)
            ? new LimboForwarding(LimboForwarding.Mode.MODERN, secret, List.of())
            : new LimboForwarding(LimboForwarding.Mode.BUNGEE_GUARD, "", List.of(secret));
    }
}
