package ru.privatenull.pnauth.limbo.nanolimbo;

import com.fasterxml.jackson.databind.ObjectMapper;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.config.settings.LimboWorld;
import ru.privatenull.pnauth.limbo.ForwardingDetector;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.process.Downloads;
import ru.privatenull.pnauth.limbo.process.JavaRuntimes;
import ru.privatenull.pnauth.limbo.process.ProcessLimboServer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** NanoLimbo: пустой мир, отдельный процесс Java. Схематики не умеет. */
public final class NanoLimboProvider implements LimboServerProvider {
    private static final String URL = "https://github.com/Nan1t/NanoLimbo/releases/download/v1.14.0/NanoLimbo.jar";
    private static final String SHA256 = "5d821d704271022dff02db6480be35852b071454677c5002a6bc2f022c995113";
    private static final int JAVA = 21;

    @Override
    public String id() {
        return "nanolimbo";
    }

    @Override
    public LimboServer create(LimboServerContext context) {
        LimboSettings settings = context.settings();
        Path pnAuth = context.dataDirectory().toAbsolutePath();
        return new ProcessLimboServer(id(), pnAuth.resolve("limbo/nanolimbo"), settings.host(), settings.port(),
            (folder, host, port) -> {
                Path jar = folder.resolve("NanoLimbo.jar");
                Downloads.file(URL, SHA256, jar);
                Path config = folder.resolve("settings.yml");
                if (!settings.customToml() || Files.notExists(config)) {
                    LimboForwarding forwarding = settings.forwarding().mode() == LimboForwarding.Mode.AUTO
                        ? ForwardingDetector.detect(pnAuth.getParent().getParent())
                        : settings.forwarding();
                    Files.writeString(config, config(host, port, settings.world(), forwarding));
                }
                int memory = settings.process().memoryMb() == 0 ? 128 : settings.process().memoryMb();
                List<String> flags = new ArrayList<>(List.of("-Xmx" + memory + "M"));
                flags.addAll(settings.process().jvmFlags());
                return new ProcessLimboServer.Launch(
                    JavaRuntimes.resolve(settings.process().java(), JAVA, pnAuth.resolve("limbo/java")),
                    flags, jar, List.of(), List.of());
            });
    }

    /** settings.yml в виде JSON: это тоже корректный YAML. */
    private static String config(String host, int port, LimboWorld world, LimboForwarding forwarding)
        throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("bind", Map.of("ip", host, "port", port));
        root.put("maxPlayers", -1);
        root.put("ping", Map.of("description", "pnAuth", "version", "pnAuth", "protocol", -1));
        root.put("dimension", switch (world.dimension()) {
            case "nether" -> "THE_NETHER";
            case "end" -> "THE_END";
            default -> "OVERWORLD";
        });
        root.put("playerList", Map.of("enable", false, "username", "pnAuth"));
        root.put("headerAndFooter", Map.of("enable", false, "header", "", "footer", ""));
        root.put("gameMode", switch (world.gameMode()) {
            case "survival" -> 0;
            case "creative" -> 1;
            case "spectator" -> 3;
            default -> 2;
        });
        root.put("secureProfile", false);
        root.put("brandName", Map.of("enable", false, "content", ""));
        root.put("joinMessage", Map.of("enable", false, "text", ""));
        root.put("bossBar", Map.of("enable", false, "text", "", "health", 1.0, "color", "BLUE", "division", "SOLID"));
        root.put("actionBar", Map.of("enable", false, "text", ""));
        root.put("title", Map.of("enable", false, "title", "", "subtitle", "", "fadeIn", 0, "stay", 0, "fadeOut", 0));
        root.put("infoForwarding", Map.of(
            "type", forwarding.mode().name(),
            "secret", forwarding.secret(),
            "tokens", forwarding.tokens()));
        root.put("readTimeout", 30_000);
        root.put("logPlayersIp", true);
        root.put("debugLevel", 2);
        root.put("netty", Map.of("transportType", "NIO", "threads", Map.of("bossGroup", 1, "workerGroup", 2)));
        root.put("traffic", Map.of("enable", true, "maxPacketSize", 8192, "interval", 7.0,
            "maxPacketRate", 500.0, "maxPacketBytesRate", 2048.0));
        return new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(root);
    }
}
