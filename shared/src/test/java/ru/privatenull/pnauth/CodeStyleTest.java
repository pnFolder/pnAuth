package ru.privatenull.pnauth;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Правила из docs/code-style.md, которые проверяются сами. */
class CodeStyleTest {
    private static final int MAX_LINE = 160;
    private static final int MAX_FILE = 600;
    private static final Pattern INLINE_NAME = Pattern.compile("(?<![\\w.])ru\\.privatenull\\.pnauth\\.(?:[a-z0-9_]+\\.)*[A-Z]");
    private static final Pattern TEXT = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|//.*");

    /** Файлы, которые ещё ждут разбора. Расти им нельзя; разобрали — уберите строку. */
    private static final Map<String, Integer> TOO_BIG = Map.ofEntries(
        Map.entry("ChatBot.java", 1200),
        Map.entry("DefaultVerificationService.java", 1110),
        Map.entry("AuthUiCoordinator.java", 1000),
        Map.entry("AuthConfig.java", 870),
        Map.entry("JdbcAuthRepository.java", 820),
        Map.entry("ConfigRelayout.java", 755),
        Map.entry("AuthService.java", 745),
        Map.entry("AuthDeadlines.java", 705),
        Map.entry("ProxyTunnelBridge.java", 700),
        Map.entry("HttpSettings.java", 690),
        Map.entry("AuthDisplay.java", 615));

    @Test
    void sourcesFollowTheRules() throws IOException {
        List<String> broken = new ArrayList<>();
        Path root = Path.of("..");
        for (String module : List.of("shared", "velocity", "bungeecord", "paper", "hub", "plugin")) {
            Path sources = root.resolve(module).resolve("src/main/java");
            if (!Files.isDirectory(sources)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(sources)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    check(file, broken);
                }
            }
        }
        assertTrue(broken.isEmpty(), "Нарушения docs/code-style.md:\n" + String.join("\n", broken));
    }

    private static void check(Path file, List<String> broken) throws IOException {
        String name = file.getFileName().toString();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        int limit = TOO_BIG.getOrDefault(name, MAX_FILE);
        if (lines.size() > limit && !name.equals("Messages.java")) {
            broken.add(name + ": " + lines.size() + " строк, можно " + limit);
        }
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            String where = name + ":" + (index + 1);
            String trimmed = line.trim();
            if (line.indexOf('\t') >= 0) {
                broken.add(where + ": табуляция");
            }
            if (line.length() > MAX_LINE && !trimmed.startsWith("import ") && line.indexOf('"') < 0) {
                broken.add(where + ": строка длиннее " + MAX_LINE);
            }
            if (trimmed.startsWith("import ") || trimmed.startsWith("package ") || trimmed.startsWith("*")
                || trimmed.startsWith("/*")) {
                continue;
            }
            if (INLINE_NAME.matcher(TEXT.matcher(line).replaceAll("")).find()) {
                broken.add(where + ": полное имя класса вместо import");
            }
        }
    }
}
