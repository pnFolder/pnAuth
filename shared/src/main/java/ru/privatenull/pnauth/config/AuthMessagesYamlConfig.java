package ru.privatenull.pnauth.config;

import static ru.privatenull.pnauth.config.MessageStyle.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.DisplayFormats;
import ru.privatenull.pnauth.message.MessageFormat;

/** Тексты pnAuth: встроенные для языка и поверх них тексты администратора. */
public class AuthMessagesYamlConfig extends MessageFields {
    private static final Set<String> CAPTCHA_MESSAGES = Set.of(
            "captcha.question",
            "captcha.map_code",
            "captcha.map_math",
            "captcha.hint_type",
            "captcha.hint_other",
            "captcha.title",
            "captcha.subtitle",
            "captcha.blocked",
            "captcha.attempts_left",
            "captcha.question_code",
            "captcha.question_sequence",
            "captcha.success",
            "captcha.invalid",
            "captcha.expired"
    );

    public static AuthMessagesYamlConfig forLocale(String locale) {
        String normalized = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return "ru".equals(normalized) ? RussianMessages.create() : EnglishMessages.create();
    }

    /**
     * Встроенные тексты языка, поверх них — тексты из секций texts файлов настроек.
     * Ключи текстов в kebab-case; неизвестные ключи пропускаются.
     */
    public static AuthMessages compose(String locale, Map<String, Object> texts, MessageFormat format) {
        Map<String, Object> values = forLocale(locale).toFlatMap();
        if (texts != null && !texts.isEmpty()) {
            Map<String, String> keys = new HashMap<>();
            values.keySet().forEach(key -> keys.put(MessageLayout.norm(key), key));
            texts.forEach((key, value) -> {
                String target = key != null ? keys.get(MessageLayout.norm(key)) : null;
                // Скорость можно задать любому экрану, даже если у него нет встроенной.
                if (target == null && key != null && MessageLayout.norm(key).startsWith("screen.")) {
                    target = MessageLayout.norm(key);
                }
                if (target != null && value != null) {
                    values.put(target, value);
                }
            });
        }
        decorateChat(values);
        return AuthMessages.of(values, format).formats(DisplayFormats.defaults(locale));
    }

    public AuthMessages toAuthMessages(MessageFormat format) {
        return AuthMessages.of(toDecoratedFlatMap(), format);
    }

    public Map<String, Object> toDecoratedFlatMap() {
        Map<String, Object> values = toFlatMap();
        decorateChat(values);
        return values;
    }

    /** Adds editable MiniMessage presentation to player-facing text defaults when unbranded. */
    public static boolean decorateChat(Map<String, Object> values) {
        boolean changed = false;
        for (Map.Entry<String, Object> entry : new LinkedHashMap<>(values).entrySet()) {
            String key = entry.getKey();
            if (!(entry.getValue() instanceof String raw)
                    || !chatKey(key)
                    || raw.contains("<")
                    || raw.contains("&")
                    || raw.contains("§")
                    || raw.toLowerCase(Locale.ROOT).contains("pnauth")) {
                continue;
            }
            String decorated;
            if (successKey(key)) {
                decorated = ok(raw);
            } else if (errorKey(key)) {
                decorated = err(raw);
            } else {
                decorated = info(raw);
            }
            values.put(key, decorated);
            changed = true;
        }
        return changed;
    }

    /**
     * Прошлые сборки держали рисунок прямо в тексте карточки. Такие значения из старого файла
     * заменяются встроенными, иначе старый замок рисуется рядом с гастом.
     */
    void replaceOutdatedCards(AuthMessagesYamlConfig defaults) {
        welcome.unregistered = fresh(welcome.unregistered, defaults.welcome.unregistered);
        welcome.unauthenticated = fresh(welcome.unauthenticated, defaults.welcome.unauthenticated);
        auth.registered = fresh(auth.registered, defaults.auth.registered);
        auth.wrongPassword = fresh(auth.wrongPassword, defaults.auth.wrongPassword);
        auth.passwordsMismatch = fresh(auth.passwordsMismatch, defaults.auth.passwordsMismatch);
        auth.passwordFormat = fresh(auth.passwordFormat, defaults.auth.passwordFormat);
        auth.locked = fresh(auth.locked, defaults.auth.locked);
        reminder.urgent = fresh(reminder.urgent, defaults.reminder.urgent);
        if (!view.toCompact.contains("ЛКМ") && !view.toCompact.contains("LMB")) {
            view.toCompact = defaults.view.toCompact;
        }
        if (!view.toFull.contains("ЛКМ") && !view.toFull.contains("LMB")) {
            view.toFull = defaults.view.toFull;
        }
        if (admin.usage != null && !admin.usage.contains("figures|unlink|unlock")) {
            admin.usage = defaults.admin.usage;
        }
        // Привязка прошлой сборки была только для Telegram.
        if (link.code != null && !link.code.contains("{service}")) {
            link.code = defaults.link.code;
            link.confirm = defaults.link.confirm;
            link.done = defaults.link.done;
            link.waiting = defaults.link.waiting;
            link.statusLinked = defaults.link.statusLinked;
            link.statusFree = defaults.link.statusFree;
            link.disabled = defaults.link.disabled;
            link.starting = defaults.link.starting;
            link.noPending = defaults.link.noPending;
            link.removed = defaults.link.removed;
            link.notLinked = defaults.link.notLinked;
            link.usage = defaults.link.usage;
            link.kicked = defaults.link.kicked;
        }
        // Боссбар прошлой сборки.
        if (display.bossbar != null && display.bossbar.contains("{time}") && display.bossbar.contains("·")) {
            display.bossbar = defaults.display.bossbar;
        }
    }

    /** Карточки прошлых сборок были без строк «↳»: их заменяем встроенными. */
    private static String fresh(String card, String defaults) {
        return card == null || !card.contains("↳") ? defaults : card;
    }

    private static boolean chatKey(String key) {
        return "only-player".equals(key)
                || "operation-error".equals(key)
                || "no-permission".equals(key)
                || "command-cooldown".equals(key)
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
