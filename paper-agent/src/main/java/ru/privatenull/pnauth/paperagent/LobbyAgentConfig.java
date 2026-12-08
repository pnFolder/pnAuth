package ru.privatenull.pnauth.paperagent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Настройки, которые передаёт запускающий код через {@code -D} при старте JVM — отдельного файла
 * настроек агент не читает, это внутренний протокол между ним и {@code PaperLimboProvider}.
 */
final class LobbyAgentConfig {
    private static final String PREFIX = "pnauth.lobby.";

    private final Path schematic;
    private final long ownerProcessPid;
    private final String time;
    private final boolean weather;
    private final List<String> bookPages;

    LobbyAgentConfig(Path schematic, long ownerProcessPid, String time, boolean weather, List<String> bookPages) {
        this.schematic = schematic;
        this.ownerProcessPid = ownerProcessPid;
        this.time = time;
        this.weather = weather;
        this.bookPages = bookPages;
    }

    static LobbyAgentConfig fromSystemProperties() {
        String schematicPath = System.getProperty(PREFIX + "schematic", "").trim();
        return new LobbyAgentConfig(
            schematicPath.isEmpty() ? null : Paths.get(schematicPath),
            Long.parseLong(System.getProperty(PREFIX + "owner-pid", "-1")),
            System.getProperty(PREFIX + "time", "day"),
            Boolean.parseBoolean(System.getProperty(PREFIX + "weather", "false")),
            decodePages(System.getProperty(PREFIX + "book", "")));
    }

    /** Страницы приходят как base64 (UTF-8) через запятую: так в аргументе JVM не бывает лишних символов. */
    static List<String> decodePages(String value) {
        List<String> pages = new ArrayList<>();
        for (String part : value.split(",")) {
            if (!part.trim().isEmpty()) {
                pages.add(new String(Base64.getUrlDecoder().decode(part.trim()), StandardCharsets.UTF_8));
            }
        }
        return pages;
    }

    /** Обратное к {@link #decodePages}: так страницы упаковывает {@code PaperLimboProvider}. */
    static String encodePages(List<String> pages) {
        List<String> encoded = new ArrayList<>();
        for (String page : pages) {
            encoded.add(Base64.getUrlEncoder().withoutPadding().encodeToString(page.getBytes(StandardCharsets.UTF_8)));
        }
        return String.join(",", encoded);
    }

    Path schematic() {
        return schematic;
    }

    long ownerProcessPid() {
        return ownerProcessPid;
    }

    String time() {
        return time;
    }

    boolean weather() {
        return weather;
    }

    /** Страницы книги-инструкции; пусто — книги нет. */
    List<String> bookPages() {
        return bookPages;
    }
}
