package ru.privatenull.pnauth.paperagent;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Настройки лобби: их пишет в {@code plugins/pnAuthLobbyAgent/config.yml} сам pnAuth при каждом запуске встроенного
 * сервера (из {@code config.yml → limbo}), поэтому править файл руками бессмысленно — правки пропадут.
 */
final class LobbyAgentConfig {
    static final String FILE = "config.yml";

    private final long ownerProcessPid;
    private final String time;
    private final boolean lockTime;
    private final boolean weather;
    private final double spawnX;
    private final double spawnY;
    private final double spawnZ;
    private final float spawnYaw;
    private final float spawnPitch;
    private final Path schematic;
    private final List<String> bookPages;

    LobbyAgentConfig(long ownerProcessPid, String time, boolean lockTime, boolean weather, double[] spawn,
                     float yaw, float pitch, Path schematic, List<String> bookPages) {
        this.ownerProcessPid = ownerProcessPid;
        this.time = time;
        this.lockTime = lockTime;
        this.weather = weather;
        this.spawnX = spawn[0];
        this.spawnY = spawn[1];
        this.spawnZ = spawn[2];
        this.spawnYaw = yaw;
        this.spawnPitch = pitch;
        this.schematic = schematic;
        this.bookPages = bookPages;
    }

    /** Читает файл; чего нет — берётся то же, что по умолчанию в {@code config.yml → limbo}. */
    static LobbyAgentConfig load(File file) {
        return from(YamlConfiguration.loadConfiguration(file));
    }

    static LobbyAgentConfig from(YamlConfiguration yaml) {
        String schematicPath = yaml.getString("schematic", "").trim();
        List<String> pages = new ArrayList<>();
        for (String page : yaml.getStringList("book")) {
            if (page != null && !page.trim().isEmpty()) {
                pages.add(page);
            }
        }
        return new LobbyAgentConfig(
            yaml.getLong("owner-pid", -1L),
            yaml.getString("time", "day"),
            yaml.getBoolean("lock-time", true),
            yaml.getBoolean("weather", false),
            new double[] {yaml.getDouble("spawn.x", 0.5), yaml.getDouble("spawn.y", 64.0), yaml.getDouble("spawn.z", 0.5)},
            (float) yaml.getDouble("spawn.yaw", 0.0),
            (float) yaml.getDouble("spawn.pitch", 0.0),
            schematicPath.isEmpty() ? null : Paths.get(schematicPath),
            pages);
    }

    long ownerProcessPid() {
        return ownerProcessPid;
    }

    /** {@code day}, {@code noon}, {@code night}, {@code midnight} или число тиков. */
    String time() {
        return time;
    }

    boolean lockTime() {
        return lockTime;
    }

    boolean weather() {
        return weather;
    }

    double spawnX() {
        return spawnX;
    }

    double spawnY() {
        return spawnY;
    }

    double spawnZ() {
        return spawnZ;
    }

    float spawnYaw() {
        return spawnYaw;
    }

    float spawnPitch() {
        return spawnPitch;
    }

    /** Файл схематики; {@code null} — без схематики. */
    Path schematic() {
        return schematic;
    }

    /** Страницы книги-инструкции; пусто — книги нет. */
    List<String> bookPages() {
        return bookPages;
    }
}
