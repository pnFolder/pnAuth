package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.AuthMessagesYamlConfig;
import ru.privatenull.pnauth.message.render.MessageRenderer;
import ru.privatenull.pnauth.message.render.MessageRenderers;

import java.util.ArrayList;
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
        Object kebabValue = values.get(key.replace('_', '-'));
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

    public static AuthMessages load(String locale) {
        return load(locale, MessageFormat.LEGACY);
    }

    public static AuthMessages load(String locale, MessageFormat format) {
        return AuthMessagesYamlConfig.forLocale(locale).toAuthMessages(format != null ? format : MessageFormat.LEGACY);
    }
}
