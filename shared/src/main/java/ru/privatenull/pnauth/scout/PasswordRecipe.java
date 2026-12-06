package ru.privatenull.pnauth.scout;

import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.security.password.PasswordHasher;
import ru.privatenull.pnauth.storage.PasswordHash;

/**
 * Как из строки чужой базы получить пароль, понятный pnAuth. Следопыт пробует рецепты по очереди на
 * известном пароле тестового игрока: подошёл — значит игроки смогут войти.
 */
public enum PasswordRecipe {
    BCRYPT, ARGON2, AUTHME_SHA256, JPREMIUM, LIBRELOGIN_BCRYPT, SHA256, SHA256_DOUBLE_SALT, SHA512_DOUBLE_SALT,
    SHA256_PASSWORD_SALT, SHA256_SALT_PASSWORD, SHA512_PASSWORD_SALT, SHA512_SALT_PASSWORD;

    /** Хеш в виде pnAuth или {@link PasswordHash#none()}, если строка не подходит этому рецепту. */
    public PasswordHash convert(String stored, String salt) {
        if (stored == null || stored.isBlank()) {
            return PasswordHash.none();
        }
        String value = stored.trim();
        String own = salt == null ? "" : salt.trim();
        try {
            return switch (this) {
                case BCRYPT -> PasswordHash.fromBcrypt(value);
                case ARGON2 -> value.startsWith("$argon2") ? PasswordHash.argon2(value, 0) : PasswordHash.none();
                case AUTHME_SHA256 -> value.startsWith("$SHA$")
                    ? PasswordHash.imported(HashAlgorithm.SHA256_AUTHME, value) : PasswordHash.none();
                case JPREMIUM -> jpremium(value);
                case LIBRELOGIN_BCRYPT -> {
                    int split = value.indexOf('$');
                    yield split < 0 || own.isEmpty() ? PasswordHash.none()
                        : PasswordHash.fromBcrypt("$2a$" + value.substring(0, split) + "$" + own + value.substring(split + 1));
                }
                case SHA256 -> hex(value, 64) ? PasswordHash.imported(HashAlgorithm.SHA256, value) : PasswordHash.none();
                case SHA256_DOUBLE_SALT -> salted(HashAlgorithm.SHA256_AUTHME, "$SHA$", value, own, 64);
                case SHA512_DOUBLE_SALT -> salted(HashAlgorithm.SHA512_SALTED, "", value, own, 128);
                case SHA256_PASSWORD_SALT -> salted(HashAlgorithm.SHA256_PASSWORD_SALT, "", value, own, 64);
                case SHA256_SALT_PASSWORD -> salted(HashAlgorithm.SHA256_SALT_PASSWORD, "", value, own, 64);
                case SHA512_PASSWORD_SALT -> salted(HashAlgorithm.SHA512_PASSWORD_SALT, "", value, own, 128);
                case SHA512_SALT_PASSWORD -> salted(HashAlgorithm.SHA512_SALT_PASSWORD, "", value, own, 128);
            };
        } catch (IllegalArgumentException wrongShape) {
            return PasswordHash.none();
        }
    }

    boolean matches(String password, String stored, String salt) {
        return PasswordHasher.matches(password, convert(stored, salt));
    }

    private static PasswordHash jpremium(String value) {
        if (value.startsWith("BCRYPT$")) {
            return PasswordHash.fromBcrypt("$2a" + value.substring("BCRYPT".length()));
        }
        String[] parts = value.split("[$]", -1);
        if (parts.length != 3) {
            return PasswordHash.none();
        }
        return switch (parts[0]) {
            case "SHA256" -> salted(HashAlgorithm.SHA256_AUTHME, "$SHA$", parts[2], parts[1], 64);
            case "SHA512" -> salted(HashAlgorithm.SHA512_SALTED, "", parts[2], parts[1], 128);
            default -> PasswordHash.none();
        };
    }

    /** Соль берётся из своего столбца или из той же строки: {@code хеш$соль}, {@code хеш:соль}. */
    private static PasswordHash salted(HashAlgorithm algorithm, String prefix, String value, String salt, int length) {
        String hash = value;
        String used = salt;
        if (used.isEmpty()) {
            String[] parts = value.split("[$:@]", 2);
            if (parts.length != 2) {
                return PasswordHash.none();
            }
            boolean hashFirst = hex(parts[0], length);
            hash = hashFirst ? parts[0] : parts[1];
            used = hashFirst ? parts[1] : parts[0];
        }
        if (!hex(hash, length) || used.contains("$")) {
            return PasswordHash.none();
        }
        return PasswordHash.imported(algorithm, prefix + used + "$" + hash);
    }

    private static boolean hex(String value, int length) {
        return value.length() == length && value.matches("[0-9a-fA-F]+");
    }
}
