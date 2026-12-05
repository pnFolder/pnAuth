package ru.privatenull.pnauth.config.texts;

import java.util.stream.Stream;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Arrays;
import ru.privatenull.pnauth.message.Message;
import static ru.privatenull.pnauth.config.texts.MessageStyle.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.DisplayFormats;
import ru.privatenull.pnauth.message.MessageFormat;

/** Тексты pnAuth: встроенные для языка и поверх них тексты администратора. */
public class AuthMessagesYamlConfig {
    private final String locale;

    private AuthMessagesYamlConfig(String locale) {
        this.locale = locale;
    }

    /** Все встроенные тексты языка: ключ → значение. */
    public Map<String, Object> toFlatMap() {
        return Texts.of(locale).values();
    }

    public static AuthMessagesYamlConfig forLocale(String locale) {
        String normalized = locale == null ? "ru" : locale.trim().toLowerCase(Locale.ROOT);
        return new AuthMessagesYamlConfig(normalized);
    }

    /**
     * Встроенные тексты языка, поверх них — тексты из секций texts файлов настроек.
     * Ключи текстов в kebab-case; неизвестные ключи пропускаются.
     */
    public static AuthMessages compose(String locale, Map<String, Object> texts, MessageFormat format) {
        // Общее оформление получают только встроенные тексты: текст администратора берётся как написан.
        Map<String, Object> values = forLocale(locale).toDecoratedFlatMap();
        if (texts != null && !texts.isEmpty()) {
            Map<String, String> keys = new HashMap<>();
            values.keySet().forEach(key -> keys.put(MessageLayout.norm(key), key));
            texts.forEach((key, value) -> {
                String target = key != null ? keys.get(MessageLayout.norm(key)) : null;
                // Скорость можно задать любому экрану, даже если у него нет встроенной.
                if (target == null && key != null && MessageLayout.norm(key).startsWith(Texts.prefix(Texts.DECLARED.LOGIN.SCREEN))) {
                    target = MessageLayout.norm(key);
                }
                if (target != null && value != null) {
                    values.put(target, value);
                }
            });
        }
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

    /** Тексты, которые без своего оформления получают общее: одиночные и целые разделы. */
    private static final Set<String> CHAT = keys(Texts.DECLARED.COMMANDS.ONLY_PLAYER, Texts.DECLARED.COMMANDS.OPERATION_ERROR,
        Texts.DECLARED.COMMANDS.NO_PERMISSION,
        Texts.DECLARED.COMMANDS.COMMAND_COOLDOWN, Texts.DECLARED.COMMANDS.PLAYER_NOT_FOUND, Texts.DECLARED.LOGIN.AUTH.SUCCESS,
        Texts.DECLARED.CAPTCHA.CAPTCHA.QUESTION, Texts.DECLARED.CAPTCHA.CAPTCHA.MAP_CODE, Texts.DECLARED.CAPTCHA.CAPTCHA.MAP_MATH,
            Texts.DECLARED.CAPTCHA.CAPTCHA.HINT_TYPE,
        Texts.DECLARED.CAPTCHA.CAPTCHA.HINT_OTHER, Texts.DECLARED.CAPTCHA.CAPTCHA.BLOCKED, Texts.DECLARED.CAPTCHA.CAPTCHA.ATTEMPTS_LEFT,
            Texts.DECLARED.CAPTCHA.CAPTCHA.QUESTION_CODE,
        Texts.DECLARED.CAPTCHA.CAPTCHA.QUESTION_SEQUENCE, Texts.DECLARED.CAPTCHA.CAPTCHA.SUCCESS, Texts.DECLARED.CAPTCHA.CAPTCHA.INVALID,
            Texts.DECLARED.CAPTCHA.CAPTCHA.EXPIRED,
        Texts.DECLARED.COMMANDS.LOGOUT.DISCONNECT, Texts.DECLARED.COMMANDS.UNREGISTER.DISCONNECT);

    private static final List<String> CHAT_SECTIONS = Stream.of(Texts.DECLARED.COMMANDS.USAGE, Texts.DECLARED.LOGIN.PROMPT,
        Texts.DECLARED.LOGIN.RESULT, Texts.DECLARED.COMMANDS.STATUS, Texts.DECLARED.LOGIN.ACCESS, Texts.DECLARED.ADMIN.ADMIN, Texts.DECLARED.LOGIN.REMINDER)
        .map(Texts::prefix).toList();

    private static Set<String> keys(Message... messages) {
        return Arrays.stream(messages).map(Message::key).collect(Collectors.toUnmodifiableSet());
    }

    private static boolean chatKey(String key) {
        return CHAT.contains(key) || CHAT_SECTIONS.stream().anyMatch(key::startsWith);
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
                || Texts.DECLARED.COMMANDS.NO_PERMISSION.key().equals(key)
                || Texts.DECLARED.COMMANDS.PLAYER_NOT_FOUND.key().equals(key);
    }
}
