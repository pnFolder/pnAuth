package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.message.render.MessageRenderer;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.yaml.SafeYaml;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AuthMessages {
    private final Map<String, Object> values;
    private final MessageFormat format;
    private final MessageRenderer renderer;

    private AuthMessages(Map<String, Object> values, MessageFormat format) {
        this.values = Map.copyOf(values);
        this.format = format;
        this.renderer = MessageRenderers.forFormat(format);
    }

    public String text(String key) {
        Object value = resolve(key);
        return renderer.render(value != null ? value.toString() : key);
    }

    public String text(String key, Map<String, String> replacements) {
        Object value = resolve(key);
        return renderer.render(value != null ? value.toString() : key, replacements);
    }

    public List<String> lines(String key) {
        Object value = resolve(key);
        if (value instanceof List<?> list) {
            List<String> rendered = new ArrayList<>(list.size());
            for (Object item : list) {
                rendered.add(renderer.render(String.valueOf(item)));
            }
            return List.copyOf(rendered);
        }
        return List.of(text(key));
    }

    private Object resolve(String key) {
        if (key == null) {
            return null;
        }
        Object direct = values.get(key);
        if (direct != null) {
            return direct;
        }
        String kebab = key.replace('_', '-');
        Object kebabValue = values.get(kebab);
        if (kebabValue != null) {
            return kebabValue;
        }
        return values.get(key.replace('-', '_'));
    }

    public String prompt(AuthStatus status) {
        return text("prompt." + status.name().toLowerCase(Locale.ROOT));
    }

    public MessageFormat format() {
        return format;
    }

    public MessageFormat getFormat() {
        return format;
    }

    public static AuthMessages of(Map<String, Object> values, MessageFormat format) {
        return new AuthMessages(values != null ? values : Map.of(), format != null ? format : MessageFormat.LEGACY);
    }

    public static AuthMessages load(String locale) throws IOException {
        return load(locale, MessageFormat.LEGACY);
    }

    public static AuthMessages load(String locale, MessageFormat format) throws IOException {
        return new AuthMessages(MessageCatalog.defaults(locale), format != null ? format : MessageFormat.LEGACY);
    }

    public static AuthMessages load(Path directory, String locale, MessageFormat format) throws IOException {
        MessageFileGenerator.ensureAll(directory);
        Path file = MessageFileGenerator.ensure(directory, locale);
        Object root = SafeYaml.create().load(Files.readString(file, StandardCharsets.UTF_8));
        Map<String, Object> flattened = new HashMap<>(MessageCatalog.defaults(locale));
        flatten("", root, flattened);
        return new AuthMessages(flattened, format != null ? format : MessageFormat.LEGACY);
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
}
