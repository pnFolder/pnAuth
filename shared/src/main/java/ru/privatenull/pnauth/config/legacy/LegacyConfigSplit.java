package ru.privatenull.pnauth.config.legacy;

import java.util.Locale;
import java.nio.charset.StandardCharsets;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import ru.privatenull.pnauth.config.yaml.SafeYaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Set;
import java.util.HashSet;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.LinkedHashSet;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.representer.Representer;
import ru.privatenull.pnauth.command.UiCommand;

/**
 * Раскладывает секции старого единого {@code config.yml} по отдельным файлам из {@link ConfigLayout}.
 *
 * <p>Перед первой правкой сохраняет копию {@code config.yml.before-split}. Если файл части уже есть,
 * значения из config.yml дописываются в него поверх: секция, вставленная в config.yml, считается новее.
 * Сломанный YAML не трогает — ошибку покажет обычная загрузка.
 */
public final class LegacyConfigSplit {
    public static final String BACKUP = "config.yml.before-split";

    /** Файл раскладки до 2026-12 и секция единого config.yml 1.3.3, из которой он брался. */
    record OldPart(String file, String legacySection, String description) {
    }

    static final String OLD_MAIN = "config.yml";

    public static final List<OldPart> OLD_PARTS = List.of(
        new OldPart("database.yml", "database", "база данных"),
        new OldPart("system/formats.yml", "formats", "вид дат, длительностей и списков"),
        new OldPart("commands.yml", "commands", "алиасы, кулдауны и права команд, ярлыки"),
        new OldPart("network/proxy.yml", "network", "прокси для ботов и внешних сервисов"),
        new OldPart("system/logs.yml", "journal", "журналы регистраций, входов и смен пароля"),
        new OldPart("system/admin.yml", "admin-texts", "тексты админ-команд, уведомлений и перезагрузки"),
        new OldPart("messengers/link.yml", "links", "напоминание о привязке и серверы только с привязкой"),
        new OldPart("servers.yml", "servers", "auth- и backend-серверы"),
        new OldPart("network/limbo.yml", "limbo", "встроенный Limbo"),
        new OldPart("network/cluster.yml", "cluster", "сеть из нескольких прокси, Redis, Hub"),
        new OldPart("security/password.yml", "security.password", "длина пароля"),
        new OldPart("security/login.yml", "security.login", "попытки входа, баны и задержка перезахода"),
        new OldPart("security/hashing.yml", "security.hashing", "хеширование паролей"),
        new OldPart("security/accounts.yml", "limits", "аккаунты на один IP"),
        new OldPart("security/nickname.yml", "validation", "проверка ника"),
        new OldPart("methods/session.yml", "features.session", "сессии и время на вход"),
        new OldPart("methods/premium.yml", "features.premium", "вход лицензии без пароля"),
        new OldPart("methods/totp.yml", "features.totp", "2FA через приложение"),
        new OldPart("methods/captcha.yml", "features.captcha", "captcha перед паролем")
    );


    private LegacyConfigSplit() {
    }

