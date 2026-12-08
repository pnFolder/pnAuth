package ru.privatenull.pnauth.security.password;

import java.util.Locale;

/**
 * Чем захеширован пароль. Имя значения — то, что лежит в базе и в копиях, поэтому имена не переименовывают.
 * Новые пароли можно создавать только тремя: {@link #PBKDF2}, {@link #BCRYPT}, {@link #ARGON2}. Остальные
 * приходят из других плагинов: проверяются и после удачного входа заменяются настроенным.
 */
public enum HashAlgorithm {
    PBKDF2(true),
    BCRYPT(true),
    ARGON2(true),
    /** SHA-256 пароля без соли, hex. */
    SHA256(false),
    /** AuthMe, JPremium, LibreLogin: {@code $SHA$соль$хеш}, SHA-256 от (SHA-256 пароля + соль). */
    SHA256_AUTHME(false),
    /** То же на SHA-512: {@code соль$хеш}. */
    SHA512_SALTED(false),
    /** {@code соль$хеш}, хеш от пароля, за которым идёт соль, и наоборот. */
    SHA256_PASSWORD_SALT(false),
    SHA256_SALT_PASSWORD(false),
    SHA512_PASSWORD_SALT(false),
    SHA512_SALT_PASSWORD(false),
    /** MD5 пароля без соли, hex. */
    MD5(false),
    /**
     * Цепочка хешей, перенесённая из плагина, который сам переносил пароли из третьего плагина: соль и
     * список примитивов записаны вместе с хешем, проверка повторяет цепочку на введённом пароле.
     */
    LEGACY_CHAIN(false),
    /** Пароль проверяет Hub: на прокси хеша нет. */
    REMOTE(false),
    /** Пароля нет или формат незнаком: войти по паролю нельзя. */
    NONE(false);

    private final boolean forNewPasswords;

    HashAlgorithm(boolean forNewPasswords) {
        this.forNewPasswords = forNewPasswords;
    }

    /** Можно ли выбрать в настройках для новых паролей. */
    public boolean forNewPasswords() {
        return forNewPasswords;
    }

    /** Значение из базы или копии; незнакомое становится {@link #NONE}. */
    public static HashAlgorithm fromStored(String value) {
        if (value == null) {
            return NONE;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            return NONE;
        }
    }
}
