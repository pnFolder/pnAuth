package ru.privatenull.pnauth.limbo.paper;

import com.fasterxml.jackson.databind.JsonNode;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.settings.LimboProcess;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.config.settings.LimboWorld;
import ru.privatenull.pnauth.config.yaml.SafeYaml;
import ru.privatenull.pnauth.limbo.ForwardingDetector;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerContext;
import ru.privatenull.pnauth.limbo.LimboServerProvider;
import ru.privatenull.pnauth.limbo.process.Downloads;
import ru.privatenull.pnauth.limbo.process.JavaRuntimes;
import ru.privatenull.pnauth.limbo.process.ProcessLimboServer;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Обычный Paper с урезанными настройками и плоским миром. Только после принятия EULA владельцем. */
public final class PaperLimboProvider implements LimboServerProvider {
    private static final String API = "https://fill.papermc.io/v3/projects/paper";

    @Override
    public String id() {
        return "paper";
    }

    @Override
    public LimboServer create(LimboServerContext context) {
        LimboSettings settings = context.settings();
        LimboProcess process = settings.process();
        if (!process.acceptEula()) {
            throw new IllegalStateException("для provider: paper нужно принять EULA Minecraft "
                + "(https://aka.ms/MinecraftEULA): поставьте accept-eula: true в limbo.yml");
        }
        Path pnAuth = context.dataDirectory().toAbsolutePath();
        return new ProcessLimboServer(id(), pnAuth.resolve("limbo/paper-" + process.version()),
            settings.host(), settings.port(), (folder, host, port) -> {
                String version = "latest".equals(process.version()) ? latest() : process.version();
                JsonNode build = Downloads.json(API + "/versions/" + version + "/builds/latest")
                    .path("downloads").path("server:default");
                if (build.path("url").asText().isEmpty()) {
                    throw new IOException("PaperMC не отдал сборку " + version);
                }
                Path jar = folder.resolve("paper-" + version + ".jar");
                Downloads.file(build.path("url").asText(), build.path("checksums").path("sha256").asText(), jar);
                LimboForwarding forwarding = settings.forwarding().mode() == LimboForwarding.Mode.AUTO
                    ? ForwardingDetector.detect(pnAuth.getParent().getParent())
                    : settings.forwarding();
                writeFiles(folder, process.version(), host, port, settings.world(), forwarding);
                int memory = process.memoryMb() == 0 ? 1024 : process.memoryMb();
                List<String> flags = new ArrayList<>(List.of("-Xmx" + memory + "M",
                    "-Dcom.mojang.eula.agree=true", "-DPaper.IgnoreJavaVersion=true"));
                flags.addAll(process.jvmFlags());
                return new ProcessLimboServer.Launch(
                    JavaRuntimes.resolve(process.java(), javaFor(process.version(), version), pnAuth.resolve("limbo/java")),
                    flags, jar, List.of("nogui"), console(process, settings.world()));
            });
    }

    private static String latest() throws IOException {
        // Группы и версии в ответе идут от новых к старым; пре-релизы пропускаем.
        for (JsonNode group : Downloads.json(API).path("versions")) {
            for (JsonNode version : group) {
                if (!version.asText().contains("-")) {
                    return version.asText();
                }
            }
        }
        throw new IOException("PaperMC не отдал список версий");
    }

    private static int javaFor(String choice, String version) throws IOException {
        return switch (choice) {
            case "1.8.8", "1.12.2" -> 8;
            case "1.16.5" -> 11;
            default -> Downloads.json(API + "/versions/" + version)
                .path("version").path("java").path("version").path("minimum").asInt(25);
        };
    }

    private static List<String> console(LimboProcess process, LimboWorld world) {
        String time = switch (world.time()) {
            case "day" -> "1000";
            case "noon" -> "6000";
            case "night" -> "13000";
            case "midnight" -> "18000";
            default -> world.time();
        };
        List<String> commands = new ArrayList<>();
        commands.add("time set " + time);
        if (world.lockTime()) {
            commands.add("gamerule doDaylightCycle false");
        }
        if (!process.weather()) {
            commands.add("gamerule doWeatherCycle false");
            commands.add("weather clear");
        }
        commands.add("gamerule doMobSpawning false");
        return commands;
    }

