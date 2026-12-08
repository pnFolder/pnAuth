package ru.privatenull.pnauth.paperagent;

import java.nio.file.Path;

/**
 * Настройки, которые передаёт запускающий код через {@code -D} при старте JVM — отдельного файла
 * настроек агент не читает, это внутренний протокол между ним и {@code PaperLimboProvider}.
 */
record LobbyAgentConfig(Path schematic, long ownerProcessPid, String time, boolean weather, boolean book) {
    private static final String PREFIX = "pnauth.lobby.";

    static LobbyAgentConfig fromSystemProperties() {
        String schematicPath = System.getProperty(PREFIX + "schematic", "");
        return new LobbyAgentConfig(
            schematicPath.isBlank() ? null : Path.of(schematicPath),
            Long.parseLong(System.getProperty(PREFIX + "owner-pid", "-1")),
            System.getProperty(PREFIX + "time", "day"),
            Boolean.parseBoolean(System.getProperty(PREFIX + "weather", "false")),
            Boolean.parseBoolean(System.getProperty(PREFIX + "book", "false"))
        );
    }
}
