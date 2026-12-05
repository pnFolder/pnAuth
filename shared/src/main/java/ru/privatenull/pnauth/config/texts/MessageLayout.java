package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.config.ConfigLayout;

import ru.privatenull.pnauth.config.Config;
import java.util.stream.Stream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import org.pnfolder.pnlibrary.api.config.ConfigLines;

/** В разделе {@code messages} какого файла лежит каждый текст. */
public final class MessageLayout {
    public static final String LOGIN = ConfigLayout.SCREEN;
    public static final String SECURITY = ConfigLayout.PASSWORDS;
    public static final String ACCOUNTS = ConfigLayout.ACCOUNTS;
    public static final String TOTP = ConfigLayout.TOTP;
    public static final String CAPTCHA = ConfigLayout.CAPTCHA;
    public static final String SESSION = ConfigLayout.SESSION;
    public static final String MESSENGERS = ConfigLayout.MESSENGERS;
    public static final String ADMIN = ConfigLayout.ADMIN;
    public static final String PASSWORD = ConfigLayout.PASSWORD;
    public static final String PREMIUM = ConfigLayout.PREMIUM;
    /** Всё остальное: общие ответы команд, подсказки по использованию, статус. */
    public static final String FALLBACK = ConfigLayout.MAIN;

    private MessageLayout() {
    }

    /** Ключ в виде, в каком он лежит в файле: нижний регистр, kebab-case. */
    public static String norm(String key) {
        return key.trim().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static String fileOf(String key) {
        return Texts.fileOf(norm(key));
    }

    /** Кладёт {@code a.b.c} вложенными разделами; уже занятое место не перезаписывается. */
    @SuppressWarnings("unchecked")
    public static void nest(Map<String, Object> target, String key, Object value) {
        String[] path = key.split("\\.");
        Map<String, Object> section = target;
        for (int i = 0; i < path.length - 1; i++) {
            Object child = section.computeIfAbsent(path[i], name -> new LinkedHashMap<String, Object>());
            if (!(child instanceof Map<?, ?>)) {
                return;
            }
            section = (Map<String, Object>) child;
        }
        // Сообщения, которые отправляются игроку, пишутся списком действий.
        if (sent(key) && (value instanceof String || value instanceof List<?>)) {
            List<String> lines = actions(value);
            String mood = GHAST.get(key.replace('_', '-'));
            if (mood != null && lines.stream().noneMatch(line -> line.startsWith("[ghast]"))) {
                lines.add(0, "[ghast] " + mood);
            }
            value = lines;
        } else if (value instanceof String text && !key.startsWith(Texts.prefix(Texts.declared().LOGIN.SCREEN))) {
            // Как записать остальной текст (строкой или списком), решает библиотека. У экранов список — это кадры.
            value = ConfigLines.of(text).toYaml();
        }
        section.putIfAbsent(path[path.length - 1], value);
    }

    /** Разделы, тексты которых отправляются игроку сообщением. Окна, экраны и причины кика сюда не входят. */
    private static final List<String> SENT = Stream.of(Texts.declared().LOGIN.AUTH, Texts.declared().LOGIN.RESULT, Texts.declared().LOGIN.WELCOME,
        Texts.declared().LOGIN.PROMPT, Texts.declared().CAPTCHA.CAPTCHA,
        Texts.declared().LOGIN.REMINDER, Texts.declared().MESSENGERS.LINK, Texts.declared().COMMANDS.STATUS,
            Texts.declared().COMMANDS.USAGE).map(Texts::prefix).toList();

    /** Карточки, рядом с которыми по умолчанию стоит гаст, и его настроение. */
    private static final Map<String, String> GHAST = Map.ofEntries(
        Map.entry(Config.TEXTS.LOGIN.WELCOME.UNREGISTERED.key(), "idle"),
        Map.entry(Config.TEXTS.LOGIN.WELCOME.UNAUTHENTICATED.key(), "idle"),
        Map.entry(Config.TEXTS.LOGIN.AUTH.REGISTERED.key(), "success"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.WRONG_PASSWORD.key(), "error"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORDS_MISMATCH.key(), "error"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_LEAKED.key(), "error"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.LOCKED.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_FORMAT.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_NAME.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_COMMON.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_ONLY_DIGITS.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_NEEDS_DIGITS.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_NEEDS_LETTERS.key(), "urgent"),
        Map.entry(Config.TEXTS.SECURITY.AUTH.PASSWORD_LEAKED_LOGIN.key(), "urgent"),
        Map.entry(Config.TEXTS.LOGIN.REMINDER.URGENT.key(), "urgent"));

    private static boolean sent(String key) {
        return SENT.stream().anyMatch(key::startsWith);
    }

    /** Каждая строка сообщения — действие {@code [message]}; строки, где метка уже есть, не меняются. */
    private static List<String> actions(Object value) {
        List<String> result = new ArrayList<>();
        for (String line : ConfigLines.from(value).joined().split("\n", -1)) {
            result.add(line.matches("\\[(message|sound|title|actionbar|command|ghast)].*") ? line : "[message] " + line);
        }
        return result;
    }

    /** Вложенные разделы обратно в ключи {@code a.b.c}. */
    public static void flatten(String prefix, Map<?, ?> source, Map<String, Object> target) {
        source.forEach((name, value) -> {
            if (name == null || value == null) {
                return;
            }
            String key = prefix.isEmpty() ? norm(String.valueOf(name)) : prefix + "." + norm(String.valueOf(name));
            if (value instanceof Map<?, ?> nested) {
                flatten(key, nested, target);
            } else {
                target.put(key, value);
            }
        });
    }
}
