package ru.privatenull.pnauth.storage;

import ru.privatenull.pnauth.security.password.HashAlgorithm;

/**
 * Пароли JPremium и LibreLogin в виде, который понимает pnAuth. Пустой результат — формат не поддержан:
 * аккаунт переносится без пароля (ник остаётся занят), пароль задаёт администратор.
 */
final class MigratedPasswords {
    private static final PasswordHash NONE = PasswordHash.none();

    private MigratedPasswords() {
    }

    /** {@code SHA256$соль$хеш}, {@code SHA512$соль$хеш} или bcrypt с приставкой {@code BCRYPT} вместо {@code $2a}. */
    static PasswordHash jpremium(String stored) {
        if (stored == null) {
            return NONE;
        }
        if (stored.startsWith("BCRYPT$")) {
            return bcrypt("$2a" + stored.substring("BCRYPT".length()));
        }
        String[] parts = stored.split("[$]", -1);
        return parts.length == 3 ? salted(parts[0], parts[1], parts[2]) : NONE;
    }

    /** BCrypt-2A лежит как {@code стоимость$хеш} и соль отдельно; SHA — хеш и соль. */
    static PasswordHash libreLogin(String algorithm, String hash, String salt) {
        if (algorithm == null || hash == null || salt == null) {
            return NONE;
        }
        if ("BCrypt-2A".equals(algorithm)) {
            int split = hash.indexOf('$');
            return split < 0 ? NONE : bcrypt("$2a$" + hash.substring(0, split) + "$" + salt + hash.substring(split + 1));
        }
        return salted(algorithm.replace("-", ""), salt, hash);
    }

    private static PasswordHash bcrypt(String value) {
        try {
            return PasswordHash.fromBcrypt(value);
        } catch (IllegalArgumentException broken) {
            return NONE;
        }
    }

    /** SHA от (SHA пароля + соль): у SHA-256 это тот же вид, что и в AuthMe. */
    private static PasswordHash salted(String algorithm, String salt, String hash) {
        if ("SHA256".equals(algorithm) && hash.matches("[0-9a-fA-F]{64}")) {
            return PasswordHash.imported(HashAlgorithm.SHA256_AUTHME, "$SHA$" + salt + "$" + hash);
        }
        if ("SHA512".equals(algorithm) && hash.matches("[0-9a-fA-F]{128}")) {
            return PasswordHash.imported(HashAlgorithm.SHA512_SALTED, salt + "$" + hash);
        }
        return NONE;
    }
}
