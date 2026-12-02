package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.message.render.MessageRenderer;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class MessageFileGenerator {
    private static final Pattern LOCALE_PATTERN = Pattern.compile("[a-z]{2}");

    private MessageFileGenerator() {
    }

    public static void ensureAll(Path directory) throws IOException {
        Files.createDirectories(directory);
        ensure(directory, "ru");
        ensure(directory, "en");
    }

    public static Path ensure(Path directory, String locale) throws IOException {
        Files.createDirectories(directory);
        String normalized = normalize(locale);
        Path file = directory.resolve("messages_" + normalized + ".yml");
        if (Files.notExists(file)) {
            write(file, MessageCatalog.defaults(normalized));
        } else {
            Map<String, Object> values = new LinkedHashMap<>(read(file));
            boolean migratedDialog = migrateDialogError(values, normalized);
            boolean migratedPresentation = MessageCatalog.decorateChat(values);
            if (migratedDialog || migratedPresentation) {
                Files.copy(file, file.resolveSibling(file.getFileName().toString() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
                write(file, values);
            }
        }
        return file;
    }

    private static Map<String, Object> read(Path file) throws IOException {
        Object root = new Yaml().load(Files.readString(file, StandardCharsets.UTF_8));
        Map<String, Object> flattened = new LinkedHashMap<>();
        if (root == null) {
            return flattened;
        }
        if (!(root instanceof Map<?, ?>)) {
            throw new IOException("Message file root must be a YAML mapping: " + file);
        }
        flatten("", root, flattened);
        return flattened;
    }

    private static void write(Path file, Map<String, Object> values) throws IOException {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        options.setIndent(2);
        options.setWidth(4096);
        options.setDefaultScalarStyle(DumperOptions.ScalarStyle.DOUBLE_QUOTED);

        String header = "# Сообщения pnAuth созданы из Kotlin-конфигурации и доступны для редактирования.\n"
            + "# Рекомендуемый формат — MINI_MESSAGE: стандартные цвета, gradient, hover и другие теги поддерживаются.\n"
            + "# Дополнительное действие pnAuth: <auth:open_dialog>текст кнопки</auth>.\n"
            + "# Доступные auth-действия: open_dialog. Неизвестное действие будет отклонено с предупреждением.\n"
            + "# Пример hover: <auth:open_dialog><hover:show_text:'<gray>Подсказка</gray>'>[Кнопка]</hover></auth>.\n"
            + "# {error} и другие плейсхолдеры заменяются безопасно и не могут внедрить MiniMessage-теги.\n\n";
        Path parent = file.getParent();
        Path temporary = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, header + new Yaml(options).dump(unflatten(values)), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Map<String, Object> unflatten(Map<String, Object> values) {
        Map<String, Object> root = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String[] path = entry.getKey().split("\\.");
            Map<String, Object> current = root;
            for (int i = 0; i < path.length - 1; i++) {
                Object child = current.get(path[i]);
                if (!(child instanceof Map<?, ?>)) {
                    child = new LinkedHashMap<String, Object>();
                    current.put(path[i], child);
                }
                current = cast(child);
            }
            current.put(path[path.length - 1], entry.getValue());
        }
        return root;
    }

    private static void flatten(String prefix, Object value, Map<String, Object> output) {
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                flatten(prefix.isEmpty() ? key : prefix + "." + key, entry.getValue(), output);
            }
            return;
        }
        if (value != null) {
            output.put(prefix, value);
        }
    }

    private static boolean migrateDialogError(Map<String, Object> values, String locale) {
        Object retryObj = values.remove("dialog.retry");
        Object hoverObj = values.remove("dialog.retry_hover");
        String retry = retryObj != null ? retryObj.toString() : null;
        String hover = hoverObj != null ? hoverObj.toString() : null;
        if (retry == null && hover == null) {
            return false;
        }
        Map<String, Object> defaults = MessageCatalog.defaults(locale);
        Object existingError = values.get("dialog.error");
        String error = existingError != null
            ? existingError.toString()
            : defaults.get("dialog.error").toString();
        String button = retry != null ? retry : ("ru".equals(locale) ? "&d[Повторить вход]" : "&d[Try again]");
        String hint = hover != null ? hover : ("ru".equals(locale) ? "&7Нажмите, чтобы снова открыть окно" : "&7Click to reopen the dialog");
        MessageRenderer mini = MessageRenderers.forFormat(MessageFormat.MINI_MESSAGE);
        values.put(
            "dialog.error",
            mini.render(error)
                + " <auth:open_dialog><hover:show_text:'" + miniArgument(mini.render(hint)) + "'>"
                + mini.render(button) + "</hover></auth>"
        );
        return true;
    }

    private static String miniArgument(String value) {
        return value.replace("\\", "\\\\").replace("'", "\\'");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object value) {
        return (Map<String, Object>) value;
    }

    private static String normalize(String locale) {
        String value = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return LOCALE_PATTERN.matcher(value).matches() ? value : "ru";
    }
}
