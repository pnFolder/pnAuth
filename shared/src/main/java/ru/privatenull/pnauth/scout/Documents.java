package ru.privatenull.pnauth.scout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Документы с вложенными полями (JSON, YAML, MongoDB) в строки «столбец → текст». */
final class Documents {
    private Documents() {
    }

    /** Вложенное поле становится столбцом {@code password.hash}; списки Следопыту не нужны. */
    static Map<String, String> flat(Map<?, ?> document) {
        Map<String, String> row = new LinkedHashMap<>();
        put(row, "", document, 0);
        return row;
    }

    private static void put(Map<String, String> row, String prefix, Map<?, ?> document, int depth) {
        document.forEach((key, value) -> {
            String name = prefix + key;
            if (value instanceof Map<?, ?> inner) {
                // Выгрузка MongoDB: {"$oid": "..."}, {"$date": ...}, {"$numberLong": "..."}.
                Object wrapped = inner.size() == 1 ? firstWrapped(inner) : null;
                if (wrapped instanceof Map<?, ?> deeper) {
                    wrapped = firstWrapped(deeper);
                }
                if (wrapped != null) {
                    row.put(name, String.valueOf(wrapped));
                } else if (depth < 3) {
                    put(row, name + ".", inner, depth + 1);
                }
            } else if (value instanceof java.util.Date date) {
                row.put(name, String.valueOf(date.getTime()));
            } else if (value != null && !(value instanceof Iterable<?>)) {
                row.put(name, String.valueOf(value));
            }
        });
    }

    private static Object firstWrapped(Map<?, ?> value) {
        Map.Entry<?, ?> only = value.entrySet().iterator().next();
        return String.valueOf(only.getKey()).startsWith("$") ? only.getValue() : null;
    }

    static ScoutSource.Table table(String name, List<Map<String, String>> rows, int sample) {
        Set<String> columns = new LinkedHashSet<>();
        List<Map<String, String>> first = new ArrayList<>(rows.subList(0, Math.min(sample, rows.size())));
        first.forEach(row -> columns.addAll(row.keySet()));
        return new ScoutSource.Table(name, List.copyOf(columns), first);
    }
}
