package ru.privatenull.pnauth.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import org.pnfolder.pnlibrary.api.config.ConfigLines;

/**
 * В каком файле папки {@code texts/} лежит каждый текст. Файл — дерево разделов в kebab-case:
 * {@code result: {password-leaked: …}}, без обёртки {@code texts:}.
 */
public final class MessageLayout {
    /** Папка текстов внутри папки pnAuth. */
    public static final String FOLDER = "texts/";

    public static final String LOGIN = FOLDER + "login.yml";
    public static final String SECURITY = FOLDER + "security.yml";
    public static final String TOTP = FOLDER + "2fa.yml";
    public static final String CAPTCHA = FOLDER + "captcha.yml";
    public static final String SESSION = FOLDER + "session.yml";
    public static final String MESSENGERS = FOLDER + "messengers.yml";
    public static final String ADMIN = FOLDER + "admin.yml";
    /** Всё остальное: общие ответы команд, подсказки по использованию, статус. */
    public static final String FALLBACK = FOLDER + "commands.yml";

    /** Файл текстов и что в нём; порядок — как показывать админу. */
    public record TextFile(String path, String description) {
    }

    public static final List<TextFile> FILES = List.of(
        new TextFile(LOGIN, "экран входа: приветствие, подсказки, напоминания, title, окно входа, кик"),
        new TextFile(SECURITY, "пароль, неверные попытки, ник, аккаунты на один IP"),
        new TextFile(TOTP, "2FA"),
        new TextFile(CAPTCHA, "капча"),
        new TextFile(SESSION, "вход без пароля"),
        new TextFile(MESSENGERS, "привязка к мессенджерам в игре"),
        new TextFile(FALLBACK, "ответы команд, подсказки, /status"),
        new TextFile(ADMIN, "админ-команды и уведомления"));

    public static final String TELEGRAM = FOLDER + "telegram.yml";
    public static final String VK = FOLDER + "vk.yml";
    public static final String DISCORD = FOLDER + "discord.yml";

    /** Тексты ботов: разделы {@code messages:} и {@code buttons:}. Их читает запуск ботов, а не {@link #FILES}. */
    public static final List<TextFile> BOT_FILES = List.of(
        new TextFile(TELEGRAM, "бот Telegram: сообщения и кнопки"),
        new TextFile(VK, "бот VK: сообщения и кнопки"),
        new TextFile(DISCORD, "бот Discord: сообщения и кнопки"));

    /** Префикс ключа → файл. Проверяются по порядку, первый подходящий побеждает. */
    private static final List<Map.Entry<String, String>> RULES = List.of(
        Map.entry("link.", MESSENGERS),
        Map.entry("verification.", MESSENGERS),
        Map.entry("result.additional-verification-required", MESSENGERS),
        Map.entry("screen.verification.", MESSENGERS),
        Map.entry("totp.", TOTP),
        Map.entry("result.totp-", TOTP),
        Map.entry("result.recovery-code-invalid", TOTP),
        Map.entry("prompt.totp-pending", TOTP),
        Map.entry("captcha.", CAPTCHA),
        Map.entry("screen.captcha.", CAPTCHA),
        Map.entry("screen.", LOGIN),
        Map.entry("session.", SESSION),
        Map.entry("result.password-", SECURITY),
        Map.entry("result.passwords-do-not-match", SECURITY),
        Map.entry("result.invalid-password-format", SECURITY),
        Map.entry("auth.password-", SECURITY),
        Map.entry("auth.passwords-mismatch", SECURITY),
        Map.entry("result.invalid-password", SECURITY),
        Map.entry("result.too-many-attempts", SECURITY),
        Map.entry("result.locked-out", SECURITY),
        Map.entry("auth.wrong-password", SECURITY),
        Map.entry("auth.locked", SECURITY),
        Map.entry("access.banned", SECURITY),
        Map.entry("access.rejoin-delay", SECURITY),
        Map.entry("access.ip-", SECURITY),
        Map.entry("access.invalid-name", SECURITY),
        Map.entry("access.wrong-name-case", SECURITY),
        Map.entry("result.invalid-username", SECURITY),
        Map.entry("result.username-taken", SECURITY),
        Map.entry("admin", ADMIN),
        Map.entry("broadcast.", ADMIN),
        Map.entry("config.", ADMIN),
        Map.entry("access.", LOGIN),
        Map.entry("dialog.", LOGIN),
        Map.entry("display.", LOGIN),
        Map.entry("view.", LOGIN),
        Map.entry("welcome.", LOGIN),
        Map.entry("steps.", LOGIN),
        Map.entry("reminder.", LOGIN),
        Map.entry("kick.", LOGIN),
        Map.entry("prompt.", LOGIN),
        Map.entry("auth.", LOGIN),
        Map.entry("result.dialog-preference-", LOGIN)
    );