    private static void writeFiles(Path folder, String choice, String host, int port, LimboWorld world,
                                   LimboForwarding forwarding) throws IOException {
        boolean old = "1.8.8".equals(choice) || "1.12.2".equals(choice);
        boolean modern = forwarding.mode() == LimboForwarding.Mode.MODERN;
        if (forwarding.mode() == LimboForwarding.Mode.BUNGEE_GUARD) {
            throw new IOException("Paper-лимбо не умеет BungeeGuard: используйте MODERN, LEGACY или другой provider");
        }
        if (modern && old) {
            throw new IOException("Paper " + choice + " не умеет forwarding MODERN: возьмите 1.16.5 или latest");
        }
        Files.writeString(folder.resolve("eula.txt"), "eula=true\n");

        Properties properties = new Properties();
        Path file = folder.resolve("server.properties");
        if (Files.isRegularFile(file)) {
            properties.load(new StringReader(Files.readString(file, StandardCharsets.ISO_8859_1)));
        }
        properties.setProperty("server-ip", host);
        properties.setProperty("server-port", Integer.toString(port));
        properties.setProperty("online-mode", "false");
        properties.setProperty("gamemode", old
            ? Integer.toString(List.of("survival", "creative", "adventure", "spectator").indexOf(world.gameMode()))
            : world.gameMode());
        properties.setProperty("force-gamemode", "true");
        properties.setProperty("allow-flight", "true");
        properties.setProperty("view-distance", Integer.toString(Math.max(2, world.viewDistance())));
        properties.setProperty("simulation-distance", "2");
        properties.setProperty("level-type", old ? "FLAT" : "flat");
        properties.setProperty("generate-structures", "false");
        properties.setProperty("spawn-monsters", "false");
        properties.setProperty("spawn-animals", "false");
        properties.setProperty("spawn-npcs", "false");
        properties.setProperty("allow-nether", "false");
        properties.setProperty("spawn-protection", "0");
        properties.setProperty("max-players", "1000");
        properties.setProperty("reduced-debug-info", Boolean.toString(world.reducedDebugInfo()));
        StringWriter text = new StringWriter();
        properties.store(text, "pnAuth: limbo.yml");
        Files.writeString(file, text.toString(), StandardCharsets.ISO_8859_1);

        yaml(folder.resolve("spigot.yml"), List.of("settings"),
            Map.of("bungeecord", forwarding.mode() == LimboForwarding.Mode.LEGACY));
        yaml(folder.resolve("bukkit.yml"), List.of("settings"), Map.of("allow-end", false));
        Map<String, Object> velocity = Map.of("enabled", modern, "online-mode", false, "secret", forwarding.secret());
        if ("1.16.5".equals(choice)) {
            yaml(folder.resolve("paper.yml"), List.of("settings", "velocity-support"), velocity);
        } else if ("latest".equals(choice)) {
            yaml(folder.resolve("config/paper-global.yml"), List.of("proxies", "velocity"), velocity);
        }
    }

    /** Дописывает значения в yml сервера, не трогая остальные ключи. */
    @SuppressWarnings("unchecked")
    private static void yaml(Path file, List<String> path, Map<String, Object> values) throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        if (Files.isRegularFile(file)
            && SafeYaml.create().load(Files.readString(file)) instanceof Map<?, ?> existing) {
            root.putAll((Map<String, Object>) existing);
        }
        Map<String, Object> section = root;
        for (String key : path) {
            Object next = section.get(key);
            if (!(next instanceof Map<?, ?>)) {
                next = new LinkedHashMap<String, Object>();
                section.put(key, next);
            }
            section = (Map<String, Object>) next;
        }
        section.putAll(values);
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        Files.createDirectories(file.getParent());
        Files.writeString(file, new Yaml(options).dump(root));
    }
}
