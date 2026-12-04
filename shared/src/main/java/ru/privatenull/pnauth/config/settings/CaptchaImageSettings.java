package ru.privatenull.pnauth.config.settings;

import ru.privatenull.pnauth.security.CaptchaImage;

import java.util.List;
import java.util.Locale;

/** Капча картинкой на карте в руке. */
public record CaptchaImageSettings(List<String> tasks, int minLength, int maxLength, String alphabet,
                                   List<String> effects, boolean randomEffects) {
    public static final List<String> TASKS = List.of("code", "math");
    /** Без похожих пар вроде 0 и D, 5 и S, 8 и B. */
    public static final String ALPHABET = "ACEFHKMNPRTXY3479";

    public CaptchaImageSettings {
        tasks = tasks.stream().map(value -> value.trim().toLowerCase(Locale.ROOT)).distinct().toList();
        effects = effects.stream().map(value -> value.trim().toLowerCase(Locale.ROOT)).distinct().toList();
        alphabet = alphabet == null ? "" : alphabet.trim().toUpperCase(Locale.ROOT);
        if (tasks.isEmpty() || !TASKS.containsAll(tasks)) {
            throw new IllegalArgumentException("captcha map tasks: " + tasks + ", можно " + TASKS);
        }
        if (!CaptchaImage.EFFECTS.containsAll(effects)) {
            throw new IllegalArgumentException("captcha map effects: " + effects + ", можно " + CaptchaImage.EFFECTS);
        }
        if (minLength < 3 || maxLength > 7 || minLength > maxLength) {
            throw new IllegalArgumentException("captcha map length: от 3 до 7");
        }
        if (alphabet.chars().distinct().count() < 6
            || !alphabet.chars().allMatch(symbol -> Character.isLetterOrDigit(symbol) && CaptchaImage.supports((char) symbol))) {
            throw new IllegalArgumentException("captcha map alphabet: минимум 6 разных знаков из 0-9 и ABCDEFHKLMNPRTXYZ");
        }
    }

    public static CaptchaImageSettings defaults() {
        return new CaptchaImageSettings(TASKS, 4, 4, ALPHABET, CaptchaImage.EFFECTS, true);
    }
}
