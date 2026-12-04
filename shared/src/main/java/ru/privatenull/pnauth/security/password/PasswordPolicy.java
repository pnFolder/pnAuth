package ru.privatenull.pnauth.security.password;

import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.settings.PasswordRules;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/**
 * Проверяет пароль, который выбрал игрок, по {@link PasswordRules}. Длину проверяет {@code AuthSettings}.
 * Вызывается в фоновом потоке: проверка утечек ходит в сеть.
 */
public final class PasswordPolicy {
    /** Самые частые пароли из открытых списков утечек; сравнение без учёта регистра. */
    private static final Set<String> COMMON = Set.of(
        "password", "password1", "password12", "password123", "passw0rd", "p@ssw0rd", "p@ssword",
        "qwerty", "qwerty1", "qwerty12", "qwerty123", "qwertyui", "qwertyuiop", "qwerty123456", "1q2w3e4r", "1q2w3e4r5t",
        "1qaz2wsx", "zaq12wsx", "asdfgh", "asdfghjk", "asdfghjkl", "zxcvbnm", "zxcvbn", "qazwsx", "qazwsxedc",
        "iloveyou", "iloveyou1", "princess", "sunshine", "football", "baseball", "superman", "batman", "starwars",
        "welcome", "welcome1", "letmein", "monkey", "dragon", "master", "shadow", "michael", "jennifer", "jordan23",
        "trustno1", "whatever", "freedom", "charlie", "hello123", "abc12345", "abcd1234", "a1b2c3d4", "aa123456",
        "admin", "admin123", "administrator", "root", "toor", "changeme", "default", "secret", "secret123",
        "minecraft", "minecraft1", "minecraft123", "mine1234", "creeper", "herobrine", "diamond", "steve123",
        "pokemon", "naruto", "killer", "hunter2", "computer", "internet", "samsung", "google", "777777777",
        "1234qwer", "12qwaszx", "q1w2e3r4", "q1w2e3r4t5", "parol", "parol123", "privet", "privet123",
        "qwe123", "qwe12345", "qweasd", "qweasdzxc", "ytrewq", "lol12345", "nikita", "nikita123", "maxim",
        "vfrcbv", "gfhjkm", "ghbdtn", "rfhfylfi", "qwertyu", "1234567890q", "987654321q", "loveyou", "lovely"
    );

    private record ClientKey(ru.privatenull.pnauth.config.settings.HttpSettings settings, java.time.Duration connectTimeout) {
    }

    private static volatile ClientKey clientKey;
    private static volatile HttpClient client;

    private PasswordPolicy() {
    }

    /** {@code null}, если пароль подходит; иначе причина отказа. */
    public static AuthResult check(PasswordRules rules, String username, String password) {
        if (rules == null || password == null) {
            return null;
        }
        String lower = password.toLowerCase(Locale.ROOT);
        long digits = password.chars().filter(Character::isDigit).count();
        long letters = password.chars().filter(Character::isLetter).count();
        if (rules.forbidOnlyDigits() && !password.isEmpty() && digits == password.length()) {
            return AuthResult.PASSWORD_ONLY_DIGITS;
        }
        if (digits < rules.minDigits()) {
            return AuthResult.PASSWORD_NEEDS_DIGITS;
        }
        if (letters < rules.minLetters()) {
            return AuthResult.PASSWORD_NEEDS_LETTERS;
        }
        if (rules.forbidUsername() && containsName(lower, username)) {
            return AuthResult.PASSWORD_CONTAINS_USERNAME;
        }
        if (rules.forbidCommon() && (isCommon(lower) || containsWord(lower, rules))) {
            return AuthResult.PASSWORD_TOO_COMMON;
        }
        if (rules.checkLeaked() && isLeaked(rules, password)) {
            return AuthResult.PASSWORD_LEAKED;
        }
        return null;
    }

    static boolean containsName(String lowerPassword, String username) {
        if (username == null || username.length() < 3) {
            return false;
        }
        String name = username.toLowerCase(Locale.ROOT);
        return lowerPassword.contains(name) || lowerPassword.contains(new StringBuilder(name).reverse());
    }

    static boolean isCommon(String lower) {
        if (COMMON.contains(lower)) {
            return true;
        }
        // Один символ или один короткий кусок по кругу: «aaaaaaaa», «abababab», «123123123».
        for (int period = 1; period <= 3 && period < lower.length(); period++) {
            if (repeats(lower, period)) {
                return true;
            }
        }
        // Подряд идущие символы: «12345678», «87654321», «abcdefgh».
        return lower.length() >= 4 && (sequence(lower, 1) || sequence(lower, -1));
    }

