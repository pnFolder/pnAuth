package ru.privatenull.pnauth.storage;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.security.password.LegacyChainStep;

/**
 * Хеш пароля. {@code salt} заполнен только у PBKDF2: у остальных соль внутри {@code hash}.
 * {@code iterations} — повторы PBKDF2 и Argon2 или стоимость bcrypt, 0 — неизвестно.
 */
public record PasswordHash(HashAlgorithm algorithm, String salt, String hash, int iterations) {
    private static final Pattern BCRYPT_STRING =
        Pattern.compile("[$]2[abxy][$](0[4-9]|[12][0-9]|3[01])[$][./A-Za-z0-9]{53}");

    public PasswordHash {
        Objects.requireNonNull(algorithm, "algorithm");
        salt = salt == null ? "" : salt;
        hash = hash == null ? "" : hash;
    }

    public static PasswordHash pbkdf2(String salt, String hash, int iterations) {
        return new PasswordHash(HashAlgorithm.PBKDF2, salt, hash, iterations);
    }

    public static PasswordHash bcrypt(String hash, int cost) {
        return new PasswordHash(HashAlgorithm.BCRYPT, "", hash, cost);
    }

    /** Готовый хеш из другого плагина в виде {@code $2a$12$...}; стоимость берётся из самой строки. */
    public static PasswordHash fromBcrypt(String hash) {
        if (hash == null || !BCRYPT_STRING.matcher(hash).matches()) {
            throw new IllegalArgumentException("Это не строка bcrypt вида $2a$12$...");
        }
        return bcrypt(hash, Integer.parseInt(hash.substring(4, 6)));
    }

    public static PasswordHash argon2(String hash, int iterations) {
        return new PasswordHash(HashAlgorithm.ARGON2, "", hash, iterations);
    }

    /** Хеш, перенесённый из другого плагина: всё нужное для проверки лежит в самой строке. */
    public static PasswordHash imported(HashAlgorithm algorithm, String hash) {
        return new PasswordHash(algorithm, "", hash, 0);
    }

    /** Пароля нет: войти по нему нельзя. */
    public static PasswordHash none() {
        return imported(HashAlgorithm.NONE, "");
    }

    /**
     * Цепочка хешей из другого плагина: шаги по порядку (их смысл — в {@code LegacyChainStep}), затем
     * ожидаемый итоговый хеш. {@code salt} — соль, которую используют те шаги цепочки, что её добавляют.
     */
    public static PasswordHash legacyChain(String salt, List<LegacyChainStep> steps, String expectedHash) {
        String encodedSteps = steps.stream().map(step -> Integer.toString(step.ordinal())).collect(Collectors.joining(","));
        return new PasswordHash(HashAlgorithm.LEGACY_CHAIN, salt == null ? "" : salt, encodedSteps + ";" + expectedHash, 0);
    }
}
