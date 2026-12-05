package ru.privatenull.pnauth.config.texts;

import ru.privatenull.pnauth.message.Message;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Все тексты pnAuth: поле на файл {@code texts/}, дальше разделы и тексты как в файле:
 * {@code Config.TEXTS.ADMIN.ADMIN.MIGRATE.SUCCESS} — это {@code texts/admin.yml → admin.migrate.success}.
 * Ключ берётся из имён полей ({@code _} → {@code -}), строками он нигде не пишется.
 */
public final class Texts {
    public final LoginTexts LOGIN = new LoginTexts();
    public final SecurityTexts SECURITY = new SecurityTexts();
    public final TwoFactorTexts TWO_FACTOR = new TwoFactorTexts();
    public final CaptchaTexts CAPTCHA = new CaptchaTexts();
    public final SessionTexts SESSION = new SessionTexts();
    public final MessengerTexts MESSENGERS = new MessengerTexts();
    public final CommandTexts COMMANDS = new CommandTexts();
    public final AdminTexts ADMIN = new AdminTexts();
    public final PremiumTexts PREMIUM = new PremiumTexts();

    private final Map<String, Message> byKey = new LinkedHashMap<>();
    private final Map<String, String> fileByKey = new LinkedHashMap<>();
    private final Map<Object, String> sections = new IdentityHashMap<>();

    /** Объявления: ключи, файлы и разделы. Их значения не меняются; действующие тексты — {@code Config.TEXTS}. */
    static final Texts DECLARED = new Texts();

    /** Объявления для тех, кому нужны только ключи и разделы. */
    public static Texts declared() {
        return DECLARED;
    }

    public Texts() {
        this("ru");
    }

    private Texts(String locale) {
        if (!"ru".equals(locale)) {
            LOGIN.english();
            SECURITY.english();
            TWO_FACTOR.english();
            CAPTCHA.english();
            SESSION.english();
            MESSENGERS.english();
            COMMANDS.english();
            ADMIN.english();
            PREMIUM.english();
        }
        walk(LOGIN, "", MessageLayout.LOGIN);
        walk(SECURITY, "", MessageLayout.SECURITY);
        walk(TWO_FACTOR, "", MessageLayout.TOTP);
        walk(CAPTCHA, "", MessageLayout.CAPTCHA);
        walk(SESSION, "", MessageLayout.SESSION);
        walk(MESSENGERS, "", MessageLayout.MESSENGERS);
        walk(COMMANDS, "", MessageLayout.FALLBACK);
        walk(ADMIN, "", MessageLayout.ADMIN);
        walk(PREMIUM, "", MessageLayout.PREMIUM);
    }

    /** Тексты на языке из {@code config.yml → locale}. */
    static Texts of(String locale) {
        return new Texts(locale);
    }

    /** Значения всех полей: ключ → значение. */
    Map<String, Object> values() {
        Map<String, Object> values = new LinkedHashMap<>();
        byKey.forEach((key, message) -> values.put(key, message.value()));
        return values;
    }

    /** Ставит в поля то, что действует: тексты из {@code texts/*.yml}. */
    public Texts fill(Map<String, Object> values) {
        values.forEach((key, value) -> {
            Message message = byKey.get(MessageLayout.norm(key));
            if (message != null && value != null) {
                message.set(value);
            }
        });
        return this;
    }

    /** Все объявленные тексты: файл за файлом, внутри — в порядке полей. */
    public static List<Message> all() {
        return new ArrayList<>(DECLARED.byKey.values());
    }

    /** В каком файле объявлен ключ; незнакомый — там же, где его раздел. */
    static String fileOf(String key) {
        for (String path = key; ; path = path.substring(0, path.lastIndexOf('.'))) {
            String file = DECLARED.fileByKey.get(path);
            if (file != null) {
                return file;
            }
            if (path.indexOf('.') < 0) {
                return MessageLayout.FALLBACK;
            }
        }
    }

    /** Начало ключей раздела из {@link #declared()}, например {@code admin.info.}. */
    public static String prefix(Object section) {
        return DECLARED.sections.get(section);
    }

    /** Прочитанный из файла класс обратно в {@code ключ → значение}. */
    public static Map<String, Object> valuesOf(Object file) {
        Map<String, Object> result = new LinkedHashMap<>();
        collect(file, "", result);
        return result;
    }

    private static void collect(Object section, String prefix, Map<String, Object> result) {
        for (Field field : section.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            Object value = read(field, section);
            if (value instanceof Message message) {
                result.put(prefix + name(field), message.value());
            } else if (value != null) {
                collect(value, prefix + name(field) + ".", result);
            }
        }
    }

    private static String name(Field field) {
        return field.getName().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static Object read(Field field, Object section) {
        try {
            return field.get(section);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException(error);
        }
    }

    /** Разделы, которые лежат не там, где остальные тексты их класса. */
    private static String moved(String key, String file) {
        if (file.equals(MessageLayout.SECURITY) && key.equals("access")) {
            return MessageLayout.ACCOUNTS;
        }
        if (file.equals(MessageLayout.FALLBACK) && (key.equals("logout") || key.equals("unregister"))) {
            return MessageLayout.PASSWORD;
        }
        return file;
    }

    private void walk(Object section, String prefix, String file) {
        for (Field field : section.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            String key = prefix + name(field);
            Object value = read(field, section);
            String own = moved(key, file);
            if (value instanceof Message message) {
                message.bind(key);
                if (byKey.put(key, message) != null) {
                    throw new IllegalStateException("Текст объявлен дважды: " + key);
                }
                fileByKey.put(key, own);
            } else {
                sections.put(value, key + ".");
                // Раздел из нескольких файлов: незнакомый ключ идёт в первый.
                fileByKey.putIfAbsent(key, own);
                walk(value, key + ".", own);
            }
        }
    }
}
