package ru.privatenull.pnauth.limbo.picolimbo;

import ru.privatenull.pnauth.config.files.LimboFile;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.dataformat.toml.TomlMapper;
import ru.privatenull.pnauth.config.settings.LimboForwarding;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Записывает мир и forwarding из {@code config.yml → limbo} в {@code pico_limbo.toml}.
 * Остальные ключи toml сохраняются, комментарии — нет: перед первой записью делается копия {@code .bak}.
 */
final class PicoLimboWorldWriter {
    private static final TomlMapper TOML = new TomlMapper();

    private PicoLimboWorldWriter() {
    }

    /** @return предупреждение для лога или {@code null} */
    static String apply(Path toml, String bind, LimboFile.World world, LimboForwarding forwarding, Path dataFolder)
        throws IOException {
        Map<String, Object> root = Files.exists(toml) && !Files.readString(toml).isBlank()
            ? TOML.readValue(toml.toFile(), new TypeReference<LinkedHashMap<String, Object>>() { })
            : new LinkedHashMap<>();
        Path backup = toml.resolveSibling(toml.getFileName() + ".bak");
        if (Files.exists(toml) && Files.notExists(backup)) {
            Files.copy(toml, backup, StandardCopyOption.COPY_ATTRIBUTES);
        }

        String warning = null;
        String schematic = "";
        if (!world.schematic().isEmpty()) {
            Path file = dataFolder.resolve(world.schematic()).toAbsolutePath().normalize();
            if (Files.isRegularFile(file)) {
                schematic = file.toString();
            } else {
                warning = "Схематика Limbo не найдена: " + file + ". Мир будет пустым.";
            }
        }
        // В пустом мире стоять не на чем, поэтому игрок летает.
        boolean empty = schematic.isEmpty();

        root.put("bind", bind);
        root.put("default_game_mode", world.gameMode());
        root.put("reduced_debug_info", world.REDUCED_DEBUG_INFO);
        root.put("welcome_message", world.WELCOME_MESSAGE == null ? "" : world.WELCOME_MESSAGE);
        root.put("action_bar", world.ACTION_BAR == null ? "" : world.ACTION_BAR);

        Map<String, Object> section = child(root, "world");
        section.put("spawn_position", List.of(world.SPAWN.X, world.SPAWN.Y, world.SPAWN.Z));
        section.put("spawn_rotation", List.of((double) world.SPAWN.YAW, (double) world.SPAWN.PITCH));
        section.put("dimension", world.dimension());
        section.put("time", world.time().matches("\\d+") ? (Object) Integer.parseInt(world.time()) : world.time());
        Map<String, Object> experimental = child(section, "experimental");
        experimental.put("view_distance", world.VIEW_DISTANCE);
        experimental.put("schematic_file", schematic);
        experimental.put("lock_time", world.LOCK_TIME);
        Map<String, Object> boundaries = child(section, "boundaries");
        boundaries.put("enabled", world.BOUNDARIES.ENABLED);
        boundaries.put("min_y", world.BOUNDARIES.MIN_Y);
        boundaries.put("teleport_message", world.BOUNDARIES.TELEPORT_MESSAGE == null ? "" : world.BOUNDARIES.TELEPORT_MESSAGE);

        Map<String, Object> fly = child(root, "fly");
        fly.put("allow_flight", empty || world.ALLOW_FLIGHT);
        fly.put("flying", empty);
        fly.put("flying_speed", world.FLYING_SPEED);

        Map<String, Object> tabList = child(root, "tab_list");
        tabList.put("enabled", world.TAB_LIST.ENABLED);
        tabList.put("header", world.TAB_LIST.HEADER == null ? "" : world.TAB_LIST.HEADER);
        tabList.put("footer", world.TAB_LIST.FOOTER == null ? "" : world.TAB_LIST.FOOTER);
        tabList.put("player_listed", world.TAB_LIST.PLAYER_LISTED);

        Map<String, Object> bossBar = child(root, "boss_bar");
        bossBar.put("enabled", world.BOSS_BAR.ENABLED);
        bossBar.put("title", world.BOSS_BAR.TITLE == null ? "" : world.BOSS_BAR.TITLE);
        bossBar.put("health", world.BOSS_BAR.HEALTH);
        bossBar.put("color", world.BOSS_BAR.color());
        bossBar.put("division", world.BOSS_BAR.DIVISION);

        Map<String, Object> title = child(root, "title");
        title.put("enabled", world.TITLE.ENABLED);
        title.put("title", world.TITLE.TITLE == null ? "" : world.TITLE.TITLE);
        title.put("subtitle", world.TITLE.SUBTITLE == null ? "" : world.TITLE.SUBTITLE);
        title.put("fade_in", world.TITLE.FADE_IN);
        title.put("stay", world.TITLE.STAY);
        title.put("fade_out", world.TITLE.FADE_OUT);

        Map<String, Object> forward = new LinkedHashMap<>();
        forward.put("method", forwarding.mode().name());
        if (forwarding.mode() == LimboForwarding.Mode.MODERN) {
            forward.put("secret", forwarding.secret());
        } else if (forwarding.mode() == LimboForwarding.Mode.BUNGEE_GUARD) {
            forward.put("tokens", forwarding.tokens());
        }
        root.put("forwarding", forward);

        Files.writeString(toml, "# Мир, bind и forwarding задаются в plugins/pnAuth/limbo.yml.\n"
            + TOML.writeValueAsString(root));
        return warning;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> child(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        if (value instanceof Map<?, ?>) {
            return (Map<String, Object>) value;
        }
        Map<String, Object> created = new LinkedHashMap<>();
        parent.put(key, created);
        return created;
    }
}
