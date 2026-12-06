package ru.privatenull.pnauth.security.password;

import at.favre.lib.crypto.bcrypt.BCrypt;
import de.mkammerer.argon2.Argon2;
import de.mkammerer.argon2.Argon2Factory;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.storage.PasswordHash;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.Function;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

public final class PasswordHasher {
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Сколько тяжёлых хешей считается одновременно. Без предела сотня входов после перезапуска занимает все ядра,
     * а с Argon2 ещё и гигабайты памяти. Остальные ждут своей очереди.
     */
    private static volatile Semaphore gate = new Semaphore(automaticParallelism(), true);
    private static volatile int parallelism = automaticParallelism();

    private PasswordHasher() {
    }

    /** {@code папке protection → hashing.max-parallel}; 0 — половина ядер. */
    public static void parallelism(int value) {
        parallelism = value > 0 ? value : automaticParallelism();
        gate = new Semaphore(parallelism, true);
    }

    public static int parallelism() {
        return parallelism;
    }

    private static int automaticParallelism() {
        return Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
    }

    private static <T> T inTurn(Supplier<T> work) {
        Semaphore current = gate;
        current.acquireUninterruptibly();
        try {
            return work.get();
        } finally {
            current.release();
        }
    }

    public static PasswordHash hash(String password, SecurityFile settings) {
        return inTurn(() -> switch (settings.HASHING.algorithm()) {
            case BCRYPT -> hashBcrypt(password, settings.HASHING.BCRYPT_COST);
            case ARGON2 -> hashArgon2(password, settings);
            case PBKDF2 -> hashPbkdf2(password, settings.HASHING.PBKDF2_ITERATIONS);
            default -> throw new IllegalStateException("Новые пароли этим алгоритмом не создаются");
        });
    }

    public static boolean matches(String password, PasswordHash expected) {
        if (password == null || expected == null || expected.hash().isBlank()) {
            return false;
        }
        try {
            return switch (expected.algorithm()) {
                case BCRYPT -> inTurn(() -> verifyBcrypt(password, expected.hash()));
                case ARGON2 -> inTurn(() -> verifyArgon2(password, expected.hash()));
                case PBKDF2 -> inTurn(() -> matchesPbkdf2(password, expected));
                case SHA256 -> matchesHex(sha256(password), expected.hash());
                case SHA256_AUTHME -> verifyAuthMeSha(password, expected.hash());
                case SHA512_SALTED -> verifySaltedSha512(password, expected.hash());
                case SHA256_PASSWORD_SALT -> verifyJoined(expected.hash(), salt -> sha256(password + salt));
                case SHA256_SALT_PASSWORD -> verifyJoined(expected.hash(), salt -> sha256(salt + password));
                case SHA512_PASSWORD_SALT -> verifyJoined(expected.hash(), salt -> sha512(password + salt));
                case SHA512_SALT_PASSWORD -> verifyJoined(expected.hash(), salt -> sha512(salt + password));
                case REMOTE, NONE -> false;
            };
        } catch (RuntimeException exception) {
            // A corrupt or legacy database entry must never crash the login worker.
            return false;
        }
    }

    /**
     * Returns whether a successfully verified hash should be replaced with the configured
     * password scheme. This upgrades imported fast hashes without requiring every player
     * to reset a password.
     */
    public static boolean needsRehash(PasswordHash hash, SecurityFile settings) {
        if (hash == null || settings == null) {
            return false;
        }
        if (settings.HASHING.algorithm() != hash.algorithm()) {
            return true;
        }
        return switch (settings.HASHING.algorithm()) {
            case PBKDF2 -> hash.iterations() != settings.HASHING.PBKDF2_ITERATIONS;
            case BCRYPT -> hash.iterations() != settings.HASHING.BCRYPT_COST;
            case ARGON2 -> hash.iterations() != settings.HASHING.ARGON2.ITERATIONS || !hash.hash().startsWith("$argon2id$");
            default -> true;
        };
    }

    private static PasswordHash hashBcrypt(String password, int cost) {
        char[] chars = password.toCharArray();
        try {
            return PasswordHash.bcrypt(BCrypt.withDefaults().hashToString(cost, chars), cost);
        } finally {
            Arrays.fill(chars, '\u0000');
        }
    }

    private static boolean verifyBcrypt(String password, String hash) {
        char[] chars = password.toCharArray();
        try {
            return BCrypt.verifyer().verify(chars, hash).verified;
        } finally {
            Arrays.fill(chars, '\u0000');
        }
    }

    private static PasswordHash hashPbkdf2(String password, int iterations) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return PasswordHash.pbkdf2(
                Base64.getEncoder().encodeToString(salt),
                Base64.getEncoder().encodeToString(derive(password, salt, iterations)),
                iterations
        );
    }

    private static boolean matchesPbkdf2(String password, PasswordHash expected) {
        byte[] salt = Base64.getDecoder().decode(expected.salt());
        byte[] actual = derive(password, salt, expected.iterations());
        byte[] stored = Base64.getDecoder().decode(expected.hash());
        return MessageDigest.isEqual(actual, stored);
    }

    private static PasswordHash hashArgon2(String password, SecurityFile settings) {
        Argon2 argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id);
        char[] chars = password.toCharArray();
        try {
            String hash = argon2.hash(
                    settings.HASHING.ARGON2.ITERATIONS,
                    settings.HASHING.ARGON2.MEMORY_KB,
                    settings.HASHING.ARGON2.PARALLELISM,
                    chars
            );
            return PasswordHash.argon2(hash, settings.HASHING.ARGON2.ITERATIONS);
        } finally {
            argon2.wipeArray(chars);
        }
    }

    private static boolean verifyArgon2(String password, String hash) {
        Argon2 argon2 = Argon2Factory.create(
                (hash != null && hash.startsWith("$argon2i$"))
                        ? Argon2Factory.Argon2Types.ARGON2i
                        : Argon2Factory.Argon2Types.ARGON2id
        );
        char[] chars = password.toCharArray();
        try {
            return argon2.verify(hash, chars);
        } finally {
            argon2.wipeArray(chars);
        }
    }

    private static boolean verifyAuthMeSha(String password, String hash) {
        if (hash.startsWith("$SHA$")) {
            String[] parts = hash.split("\\$", -1);
            if (parts.length != 4) {
                return false;
            }
            return matchesHex(sha256(hex(sha256(password)) + parts[2]), parts[3]);
        }
        return matchesHex(sha256(password), hash);
    }

    /** {@code соль$хеш}, где хеш — SHA-512 от (SHA-512 пароля + соль): перенесённые из других плагинов. */
    private static boolean verifySaltedSha512(String password, String stored) {
        String[] parts = stored.split("[$]", -1);
        return parts.length == 2 && matchesHex(sha512(hex(sha512(password)) + parts[0]), parts[1]);
    }

    private static boolean verifyJoined(String stored, Function<String, byte[]> digest) {
        String[] parts = stored.split("[$]", -1);
        return parts.length == 2 && matchesHex(digest.apply(parts[0]), parts[1]);
    }

    private static byte[] sha512(String value) {
        try {
            return MessageDigest.getInstance("SHA-512").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static boolean matchesHex(byte[] actual, String expected) {
        return MessageDigest.isEqual(actual, HexFormat.of().parseHex(expected));
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(String.format(Locale.ROOT, "%02x", value));
        }
        return result.toString();
    }

    private static byte[] derive(String password, byte[] salt, int iterations) {
        PBEKeySpec specification = new PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(specification)
                    .getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("PBKDF2 is unavailable", exception);
        } finally {
            specification.clearPassword();
        }
    }
}