    /** Возвращает файлы, в которые что-то перенесено; пустой список — переносить было нечего. */
    public static List<String> run(Path configFile) throws IOException {
        if (!Files.isRegularFile(configFile)) {
            return List.of();
        }
        Object parsed;
        try {
            parsed = SafeYaml.create().load(Files.readString(configFile));
        } catch (RuntimeException brokenYaml) {
            return List.of();
        }
        if (!(parsed instanceof Map<?, ?> rawRoot)) {
            return List.of();
        }
        Map<String, Object> root = copy(rawRoot);
        Path folder = configFile.toAbsolutePath().getParent();
        List<String> moved = new ArrayList<>();
        Map<Path, Map<String, Object>> writes = new LinkedHashMap<>();
        for (OldPart part : OLD_PARTS) {
            Object section = take(root, part.legacySection());
            if (!(section instanceof Map<?, ?> values)) {
                continue;
            }
            Map<String, Object> content = copy(values);
            if ("servers".equals(part.legacySection())) {
                migrateLegacyServers(content);
            }
            Path target = folder.resolve(part.file());
            writes.put(target, merge(read(target), content));
            moved.add(part.file());
        }
        if (moved.isEmpty()) {
            return List.of();
        }
        Path backup = folder.resolve(BACKUP);
        if (!Files.exists(backup)) {
            Files.copy(configFile, backup, StandardCopyOption.COPY_ATTRIBUTES);
        }
        Yaml yaml = dumper();
        for (Map.Entry<Path, Map<String, Object>> write : writes.entrySet()) {
            Files.createDirectories(write.getKey().getParent());
            atomicWrite(write.getKey(), yaml.dump(write.getValue()));
        }
        atomicWrite(configFile, root.isEmpty() ? "" : yaml.dump(root));
        return moved;
    }

    /** Заменяет в текстах файлов настроек клики по прежней служебной команде на новую. */
    public static void renameUiCommand(Path folder) throws IOException {
        for (OldPart part : OLD_PARTS) {
            rewrite(folder.resolve(part.file()));
        }
        rewrite(folder.resolve(OLD_MAIN));
    }

