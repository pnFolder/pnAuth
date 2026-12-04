package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.List;

/**
 * Защита паролей, которые выбирает игрок: без ника, без простых и запрещённых слов, без утёкших паролей.
 *
 * @param forbidUsername   пароль не может содержать ник
 * @param forbidCommon     пароль не может быть из списка самых частых или вида «aaaaaaaa», «12345678»
 * @param forbiddenWords   слова, которых не должно быть в пароле (например, название сервера)
 * @param checkLeaked      проверять пароль по базе утечек Have I Been Pwned
 * @param leakCheckUrl     адрес range API; уходят только первые 5 символов SHA-1, сам пароль не покидает сервер
 * @param leakCheckTimeout сколько ждать ответа; без ответа пароль пропускается
 * @param forbidOnlyDigits пароль не может состоять только из цифр
 * @param minDigits        сколько цифр должно быть в пароле минимум
 * @param minLetters       сколько букв должно быть в пароле минимум
 * @param leakMinCount     с какого числа появлений в утечках пароль считается утёкшим
 * @param leakCacheSize    сколько результатов проверки утечек помнить, чтобы не спрашивать сайт снова
 * @param warnLeakedOnLogin предупреждать при входе, что пароль найден в утечках
 * @param leakFallbackUrl  запасной range API того же формата, если основной не ответил; пусто — выключен
 */
public record PasswordRules(
    boolean forbidUsername,
    boolean forbidCommon,
    List<String> forbiddenWords,
    boolean checkLeaked,
    String leakCheckUrl,
    Duration leakCheckTimeout,
    boolean forbidOnlyDigits,
    int minDigits,
    int minLetters,
    long leakMinCount,
    int leakCacheSize,
    boolean warnLeakedOnLogin,
    String leakFallbackUrl
) {
    public static final String HIBP_URL = "https://api.pwnedpasswords.com/range/";

    /** Только длина, без дополнительных проверок. */
    public static final PasswordRules OFF = new PasswordRules(false, false, List.of(), false, HIBP_URL, Duration.ofSeconds(3));

    public PasswordRules {
        forbiddenWords = forbiddenWords == null ? List.of() : List.copyOf(forbiddenWords);
        leakCheckUrl = leakCheckUrl == null || leakCheckUrl.isBlank() ? HIBP_URL : leakCheckUrl;
        if (leakCheckTimeout == null || leakCheckTimeout.isNegative() || leakCheckTimeout.isZero()) {
            leakCheckTimeout = Duration.ofSeconds(3);
        }
        minDigits = Math.max(0, minDigits);
        minLetters = Math.max(0, minLetters);
        leakMinCount = Math.max(1, leakMinCount);
        leakCacheSize = Math.max(0, leakCacheSize);
        leakFallbackUrl = leakFallbackUrl == null ? "" : leakFallbackUrl.trim();
    }

    /** Без запасного адреса. */
    public PasswordRules(boolean forbidUsername, boolean forbidCommon, List<String> forbiddenWords,
                         boolean checkLeaked, String leakCheckUrl, Duration leakCheckTimeout,
                         boolean forbidOnlyDigits, int minDigits, int minLetters, long leakMinCount,
                         int leakCacheSize, boolean warnLeakedOnLogin) {
        this(forbidUsername, forbidCommon, forbiddenWords, checkLeaked, leakCheckUrl, leakCheckTimeout,
            forbidOnlyDigits, minDigits, minLetters, leakMinCount, leakCacheSize, warnLeakedOnLogin, "");
    }

    public PasswordRules(boolean forbidUsername, boolean forbidCommon, List<String> forbiddenWords,
                         boolean checkLeaked, String leakCheckUrl, Duration leakCheckTimeout) {
        this(forbidUsername, forbidCommon, forbiddenWords, checkLeaked, leakCheckUrl, leakCheckTimeout,
            false, 0, 0, 1, 10_000, false);
    }
}
