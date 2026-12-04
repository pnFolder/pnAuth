package ru.privatenull.pnauth.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Файлы настроек читает человек: у каждой настройки есть объяснение, у каждого файла — одинаковая шапка. */
class ConfigStyleTest {
    private static final Path FILES = Path.of("src/main/java/ru/privatenull/pnauth/config/files");
    private static final Pattern SETTING = Pattern.compile("^\\s+public (?!static )[\\w<>, ]+ \\w+( =.*|;)$");

    @Test
    void everySettingIsExplained() throws IOException {
        List<String> broken = new ArrayList<>();
        try (Stream<Path> files = Files.list(FILES)) {
            for (Path file : files.toList()) {
                check(file, broken);
            }
        }
        assertTrue(broken.isEmpty(), "Настройки без объяснения (docs/code-style.md):\n" + String.join("\n", broken));
    }

    private static void check(Path file, List<String> broken) throws IOException {
        String name = file.getFileName().toString();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.stream().noneMatch(line -> line.contains("Изменили файл"))) {
            broken.add(name + ": в шапке не сказано, как применить изменения");
        }
        boolean explained = false;
        boolean inComment = false;
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            String trimmed = line.trim();
            if (trimmed.startsWith("@ConfigComment")) {
                explained = true;
                inComment = trimmed.endsWith("{");
            } else if (inComment) {
                inComment = !trimmed.equals("})");
            } else if (SETTING.matcher(line).matches()) {
                // Поля команды объяснены один раз в шапке commands.yml, а не у каждой команды.
                explained = explained || name.equals("CommandsFile.java") && line.startsWith("        public ");
                if (!explained) {
                    broken.add(name + ":" + (index + 1) + ": " + trimmed);
                }
                explained = false;
            } else if (!trimmed.startsWith("@")) {
                explained = false;
            }
        }
    }
}