    private static void rewrite(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return;
        }
        String text = Files.readString(file);
        String updated = text.replace("/pnauthui ", "/" + UiCommand.NAME + " ")
            .replace("/authmenu ", "/" + UiCommand.NAME + " ");
        if (!updated.equals(text)) {
            atomicWrite(file, updated);
        }
    }

    /**
     * Переводит старый формат {@code network/proxy.yml} ({@code proxy-for} / {@code service-proxies})
     * в единый понятный блок {@code services}.
     */
    public static void migrateNetwork(Path networkFile) throws IOException {
        if (networkFile == null || !Files.isRegularFile(networkFile)) {
            return;
        }
        Map<String, Object> root = read(networkFile);
        boolean hasLegacy = root.containsKey("proxy-for") || root.containsKey("service-proxies");
        if (!hasLegacy || root.containsKey("services")) {
            return;
        }
        Set<String> enabled = new LinkedHashSet<>();
        Object rawFor = root.remove("proxy-for");
        if (rawFor instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    enabled.add(String.valueOf(item).trim().toLowerCase(Locale.ROOT));
                }
            }
        } else {
            enabled.addAll(List.of("telegram", "discord", "leak-check", "downloads"));
        }
        Map<String, String> overrides = new LinkedHashMap<>();
        Object rawOverrides = root.remove("service-proxies");
        if (rawOverrides instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    String key = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.ROOT);
                    String val = entry.getValue() != null ? String.valueOf(entry.getValue()).trim() : "";
                    overrides.put(key, val.isEmpty() || "none".equalsIgnoreCase(val) || "direct".equalsIgnoreCase(val) ? "false" : val);
                }
            }
        }
        Map<String, String> services = new LinkedHashMap<>();
        for (String service : List.of("telegram", "discord", "vk", "leak-check", "hub", "downloads")) {
            if (overrides.containsKey(service)) {
                services.put(service, overrides.get(service));
            } else {
                services.put(service, enabled.contains(service) ? "true" : "false");
            }
        }
        root.put("services", services);
        atomicWrite(networkFile, dumper().dump(root));
    }

    /** Вынимает секцию по пути через точку и убирает опустевших родителей. */
    private static Object take(Map<String, Object> root, String path) {
        String[] keys = path.split("\\.");
        Map<String, Object> parent = root;
        List<Map<String, Object>> chain = new ArrayList<>();
        for (int i = 0; i < keys.length - 1; i++) {
            Object next = parent.get(keys[i]);
            if (!(next instanceof Map<?, ?>)) {
                return null;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> child = (Map<String, Object>) next;
            chain.add(parent);
            parent = child;
        }
        Object value = parent.remove(keys[keys.length - 1]);
        for (int i = chain.size() - 1; i >= 0; i--) {
            Map<String, Object> owner = chain.get(i);
            Object child = owner.get(keys[i]);
            if (child instanceof Map<?, ?> map && map.isEmpty()) {
                owner.remove(keys[i]);
            }
        }
        return value;
    }

    public static Map<String, Object> read(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return new LinkedHashMap<>();
        }
        try {
            Object parsed = SafeYaml.create().load(Files.readString(file));
            return parsed instanceof Map<?, ?> map ? copy(map) : new LinkedHashMap<>();
        } catch (RuntimeException brokenYaml) {
            return new LinkedHashMap<>();
        }
    }

    /** Значения {@code top} поверх {@code base}, вложенные секции сливаются. */
    static Map<String, Object> merge(Map<String, Object> base, Map<String, Object> top) {
        Map<String, Object> result = new LinkedHashMap<>(base);
        for (Map.Entry<String, Object> entry : top.entrySet()) {
            Object old = result.get(entry.getKey());
            if (old instanceof Map<?, ?> oldMap && entry.getValue() instanceof Map<?, ?> newMap) {
                result.put(entry.getKey(), merge(copy(oldMap), copy(newMap)));
            } else {
                result.put(entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    static Map<String, Object> copy(Map<?, ?> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            Object value = entry.getValue();
            result.put(String.valueOf(entry.getKey()), value instanceof Map<?, ?> map ? copy(map) : value);
        }
        return result;
    }

    static Yaml dumper() {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setIndent(2);
        options.setIndicatorIndent(2);
        options.setIndentWithIndicator(true);
        options.setAllowUnicode(true);
        // Без переноса длинных строк: перенесённую строку в кавычках pnLibrary читает с ошибкой.
        options.setWidth(Integer.MAX_VALUE);
        options.setSplitLines(false);
        // Блоком | пишутся только многострочные тексты; кавычки SnakeYAML ставит сам и только где без них нельзя.
        Representer representer = new Representer(options) {
            {
                this.representers.put(String.class, data -> {
                    String value = (String) data;
                    DumperOptions.ScalarStyle style = DumperOptions.ScalarStyle.PLAIN;
                    if (value.contains("\n")) {
                        style = DumperOptions.ScalarStyle.LITERAL;
                    }
                    return representScalar(Tag.STR, value, style);
                });
            }
        };
        return new Yaml(representer, options);
    }

    static void atomicWrite(Path file, String text) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), "." + file.getFileName(), ".tmp");
        try {
            Files.writeString(temporary, text);
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Файл капчи с прежними ключами (max-attempts) переписывается заново: иначе в нём остаются мёртвые настройки
     * и тексты про кнопки, а новые разделы дописываются после текстов. Сохраняется только enabled.
     */
    public static boolean resetOldCaptcha(Path folder) throws IOException {
        Path captcha = folder.resolve("methods/captcha.yml");
        if (!Files.isRegularFile(captcha)) {
            return false;
        }
        String content = Files.readString(captcha, StandardCharsets.UTF_8);
        if (content.lines().noneMatch(line -> line.startsWith("max-attempts:"))) {
            return false;
        }
        boolean enabled = content.lines().anyMatch(line -> line.matches("enabled:\\s*true\\s*"));
        Files.copy(captcha, folder.resolve("methods/captcha.yml.old"), StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(captcha, "enabled: " + enabled + "\n", StandardCharsets.UTF_8);
        return true;
    }

    /**
     * Убирает ui.processing-title: кадры и скорость теперь в texts. Прежняя стандартная строка title.processing
     * тоже убирается, чтобы дописались кадры; изменённая администратором остаётся одним кадром.
     */
    public static boolean removeProcessingTitle(Path config) throws IOException {
        if (!Files.isRegularFile(config)) {
            return false;
        }
        List<String> lines = new ArrayList<>(Files.readAllLines(config, StandardCharsets.UTF_8));
        int start = 0;
        while (start < lines.size() && !lines.get(start).trim().equals("processing-title:")) {
            start++;
        }
        if (start == lines.size()) {
            return false;
        }
        Files.copy(config, config.resolveSibling("config.yml.before-titles"), StandardCopyOption.REPLACE_EXISTING);
        removeEntry(lines, start);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.trim().startsWith("title.processing:")
                && (line.contains("Проверяем пароль") || line.contains("Checking the password"))) {
                removeEntry(lines, i);
                break;
            }
        }
        Files.write(config, lines, StandardCharsets.UTF_8);
        return true;
    }

    /** Строка ключа вместе со всем, что вложено в неё по отступу. */
    private static void removeEntry(List<String> lines, int start) {
        int indent = indent(lines.get(start));
        int end = start + 1;
        while (end < lines.size() && !lines.get(end).isBlank() && indent(lines.get(end)) > indent) {
            end++;
        }
        lines.subList(start, end).clear();
    }

    private static int indent(String line) {
        return line.length() - line.stripLeading().length();
    }

    private static List<Map<String, Object>> targets(
        Map<?, ?> rawServers,
        Map<String, Integer> limits,
        int defaultOnline,
        String singleKey,
        String listKey,
        String fallback
    ) {
        List<String> multiple = new ArrayList<>();
        Object rawList = rawServers.get(listKey);
        if (rawList instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item != null) {
                    String trimmed = item.toString().trim();
                    if (!trimmed.isEmpty()) {
                        multiple.add(trimmed);
                    }
                }
            }
        }
        List<String> names;
        if (!multiple.isEmpty()) {
            names = multiple;
        } else {
            Object singleRaw = rawServers.get(singleKey);
            String single = singleRaw == null ? "" : singleRaw.toString().trim();
            names = List.of(single.isEmpty() ? fallback : single);
        }
        List<Map<String, Object>> result = new ArrayList<>(names.size());
        Set<String> seen = new HashSet<>();
        for (String name : names) {
            String key = name.toLowerCase(Locale.ROOT);
            if (seen.add(key)) {
                Map<String, Object> target = new LinkedHashMap<>();
                target.put("server", name);
                target.put("online", limits.getOrDefault(key, defaultOnline));
                result.add(target);
            }
        }
        return result;
    }

    /** То же, что миграция маршрутов, но для секции servers, уже вынутой из config.yml в servers.yml. */
    static void migrateLegacyServers(Map<String, Object> servers) {
        if (servers.containsKey("auth") || servers.containsKey("backend")) {
            return;
        }
        List<String> legacyKeys = List.of("auth-server", "auth-servers", "backend-server", "backend-servers",
            "max-players-per-server", "server-limits");
        if (legacyKeys.stream().noneMatch(servers::containsKey)) {
            return;
        }
        Object rawDefaultOnline = servers.get("max-players-per-server");
        int defaultOnline = rawDefaultOnline instanceof Number number ? Math.max(1, number.intValue()) : 100;
        Map<String, Integer> limits = new LinkedHashMap<>();
        if (servers.get("server-limits") instanceof Map<?, ?> rawLimits) {
            for (Map.Entry<?, ?> entry : rawLimits.entrySet()) {
                String name = entry.getKey() == null ? "" : entry.getKey().toString().trim();
                if (!name.isEmpty() && entry.getValue() instanceof Number number && number.intValue() > 0) {
                    limits.put(name.toLowerCase(Locale.ROOT), number.intValue());
                }
            }
        }
        List<Map<String, Object>> auth = targets(servers, limits, defaultOnline, "auth-server", "auth-servers", "auth");
        List<Map<String, Object>> backend = targets(servers, limits, defaultOnline, "backend-server", "backend-servers", "hub");
        legacyKeys.forEach(servers::remove);
        servers.put("auth", auth);
        servers.put("backend", backend);
    }

}
