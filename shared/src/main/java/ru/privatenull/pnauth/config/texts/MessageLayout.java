package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.config.Config;
import java.util.stream.Stream;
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

    private MessageLayout() {
    }

    /** Ключ в виде, в каком он лежит в файле: нижний регистр, kebab-case. */
    public static String norm(String key) {
        return key.trim().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static String fileOf(String key) {
        return Texts.fileOf(norm(key));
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

    public static String renamed(String key) {
        String normalized = norm(key);
        return RENAMED.getOrDefault(normalized, normalized);
    }

}
