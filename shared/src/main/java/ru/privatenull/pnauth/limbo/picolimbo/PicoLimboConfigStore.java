package ru.privatenull.pnauth.limbo.picolimbo;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.toml.TomlFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PicoLimboConfigStore {
    private static final ObjectMapper TOML = new ObjectMapper(new TomlFactory())
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private static final Pattern FORWARDING_KEY_PATTERN = Pattern.compile("(?i)forwarding\\.(method|secret)\\s*=.*");
    private static final Pattern ROOT_BIND_PATTERN = Pattern.compile("(?m)^\\s*bind\\s*=.*(?:\\R|$)");
    private static final Pattern SECTION_HEADER_PATTERN = Pattern.compile("^\\[[^\\]]+\\]$");
    private static final Pattern BOSS_BAR_DEFINED_PATTERN = Pattern.compile("(?i)^(\\[boss_bar\\]|boss_bar\\s*[=.])");
    private static final Pattern TITLE_DEFINED_PATTERN = Pattern.compile("(?i)^(\\[title\\]|title\\s*[=.])");
    private static final Pattern WELCOME_DEFINED_PATTERN = Pattern.compile("(?i)^welcome_message\\s*=");
    private static final Pattern ACTION_BAR_DEFINED_PATTERN = Pattern.compile("(?i)^action_bar\\s*=");

    public PicoLimboConfig load(Path file) throws IOException {
        if (Files.notExists(file)) {
            throw new IOException("Limbo config.toml is missing: " + file);
        }
        return TOML.readValue(file.toFile(), PicoLimboConfig.class);
    }

    public void prepareEmbedded(Path file) throws IOException {
        prepareEmbedded(file, null, 0);
    }

    public void prepareEmbedded(Path file, String host, int port) throws IOException {
        boolean synchronizeEndpoint = host != null && !host.isBlank() && port >= 1 && port <= 65535;
        String source = Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
        if (source.isEmpty() && !synchronizeEndpoint) {
            throw new IOException("Limbo config.toml is missing an endpoint: " + file);
        }
        if (source.isEmpty() && synchronizeEndpoint) {
            source = "# Managed by pnAuth; additional PicoLimbo settings may be added below.\n" + bindLine(host, port) + "\n";
        } else if (synchronizeEndpoint) {
            source = synchronizeBind(source, host, port);
        }
        List<String> retained = new ArrayList<>();
        boolean inForwardingSection = false;
        for (String line : source.split("\\R", -1)) {
            String trimmed = line.trim();
            if ("[forwarding]".equalsIgnoreCase(trimmed)) {
                inForwardingSection = true;
                continue;
            }
            if (inForwardingSection && trimmed.startsWith("[")) {
                inForwardingSection = false;
            }
            if (inForwardingSection) {
                continue;
            }
            if (FORWARDING_KEY_PATTERN.matcher(trimmed).matches()) {
                continue;
            }
            retained.add(line);
        }
        while (!retained.isEmpty() && retained.get(retained.size() - 1).isBlank()) {
            retained.remove(retained.size() - 1);
        }
        int insertAt = firstSectionIndex(retained);
        while (insertAt > 0 && retained.get(insertAt - 1).isBlank()) {
            retained.remove(insertAt - 1);
            insertAt--;
        }
        while (insertAt < retained.size() && retained.get(insertAt).isBlank()) {
            retained.remove(insertAt);
        }

        boolean inRoot = true;
        boolean hasBossBar = false;
        boolean hasTitle = false;
        boolean hasWelcome = false;
        boolean hasActionBar = false;
        boolean hasBoundaries = false;
        for (String line : retained) {
            String trimmed = line.trim();
            if (SECTION_HEADER_PATTERN.matcher(trimmed).matches()) {
                inRoot = false;
            }
            if (BOSS_BAR_DEFINED_PATTERN.matcher(trimmed).find()) {
                hasBossBar = true;
            }
            if (!trimmed.startsWith("#") && trimmed.contains("boundaries")) {
                hasBoundaries = true;
            }
            if (TITLE_DEFINED_PATTERN.matcher(trimmed).find()) {
                hasTitle = true;
            }
            if (inRoot && WELCOME_DEFINED_PATTERN.matcher(trimmed).find()) {
                hasWelcome = true;
            }
            if (inRoot && ACTION_BAR_DEFINED_PATTERN.matcher(trimmed).find()) {
                hasActionBar = true;
            }
        }
        List<String> appended = new ArrayList<>();
        if (!hasWelcome) {
            appended.add("welcome_message = ''");
        }
        if (!hasActionBar) {
            appended.add("action_bar = ''");
        }
        if (!hasBossBar) {
            appended.add("boss_bar.enabled = false");
        }
        if (!hasTitle) {
            appended.add("title.enabled = false");
        }
        // PicoLimbo сам пишет игроку «You have reached the bottom of the world» — возвращаем на место молча.
        if (insertAt > 0) {
            appended.add("");
        }
        appended.add("forwarding.method = 'NONE'");
        appended.add("forwarding.secret = ''");
        if (insertAt < retained.size() || !retained.isEmpty()) {
            appended.add("");
        }
        retained.addAll(insertAt, appended);
        if (!hasBoundaries) {
            silenceBoundaries(retained);
        }
        String updated = String.join(System.lineSeparator(), retained);
        if (!updated.equals(source)) {
            writeAtomically(file, updated);
        }
    }

    /** TOML не даёт объявить таблицу дважды, поэтому пишем в том виде, в каком в файле уже задан world. */
    private static void silenceBoundaries(List<String> lines) {
        List<String> keys = List.of("enabled = true", "min_y = -64", "teleport_message = ''");
        int world = lines.stream().map(String::trim).toList().indexOf("[world]");
        if (world >= 0) {
            lines.addAll(world + 1, keys.stream().map(key -> "boundaries." + key).toList());
        } else {
            // Своя таблица в конце: она уживается и с world.spawn_position выше, и с [world], дописанным ниже.
            if (!lines.isEmpty() && !lines.get(lines.size() - 1).isBlank()) {
                lines.add("");
            }
            lines.add("[world.boundaries]");
            lines.addAll(keys);
        }
    }

    private static int firstSectionIndex(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (SECTION_HEADER_PATTERN.matcher(lines.get(i).trim()).matches()) {
                return i;
            }
        }
        return lines.size();
    }

    private static String synchronizeBind(String source, String host, int port) {
        String bind = bindLine(host, port);
        Matcher matcher = ROOT_BIND_PATTERN.matcher(source);
        if (matcher.find()) {
            return matcher.replaceFirst(Matcher.quoteReplacement(bind + System.lineSeparator()));
        }
        return bind + System.lineSeparator() + source;
    }

    private static String bindLine(String host, int port) {
        return "bind = \"" + host.replace("\\", "\\\\").replace("\"", "\\\"") + ":" + port + "\"";
    }

    private static void writeAtomically(Path file, String contents) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temporary = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, contents, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