    private static boolean containsWord(String lower, PasswordRules rules) {
        for (String word : rules.forbiddenWords()) {
            if (word != null && word.trim().length() >= 3 && lower.contains(word.trim().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static boolean repeats(String value, int period) {
        for (int i = period; i < value.length(); i++) {
            if (value.charAt(i) != value.charAt(i - period)) {
                return false;
            }
        }
        return true;
    }

    private static boolean sequence(String value, int step) {
        for (int i = 1; i < value.length(); i++) {
            if (value.charAt(i) - value.charAt(i - 1) != step) {
                return false;
            }
        }
        return true;
    }

    /**
     * Have I Been Pwned, k-анонимность: в сеть уходят первые 5 символов SHA-1, ответ — все совпавшие хвосты.
     * Если основной адрес не ответил, спрашивается запасной. Если не ответили оба, пароль пропускается:
     * игра не должна зависеть от чужого сайта.
     */
    public static boolean isLeaked(PasswordRules rules, String password) {
        String hash = sha1(password);
        String cacheKey = rules.leakCheckUrl() + hash;
        Long cached = LEAKS.get(cacheKey);
        if (cached != null) {
            return cached >= rules.leakMinCount();
        }
        long count = leakCount(rules, rules.leakCheckUrl(), hash);
        if (count < 0 && !rules.leakFallbackUrl().isEmpty()) {
            count = leakCount(rules, rules.leakFallbackUrl(), hash);
        }
        if (count >= 0 && rules.leakCacheSize() > 0) {
            if (LEAKS.size() >= rules.leakCacheSize()) {
                LEAKS.clear();
            }
            LEAKS.put(cacheKey, count);
        }
        return count >= rules.leakMinCount();
    }

    /** Результаты проверки утечек: SHA-1 пароля → сколько раз он встречался. Ответ сайта не меняется часто. */
    private static final java.util.Map<String, Long> LEAKS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Сколько раз пароль встречался в утечках; -1, если сайт не ответил. */
    private static long leakCount(PasswordRules rules, String url, String hash) {
        String prefix = hash.substring(0, 5);
        String suffix = hash.substring(5);
        try {
            HttpClient httpClient = client(rules);
            java.time.Duration requestTimeout = httpClient.connectTimeout().orElse(rules.leakCheckTimeout());
            if (requestTimeout.compareTo(rules.leakCheckTimeout()) < 0) {
                requestTimeout = rules.leakCheckTimeout();
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create(url + prefix))
                .timeout(requestTimeout)
                .header("Add-Padding", "true")
                .header("User-Agent", "pnAuth")
                .GET()
                .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return -1;
            }
            for (String line : response.body().split("\\R")) {
                int colon = line.indexOf(':');
                if (colon > 0 && line.substring(0, colon).trim().equalsIgnoreCase(suffix)) {
                    // В ответе с Add-Padding есть пустышки с числом 0.
                    return parseCount(line.substring(colon + 1));
                }
            }
            return 0;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return -1;
        } catch (Exception unavailable) {
            return -1;
        }
    }

    private static long parseCount(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static HttpClient client(PasswordRules rules) {
        ru.privatenull.pnauth.config.settings.HttpSettings http = ru.privatenull.pnauth.config.settings.HttpSettings.active();
        java.time.Duration connectTimeout = http.proxyFor(ru.privatenull.pnauth.config.settings.HttpSettings.LEAK_CHECK).isPresent()
            && http.connectTimeout().compareTo(rules.leakCheckTimeout()) > 0
            ? http.connectTimeout()
            : rules.leakCheckTimeout();
        ClientKey expected = new ClientKey(http, connectTimeout);
        HttpClient current = client;
        if (current != null && expected.equals(clientKey)) {
            return current;
        }
        synchronized (PasswordPolicy.class) {
            current = client;
            if (current == null || !expected.equals(clientKey)) {
                current = http.client(ru.privatenull.pnauth.config.settings.HttpSettings.LEAK_CHECK, null)
                    .connectTimeout(connectTimeout)
                    .build();
                clientKey = expected;
                client = current;
            }
            return current;
        }
    }

    private static String sha1(String password) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
