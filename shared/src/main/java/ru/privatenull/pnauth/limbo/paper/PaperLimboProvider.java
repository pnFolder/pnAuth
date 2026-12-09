package ru.privatenull.pnauth.limbo.paper;

import ru.privatenull.pnauth.platform.DataFolder;
import ru.privatenull.pnauth.config.files.LimboFile;
import com.fasterxml.jackson.databind.JsonNode;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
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
    private static final System.Logger LOG = System.getLogger("pnAuth");

    @Override
    public String id() {
        return "paper";
    }

    @Override
    public LimboServer create(LimboServerContext context) {
        LimboFile settings = context.settings();
        LimboFile process = settings;
        if (!process.ACCEPT_EULA) {
            throw new IllegalStateException("для provider: paper нужно принять EULA Minecraft "
                + "(https://aka.ms/MinecraftEULA): поставьте accept-eula: true в config.yml → limbo");
        }
        Path pnAuth = context.dataDirectory().toAbsolutePath();
        return new ProcessLimboServer(id(), context.limboFolder().resolve("paper-" + process.version()),
            settings.HOST, settings.PORT, (folder, host, port) -> {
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
                writeFiles(folder, process.version(), host, port, settings.WORLD, forwarding);
                installLobbyAgent(folder, pnAuth, process);
                installWorldEdit(folder, version, process);
                int memory = process.MEMORY_MB == 0 ? 1024 : process.MEMORY_MB;
                List<String> flags = new ArrayList<>(List.of("-Xmx" + memory + "M",
                    "-Dcom.mojang.eula.agree=true", "-DPaper.IgnoreJavaVersion=true"));
                flags.addAll(process.jvmFlags());
                return new ProcessLimboServer.Launch(
                    JavaRuntimes.resolve(process.java(), javaFor(process.version(), version), DataFolder.hidden(pnAuth, "limbo").resolve("java")),
                    flags, jar, List.of("nogui"), console(process, settings.WORLD));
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

    private static List<String> console(LimboFile process, LimboFile.World world) {
        String time = switch (world.time()) {
            case "day" -> "1000";
            case "noon" -> "6000";
            case "night" -> "13000";
            case "midnight" -> "18000";
            default -> world.time();
        };
        List<String> commands = new ArrayList<>();
        commands.add("time set " + time);
        if (world.LOCK_TIME) {
            commands.add("gamerule doDaylightCycle false");
        }
        if (!process.WEATHER) {
            commands.add("gamerule doWeatherCycle false");
            commands.add("weather clear");
        }
        commands.add("gamerule doMobSpawning false");
        return commands;
    }

    /**
     * Кладёт свой маленький Bukkit-плагин (пустой мир, схематика через WorldEdit, изоляция игроков) в
     * {@code plugins/} поднятого Paper. Сам jar собран модулем {@code paper-agent} и зашит в ресурсы
     * этого модуля задачей {@code bundleLobbyAgent}.
     */
    private static void installLobbyAgent(Path folder, Path pnAuth, LimboFile process) throws IOException {
        Path plugins = folder.resolve("plugins");
        Files.createDirectories(plugins);
        try (var in = PaperLimboProvider.class.getClassLoader().getResourceAsStream("embedded/paper-agent.jar")) {
            if (in == null) {
                throw new IOException("В jar pnAuth не зашит embedded/paper-agent.jar — пересоберите проект");
            }
            Files.copy(in, plugins.resolve("pnAuthLobbyAgent.jar"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        copyOverlay(folder, pnAuth, process);
        writeAgentConfig(plugins.resolve("pnAuthLobbyAgent").resolve("config.yml"), agentConfig(pnAuth, process));
    }

    /** Переписывает файл агента по новым правилам: агент замечает это сам и применяет без перезапуска Paper. */
    public static void refreshRules(LimboServerContext context) throws IOException {
        LimboFile settings = context.settings();
        Path pnAuth = context.dataDirectory().toAbsolutePath();
        Path folder = context.limboFolder().resolve("paper-" + settings.version());
        writeAgentConfig(folder.resolve("plugins").resolve("pnAuthLobbyAgent").resolve("config.yml"),
            agentConfig(pnAuth, settings));
    }

    /** Копирует {@code limbo.overlay} поверх папки сервера: свои плагины, их настройки, мир. Агент не перезаписывается. */
    static int copyOverlay(Path folder, Path pnAuth, LimboFile process) throws IOException {
        String name = process.OVERLAY == null ? "" : process.OVERLAY.trim();
        if (name.isEmpty()) {
            return 0;
        }
        Path source = pnAuth.resolve(name).toAbsolutePath().normalize();
        if (!Files.isDirectory(source)) {
            LOG.log(System.Logger.Level.WARNING, "limbo.overlay: папки " + source + " нет, ничего не копирую");
            return 0;
        }
        int copied = 0;
        try (var files = Files.walk(source)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                Path target = folder.resolve(source.relativize(file).toString()).normalize();
                if (!target.startsWith(folder.toAbsolutePath().normalize()) && !target.startsWith(folder)) {
                    continue;
                }
                String relative = source.relativize(file).toString().replace('\\', '/');
                if (relative.equalsIgnoreCase("plugins/pnAuthLobbyAgent.jar")
                    || relative.equalsIgnoreCase("plugins/pnAuthLobbyAgent/config.yml")) {
                    continue;
                }
                Files.createDirectories(target.getParent());
                Files.copy(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        }
        LOG.log(System.Logger.Level.INFO, "limbo.overlay: скопировано файлов в лобби — " + copied);
        return copied;
    }

    /**
     * Настройки лобби для агента: те же, что в {@code config.yml → limbo}, и номер процесса pnAuth, за которым
     * агент следит. Файл пишется при каждом запуске, поэтому правки в нём не нужны.
     */
    static Map<String, Object> agentConfig(Path pnAuth, LimboFile process) {
        LimboFile.World world = process.WORLD;
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("owner-pid", ProcessHandle.current().pid());
        config.put("time", world.time());
        config.put("lock-time", world.LOCK_TIME);
        config.put("weather", process.WEATHER);
        Map<String, Object> spawn = new LinkedHashMap<>();
        spawn.put("x", world.SPAWN.X);
        spawn.put("y", world.SPAWN.Y);
        spawn.put("z", world.SPAWN.Z);
        spawn.put("yaw", (double) world.SPAWN.YAW);
        spawn.put("pitch", (double) world.SPAWN.PITCH);
        config.put("spawn", spawn);
        config.put("schematic", world.schematic().isEmpty() ? "" : pnAuth.resolve(world.schematic()).toAbsolutePath().toString());
        config.put("book", world.book());
        LimboFile.Rules rules = process.RULES;
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("chat", rules.CHAT);
        section.put("commands", rules.commands());
        section.put("build", rules.BUILD);
        section.put("interact", rules.INTERACT);
        section.put("drop", rules.DROP);
        section.put("damage", rules.DAMAGE);
        section.put("mobs", rules.MOBS);
        section.put("hunger", rules.HUNGER);
        section.put("see-each-other", rules.SEE_EACH_OTHER);
        section.put("join-messages", rules.JOIN_MESSAGES);
        section.put("game-mode", rules.GAME_MODE == null ? "" : rules.GAME_MODE.trim().toLowerCase());
        config.put("rules", section);
        return config;
    }

    private static void writeAgentConfig(Path file, Map<String, Object> config) throws IOException {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "# Создаётся pnAuth при каждом запуске встроенного сервера (config.yml → limbo): править не нужно.\n"
            + new Yaml(options).dump(config), StandardCharsets.UTF_8);
    }

    /** Без схематики WorldEdit не нужен. Сбой докачки не мешает запуску: лобби просто будет без схематики. */
    private static void installWorldEdit(Path folder, String version, LimboFile process) {
        if (!process.AUTO_WORLDEDIT || process.WORLD.schematic().isEmpty()) {
            return;
        }
        if (!supportsSchematics(version)) {
            LOG.log(System.Logger.Level.WARNING, "Схематика world.schematic работает только на Paper 1.13 и новее, "
                + "а выбран " + version + ": лобби будет без неё, WorldEdit не качаю");
            return;
        }
        try {
            if (WorldEditInstaller.install(folder.resolve("plugins"), version).isEmpty()) {
                LOG.log(System.Logger.Level.WARNING, "WorldEdit под Paper " + version
                    + " на Modrinth не найден: положите его в plugins/ сами");
            }
        } catch (IOException failure) {
            LOG.log(System.Logger.Level.WARNING, "Не удалось докачать WorldEdit: " + failure.getMessage());
        }
    }

    /** Схематики Sponge и WorldEdit 7 есть с 1.13 (1.8.8, 1.12.2 — нет); {@code 1.16.5}, {@code 1.21.4} подходят. */
    static boolean supportsSchematics(String version) {
        String[] parts = version.split("\\.");
        if (parts.length < 2) {
            return false;
        }
        try {
            return Integer.parseInt(parts[1]) >= 13;
        } catch (NumberFormatException broken) {
            return false;
        }
    }

    private static void writeFiles(Path folder, String choice, String host, int port, LimboFile.World world,
                                   LimboForwarding forwarding) throws IOException {
        boolean old = "1.8.8".equals(choice) || "1.12.2".equals(choice);
        boolean modern = forwarding.mode() == LimboForwarding.Mode.MODERN;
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
        properties.setProperty("view-distance", Integer.toString(Math.max(2, world.VIEW_DISTANCE)));
        properties.setProperty("simulation-distance", "2");
        properties.setProperty("level-type", old ? "FLAT" : "flat");
        properties.setProperty("generate-structures", "false");
        properties.setProperty("spawn-monsters", "false");
        properties.setProperty("spawn-animals", "false");
        properties.setProperty("spawn-npcs", "false");
        properties.setProperty("allow-nether", "false");
        properties.setProperty("spawn-protection", "0");
        properties.setProperty("max-players", "1000");
        properties.setProperty("reduced-debug-info", Boolean.toString(world.REDUCED_DEBUG_INFO));
        StringWriter text = new StringWriter();
        properties.store(text, "pnAuth: config.yml → limbo");
        Files.writeString(file, text.toString(), StandardCharsets.ISO_8859_1);

        yaml(folder.resolve("spigot.yml"), List.of("settings"),
            Map.of("bungeecord", forwarding.mode() == LimboForwarding.Mode.LEGACY
                || forwarding.mode() == LimboForwarding.Mode.BUNGEE_GUARD));
        BungeeGuardInstaller.apply(folder.resolve("plugins"), forwarding.mode() == LimboForwarding.Mode.BUNGEE_GUARD,
            forwarding.tokens());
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