    private MessageLayout() {
    }

    /** Ключ в виде, в каком он лежит в файле: нижний регистр, kebab-case. */
    public static String norm(String key) {
        return key.trim().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static String fileOf(String key) {
        String normalized = norm(key);
        for (Map.Entry<String, String> rule : RULES) {
            if (normalized.startsWith(rule.getKey())) {
                return rule.getValue();
            }
        }
        return FALLBACK;
    }

    /** Встроенные тексты одного файла на нужном языке, в порядке встроенного перевода. */
    public static Map<String, Object> defaultsFor(String file, String locale) {
        Map<String, Object> result = new LinkedHashMap<>();
        AuthMessagesYamlConfig.forLocale(locale).toFlatMap().forEach((key, value) -> {
            if (value != null && file.equals(fileOf(key))) {
                nest(result, norm(key), value);
            }
        });
        return result;
    }

    /** Кладёт {@code a.b.c} вложенными разделами; уже занятое место не перезаписывается. */
    @SuppressWarnings("unchecked")
    static void nest(Map<String, Object> target, String key, Object value) {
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
        } else if (value instanceof String text && !key.startsWith("screen.")) {
            // Как записать остальной текст (строкой или списком), решает библиотека. У экранов список — это кадры.
            value = ConfigLines.of(text).toYaml();
        }
        section.putIfAbsent(path[path.length - 1], value);
    }

    /** Разделы, тексты которых отправляются игроку сообщением. Окна, экраны и причины кика сюда не входят. */
    private static final List<String> SENT =
        List.of("auth.", "result.", "welcome.", "prompt.", "captcha.", "reminder.", "link.", "status.", "usage.");

    /** Карточки, рядом с которыми по умолчанию стоит гаст, и его настроение. */
    private static final Map<String, String> GHAST = Map.ofEntries(
        Map.entry("welcome.unregistered", "idle"),
        Map.entry("welcome.unauthenticated", "idle"),
        Map.entry("auth.registered", "success"),
        Map.entry("auth.wrong-password", "error"),
        Map.entry("auth.passwords-mismatch", "error"),
        Map.entry("auth.password-leaked", "error"),
        Map.entry("auth.locked", "urgent"),
        Map.entry("auth.password-format", "urgent"),
        Map.entry("auth.password-name", "urgent"),
        Map.entry("auth.password-common", "urgent"),
        Map.entry("auth.password-only-digits", "urgent"),
        Map.entry("auth.password-needs-digits", "urgent"),
        Map.entry("auth.password-needs-letters", "urgent"),
        Map.entry("auth.password-leaked-login", "urgent"),
        Map.entry("reminder.urgent", "urgent"));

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
    static void flatten(String prefix, Map<?, ?> source, Map<String, Object> target) {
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

    /** Прежние названия экранов. */
    private static final Map<String, String> RENAMED = Map.ofEntries(
        Map.entry("title.login.success", "screen.login-success.title"),
        Map.entry("subtitle.login.success", "screen.login-success.subtitle"),
        Map.entry("title.register.success", "screen.register-success.title"),
        Map.entry("subtitle.register.success", "screen.register-success.subtitle"),
        Map.entry("title.error", "screen.error.title"),
        Map.entry("subtitle.error", "screen.error.subtitle"),
        Map.entry("title.processing", "screen.processing.title"),
        Map.entry("title.processing-speed", "screen.processing.speed"),
        Map.entry("subtitle.processing", "screen.processing.subtitle"),
        Map.entry("display.title", "screen.waiting.title"),
        Map.entry("display.subtitle", "screen.waiting.subtitle"),
        Map.entry("captcha.title", "screen.captcha.title"),
        Map.entry("captcha.subtitle", "screen.captcha.subtitle"),
        Map.entry("verification.waiting-title", "screen.verification.title"),
        Map.entry("verification.waiting-subtitle", "screen.verification.subtitle"));

    static String renamed(String key) {
        String normalized = norm(key);
        return RENAMED.getOrDefault(normalized, normalized);
    }

}
