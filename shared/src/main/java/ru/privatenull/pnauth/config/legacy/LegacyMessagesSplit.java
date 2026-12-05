package ru.privatenull.pnauth.config.legacy;

import ru.privatenull.pnauth.config.texts.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.config.texts.MessageLayout;
import java.util.stream.Collectors;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Переносит изменённые тексты из старых {@code messages/messages_<язык>.yml} в секцию {@code texts:} config.yml,
 * откуда их раскладывает по {@code texts/} {@link ConfigRelayout}.
 *
 * <p>Переезжают только тексты, которые владелец сервера менял: совпадающие со встроенными не нужны,
 * их и так добавит pnLibrary. Тексты старых сборок, которые pnAuth всё равно заменил бы новыми, пропускаются.
 * Старые файлы остаются рядом с расширением {@link #BACKUP_SUFFIX}.
 */
public final class LegacyMessagesSplit {
    public static final String BACKUP_SUFFIX = ".moved-to-texts";

    /** Карточки, которые прошлые сборки хранили без строк «↳»: такие pnAuth заменяет новыми. */
    private static final Set<String> CARDS = Set.of(
        "welcome.unregistered", "welcome.unauthenticated", "auth.registered", "auth.wrong-password",
        "auth.passwords-mismatch", "auth.password-format", "auth.locked", "reminder.urgent");

    private LegacyMessagesSplit() {
    }

    /** Язык из config.yml (ru или en), до загрузки остальных файлов. */
    static String readLocale(Path configFile) {
        try {
            if (Files.isRegularFile(configFile)) {
                Object parsed = SafeYaml.create().load(Files.readString(configFile));
                if (parsed instanceof Map<?, ?> map && map.get("locale") != null) {
                    return normalizeLocale(String.valueOf(map.get("locale")));
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Сломанный config.yml покажет обычная загрузка.
        }
        return "ru";
    }

    /** Возвращает файлы настроек, куда перенесены тексты; пустой список — переносить нечего. */
    public static List<String> run(Path folder, String locale) throws IOException {
        Path messagesFolder = folder.resolve("messages");
        if (!Files.isDirectory(messagesFolder)) {
            return List.of();
        }
        List<Path> oldFiles = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(messagesFolder, "messages_*.yml")) {
            files.forEach(oldFiles::add);
        }
        if (oldFiles.isEmpty()) {
            return List.of();
        }
        String language = normalizeLocale(locale);
        Path current = messagesFolder.resolve("messages_" + language + ".yml");
        Set<String> targets = new TreeSet<>();
        if (Files.isRegularFile(current)) {
            Map<String, Object> changed = changed(read(current), language);
            if (!changed.isEmpty()) {
                // Изменённые тексты кладутся в секцию texts старого config.yml; оттуда их разносит ConfigRelayout.
                Path target = folder.resolve(LegacyConfigSplit.OLD_MAIN);
                Map<String, Object> content = LegacyConfigSplit.read(target);
                Map<String, Object> texts = new LinkedHashMap<>();
                if (content.get("texts") instanceof Map<?, ?> existing) {
                    texts.putAll(LegacyConfigSplit.copy(existing));
                }
                changed.forEach(texts::putIfAbsent);
                content.put("texts", texts);
                LegacyConfigSplit.atomicWrite(target, LegacyConfigSplit.dumper().dump(content));
                targets.add(LegacyConfigSplit.OLD_MAIN);
            }
        }
        for (Path old : oldFiles) {
            Path backup = old.resolveSibling(old.getFileName() + BACKUP_SUFFIX);
            Files.move(old, backup, StandardCopyOption.REPLACE_EXISTING);
        }
        if (targets.isEmpty()) {
            targets.add("—");
        }
        return List.copyOf(targets);
    }

    /** Тексты старого файла, которые отличаются от встроенных на обоих языках. */
    public static Map<String, Object> changed(Map<String, Object> oldFile, String locale) {
        Map<String, Object> flat = new LinkedHashMap<>();
        flatten("", oldFile, flat);
        Map<String, Object> mine = normalized(AuthMessagesYamlConfig.forLocale(locale).toFlatMap());
        Map<String, Object> other = normalized(AuthMessagesYamlConfig.forLocale("ru".equals(locale) ? "en" : "ru").toFlatMap());
        Map<String, Object> result = new LinkedHashMap<>();
        boolean oldLinks = flat.get("link.code") instanceof String code && !code.contains("{service}");
        for (Map.Entry<String, Object> entry : flat.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            Object builtIn = mine.get(key);
            if (builtIn == null || value == null || same(value, builtIn) || same(value, other.get(key))) {
                continue;
            }
            if (outdated(key, value, builtIn, oldLinks)) {
                continue;
            }
            result.put(key, value);
        }
        return result;
    }

    /** Старые файлы хранили текст без меток действий: сравнивается сам текст. */
    private static boolean same(Object old, Object builtIn) {
        return builtIn != null && plain(old).equals(plain(builtIn));
    }

    /** Текст без строк {@code [ghast]} и меток {@code [message]}. */
    public static String plain(Object value) {
        String joined = value instanceof List<?> lines
            ? lines.stream().map(String::valueOf).collect(Collectors.joining("\n"))
            : String.valueOf(value);
        return joined.lines().filter(line -> !line.startsWith("[ghast]"))
            .map(line -> line.startsWith("[message]") ? line.substring("[message]".length()).replaceFirst("^ ", "") : line)
            .collect(Collectors.joining("\n")).stripTrailing();
    }

    private static boolean outdated(String key, Object value, Object builtIn, boolean oldLinks) {
        String text = String.valueOf(value);
        if (CARDS.contains(key) && String.valueOf(builtIn).contains("↳") && !text.contains("↳")) {
            return true;
        }
        if (key.startsWith("view.to-") && !text.contains("ЛКМ") && !text.contains("LMB")) {
            return true;
        }
        if ("admin.usage".equals(key) && !text.contains("alerts|unlock")) {
            return true;
        }
        return oldLinks && key.startsWith("link.");
    }

    private static Map<String, Object> normalized(Map<String, Object> flat) {
        Map<String, Object> result = new LinkedHashMap<>();
        flat.forEach((key, value) -> result.put(MessageLayout.norm(key), value));
        return result;
    }

    private static void flatten(String prefix, Map<?, ?> source, Map<String, Object> target) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            String key = prefix.isEmpty() ? String.valueOf(entry.getKey()) : prefix + "." + entry.getKey();
            if (entry.getValue() instanceof Map<?, ?> nested) {
                flatten(key, nested, target);
            } else {
                target.put(MessageLayout.renamed(key), entry.getValue());
            }
        }
    }

    private static Map<String, Object> read(Path file) throws IOException {
        return LegacyConfigSplit.read(file);
    }

    private static String normalizeLocale(String value) {
        String locale = value == null ? "ru" : value.trim().toLowerCase(Locale.ROOT);
        return "en".equals(locale) ? "en" : "ru";
    }
}
