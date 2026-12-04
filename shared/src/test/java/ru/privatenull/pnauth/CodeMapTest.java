package ru.privatenull.pnauth;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** У каждого пакета есть строка в docs/code-map.md. */
class CodeMapTest {
    @Test
    void everyPackageIsDescribed() throws IOException {
        String map = Files.readString(Path.of("..", "docs", "code-map.md"), StandardCharsets.UTF_8);
        List<String> broken = new ArrayList<>();
        for (String module : List.of("shared", "velocity", "bungeecord", "paper", "hub", "plugin")) {
            Path root = Path.of("..", module, "src/main/java/ru/privatenull/pnauth");
            try (Stream<Path> folders = Files.walk(root).filter(Files::isDirectory)) {
                for (Path folder : folders.toList()) {
                    try (Stream<Path> files = Files.list(folder)) {
                        if (files.noneMatch(file -> file.toString().endsWith(".java"))) {
                            continue;
                        }
                    }
                    String name = root.relativize(folder).toString().replace(java.io.File.separatorChar, '.').replace('/', '.');
                    if (!map.contains("| `" + name + "` |")) {
                        broken.add(module + ": " + name);
                    }
                }
            }
        }
        assertTrue(broken.isEmpty(), "Добавьте пакет в docs/code-map.md: " + broken);
    }
}
