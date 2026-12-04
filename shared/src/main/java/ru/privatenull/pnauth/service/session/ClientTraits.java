package ru.privatenull.pnauth.service.session;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Признаки клиента: что сообщает платформа, как они хранятся и сравниваются. */
public final class ClientTraits {
    public static final String VERSION = "version";
    public static final String BRAND = "brand";
    public static final String LANGUAGE = "language";
    public static final String VIEW_DISTANCE = "view-distance";
    public static final String MAIN_HAND = "main-hand";
    public static final String SKIN_PARTS = "skin-parts";
    public static final String ADDRESS = "address";

    private ClientTraits() {
    }

    /** Добавляет признак, если платформа его знает; чего нет в её API, то просто пропускается. */
    public static void put(Map<String, String> traits, String name, Supplier<?> value) {
        try {
            Object found = value.get();
            if (found != null && !found.toString().isBlank()) {
                traits.put(name, found.toString().replace('\n', ' ').replace('\r', ' '));
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Старое ядро без этого метода.
        }
    }

    static String encode(Map<String, String> traits) {
        StringBuilder text = new StringBuilder();
        traits.forEach((name, value) -> text.append(name).append('=').append(value).append('\n'));
        return text.toString();
    }

    static Map<String, String> decode(String text) {
        Map<String, String> traits = new LinkedHashMap<>();
        for (String line : text.split("\n")) {
            int split = line.indexOf('=');
            if (split > 0) {
                traits.put(line.substring(0, split), line.substring(split + 1));
            }
        }
        return traits;
    }

    /**
     * Несовпавшие признаки из выбранных. Признак, которого нет ни там, ни тут, не сравнивается.
     * Если сравнить нечего, возвращает все выбранные: доверять не на чем.
     */
    static List<String> differences(Set<String> selected, Map<String, String> saved, Map<String, String> current) {
        List<String> different = new ArrayList<>();
        int compared = 0;
        for (String name : selected) {
            String before = saved.get(name);
            String now = current.get(name);
            if (before == null && now == null) {
                continue;
            }
            compared++;
            if (before == null || !before.equals(now)) {
                different.add(name);
            }
        }
        return compared == 0 ? new ArrayList<>(selected) : different;
    }
}
