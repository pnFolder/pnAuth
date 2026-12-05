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

        Map<String, Object> section = child(root, "world");
        section.put("spawn_position", List.of(world.SPAWN.X, world.SPAWN.Y, world.SPAWN.Z));
        section.put("spawn_rotation", List.of((double) world.SPAWN.YAW, (double) world.SPAWN.PITCH));
        section.put("dimension", world.dimension());
        section.put("time", world.time().matches("\\d+") ? (Object) Integer.parseInt(world.time()) : world.time());
        Map<String, Object> experimental = child(section, "experimental");
        experimental.put("view_distance", world.VIEW_DISTANCE);
        experimental.put("schematic_file", schematic);
        experimental.put("lock_time", world.LOCK_TIME);

        Map<String, Object> fly = child(root, "fly");
        fly.put("allow_flight", empty || world.ALLOW_FLIGHT);
        fly.put("flying", empty);
        // PicoLimbo не принимает раздел fly без любого из трёх полей.
        fly.putIfAbsent("flying_speed", 0.05);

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
