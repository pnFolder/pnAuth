package ru.privatenull.pnauth.scout;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Файлы: JSON (список, объект с игроками, по документу на строку — как mongoexport), CSV с заголовком, YAML.
 * Так читается выгрузка из любой базы. Папка с YAML «по файлу на игрока» — одна таблица.
 */
record FileSource(Path path) implements ScoutSource {
    @Override
    public List<Table> tables(int sample) {
        return load().entrySet().stream().map(entry -> Documents.table(entry.getKey(), entry.getValue(), sample)).toList();
    }

    @Override
    public void each(String table, Consumer<Map<String, String>> row) {
        load().getOrDefault(table, List.of()).forEach(row);
    }

    static boolean readable(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".json") || name.endsWith(".jsonl") || name.endsWith(".csv") || yaml(name);
    }

    private static boolean yaml(String name) {
        return name.endsWith(".yml") || name.endsWith(".yaml");
    }

    private Map<String, List<Map<String, String>>> load() {
        Map<String, List<Map<String, String>>> tables = new LinkedHashMap<>();
        if (Files.isRegularFile(path)) {
            tables.put(path.getFileName().toString(), read(path));
            return tables;
        }
        try (Stream<Path> files = Files.walk(path, 2)) {
            for (Path file : files.filter(Files::isRegularFile).filter(FileSource::readable).sorted().toList()) {
                List<Map<String, String>> rows = read(file);
                // Файл с одним игроком — строка таблицы своей папки.
                boolean single = yaml(file.getFileName().toString().toLowerCase(Locale.ROOT)) && rows.size() == 1;
                String table = (single ? file.getParent() : file).getFileName().toString();
                tables.computeIfAbsent(table, ignored -> new ArrayList<>()).addAll(rows);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        return tables;
    }

    private static List<Map<String, String>> read(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (name.endsWith(".csv")) {
                return csv(text);
            }
            if (yaml(name)) {
                // SafeConstructor: чужой файл не должен создавать объекты Java.
                Object document = new Yaml(new SafeConstructor(new LoaderOptions())).load(text);
                return rows(document, file);
            }
            ObjectMapper json = new ObjectMapper();
            String start = text.stripLeading();
            if (name.endsWith(".jsonl") || start.startsWith("{") && start.indexOf('\n') > 0
                    && start.substring(0, start.indexOf('\n')).strip().endsWith("}")) {
                List<Map<String, String>> rows = new ArrayList<>();
                for (String line : text.split("\n")) {
                    if (!line.isBlank()) {
                        rows.add(Documents.flat(json.readValue(line, Map.class)));
                    }
                }
                return rows;
            }
            return rows(json.readValue(text, Object.class), file);
        } catch (IOException | RuntimeException broken) {
            // Содержимое файла в сообщение не берём: там могут быть хеши.
            throw new IllegalStateException(file.getFileName() + ": " + broken.getClass().getSimpleName());
        }
    }

    /** Список игроков, объект «ключ → игрок» или один игрок; ключ и имя файла тоже становятся столбцами. */
    private static List<Map<String, String>> rows(Object document, Path file) {
        List<Map<String, String>> rows = new ArrayList<>();
        if (document instanceof List<?> list) {
            list.stream().filter(Map.class::isInstance).forEach(entry -> rows.add(Documents.flat((Map<?, ?>) entry)));
        } else if (document instanceof Map<?, ?> map && !map.isEmpty()) {
            if (map.size() == 1 && map.values().iterator().next() instanceof List<?> wrapped) {
                return rows(wrapped, file);
            }
            if (map.values().stream().allMatch(Map.class::isInstance)) {
                map.forEach((key, value) -> {
                    Map<String, String> row = new LinkedHashMap<>();
                    row.put("_key", String.valueOf(key));
                    row.putAll(Documents.flat((Map<?, ?>) value));
                    rows.add(row);
                });
            } else {
                Map<String, String> row = new LinkedHashMap<>();
                row.put("_file", file.getFileName().toString().replaceFirst("[.][^.]+$", ""));
                row.putAll(Documents.flat(map));
                rows.add(row);
            }
        }
        return rows;
    }

    private static List<Map<String, String>> csv(String text) {
        List<List<String>> lines = new ArrayList<>();
        String header = text.lines().findFirst().orElse("");
        char delimiter = header.indexOf(';') >= 0 ? ';' : header.indexOf('\t') >= 0 ? '\t' : ',';
        List<String> line = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    value.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == delimiter || c == '\n') {
                line.add(value.toString());
                value.setLength(0);
                if (c == '\n') {
                    lines.add(line);
                    line = new ArrayList<>();
                }
            } else if (c != '\r' && c != '\uFEFF') {
                value.append(c);
            }
        }
        if (value.length() > 0 || !line.isEmpty()) {
            line.add(value.toString());
            lines.add(line);
        }
        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            Map<String, String> row = new LinkedHashMap<>();
            for (int j = 0; j < lines.get(0).size() && j < lines.get(i).size(); j++) {
                row.put(lines.get(0).get(j).strip(), lines.get(i).get(j));
            }
            rows.add(row);
        }
        return rows;
    }
}
