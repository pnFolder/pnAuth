package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.AuthMessagesYamlConfig;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Immutable built-in defaults for the editable Russian and English message files. */
public final class MessageCatalog {
    private static final String PREFIX =
        "<dark_gray>[<gradient:#a855f7:#38bdf8><bold>pnAuth</bold></gradient>]</dark_gray>";

    private static final Set<String> CAPTCHA_MESSAGES = Set.of(
        "captcha.prompt",
        "captcha.success",
        "captcha.invalid",
        "captcha.expired",
        "captcha.locked"
    );

    private MessageCatalog() {
    }

    public static Map<String, Object> defaults(String locale) {
        Map<String, Object> values = AuthMessagesYamlConfig.forLocale(locale).toFlatMap();
        decorateChat(values);
        return values;
    }

    /** Adds editable MiniMessage presentation to player-facing text defaults. */
    public static boolean decorateChat(Map<String, Object> values) {
        boolean changed = false;
        for (Map.Entry<String, Object> entry : new LinkedHashMap<>(values).entrySet()) {
            String key = entry.getKey();
            if (!(entry.getValue() instanceof String raw)
                || !chatKey(key)
                || raw.toLowerCase(Locale.ROOT).contains("pnauth")) {
                continue;
            }
            String color;
            if (successKey(key)) {
                color = "green";
            } else if (errorKey(key)) {
                color = "red";
            } else {
                color = "gray";
            }
            values.put(key, PREFIX + " <" + color + ">" + raw + "</" + color + ">");
            changed = true;
        }
        return changed;
    }

    private static boolean chatKey(String key) {
        return "only-player".equals(key)
            || "operation-error".equals(key)
            || "no-permission".equals(key)
            || "player-not-found".equals(key)
            || "auth.success".equals(key)
            || key.startsWith("usage.")
            || key.startsWith("prompt.")
            || key.startsWith("result.")
            || key.startsWith("status.")
            || key.startsWith("access.")
            || key.startsWith("admin.")
            || key.startsWith("reminder.")
            || CAPTCHA_MESSAGES.contains(key)
            || key.endsWith(".disconnect");
    }

    private static boolean successKey(String key) {
        return key.contains("success")
            || key.endsWith(".authenticated")
            || key.endsWith(".enabled")
            || key.endsWith(".disabled")
            || key.endsWith(".updated");
    }

    private static boolean errorKey(String key) {
        return key.contains("error")
            || key.contains("invalid")
            || key.contains("denied")
            || key.contains("locked")
            || key.contains("expired")
            || key.contains("too_many")
            || key.contains("too-many")
            || "no-permission".equals(key)
            || "player-not-found".equals(key);
    }
}
