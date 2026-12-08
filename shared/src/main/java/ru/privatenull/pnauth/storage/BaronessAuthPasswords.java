package ru.privatenull.pnauth.storage;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.security.password.LegacyChainStep;

/**
 * Разбирает пароли из {@code BARONESSAUTH_PROFILES.PASSWORD} (см. {@code docs/baronessauth-hash-algorithms.md}):
 * {@code [тег][данные тега]}, тег — 8 байт (0..10) или 2 байта (11, только {@code INTERNAL_BCRYPT_V5}).
 * Пустой результат — формат не поддержан (неизвестный тег или шаг цепочки, которого нет в {@link LegacyChainStep}):
 * аккаунт переносится без пароля, его задаёт администратор.
 */
final class BaronessAuthPasswords {
    private static final PasswordHash NONE = PasswordHash.none();
    private static final String BCRYPT_ALPHABET = "./ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final String STANDARD_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    /**
     * Соответствие номера шага у BaronessAuth (таблица {@code NX$Code} в докe) своему шагу: {@code null} —
     * примитив, который pnAuth не воспроизводит (SHA-0, Tiger2/128/160, Whirlpool 0 и 1, CRC).
     */
    private static final LegacyChainStep[] CHAIN_STEP_BY_BARONESSAUTH_ORDINAL = {
        LegacyChainStep.NONE,   // 0 NONE
        LegacyChainStep.SALT,   // 1 SALT
        LegacyChainStep.MD2,    // 2 MD2
        LegacyChainStep.MD4,    // 3 MD4
        LegacyChainStep.MD5,    // 4 MD5
        null,                   // 5 SHA0
        LegacyChainStep.SHA1,   // 6 SHA1
        LegacyChainStep.SHA224, // 7 SHA224
        LegacyChainStep.SHA256, // 8 SHA256
        LegacyChainStep.SHA384, // 9 SHA384
        LegacyChainStep.SHA512, // 10 SHA512
        LegacyChainStep.SHA3_224, // 11 SHA3_224
        LegacyChainStep.SHA3_256, // 12 SHA3_256
        LegacyChainStep.SHA3_384, // 13 SHA3_384
        LegacyChainStep.SHA3_512, // 14 SHA3_512
        LegacyChainStep.TIGER, null, null, null, // 15 Tiger; 16-18 Tiger2/Tiger128/Tiger160 не воспроизводятся
        LegacyChainStep.BLAKE2B_160, LegacyChainStep.BLAKE2B_256, // 19-20
        LegacyChainStep.BLAKE2B_384, LegacyChainStep.BLAKE2B_512, // 21-22
        null, null, LegacyChainStep.WHIRLPOOL, // 23-25 Whirlpool_0/1/2: берём последнюю редакцию (2); 0 и 1 нет
        null, null, null, null, null // 26-30 CRC8/16/24/32/64
    };

    private BaronessAuthPasswords() {
    }

    static PasswordHash read(byte[] stored) {
        if (stored == null || stored.length < 2) {
            return NONE;
        }
        try {
            return readTagged(stored);
        } catch (IOException | RuntimeException broken) {
            return NONE;
        }
    }

    private static PasswordHash readTagged(byte[] stored) throws IOException {
        long asLong = readLongBE(stored, 0);
        int tag;
        int offset;
        if (stored.length >= 8 && asLong >= 0 && asLong <= 10) {
            tag = (int) asLong;
            offset = 8;
        } else {
            tag = readUShortBE(stored, 0);
            offset = 2;
            if (tag != 11) {
                return NONE;
            }
        }
        byte[] body = new byte[stored.length - offset];
        System.arraycopy(stored, offset, body, 0, body.length);
        return switch (tag) {
            case 0, 1, 2 -> bcryptFromMcf(body); // GENERIC_BCRYPT, INTERNAL_BCRYPT_V1, V2
            case 3 -> PasswordHash.imported(HashAlgorithm.MD5, new String(body, StandardCharsets.UTF_8));
            case 4 -> PasswordHash.imported(HashAlgorithm.SHA256, new String(body, StandardCharsets.UTF_8));
            case 5 -> PasswordHash.argon2(new String(body, StandardCharsets.UTF_8), 0);
            case 6 -> legacyComposite(body);
            case 7 -> saltedDigest(body, HashAlgorithm.SHA512_SALTED, "%s$%s");
            case 8 -> saltedDigest(body, HashAlgorithm.SHA256_AUTHME, "$SHA$%s$%s");
            case 9, 10, 11 -> bcryptFromRaw(body); // INTERNAL_BCRYPT_V3, V4, V5
            default -> NONE;
        };
    }

    private static PasswordHash bcryptFromMcf(byte[] body) {
        try {
            return PasswordHash.fromBcrypt(new String(body, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException invalid) {
            return NONE;
        }
    }

    /** {@code [cost(1)][соль(16)][хеш(24, из них значимы 23)]}, формат BouncyCastle у V3/V4/V5. */
    private static PasswordHash bcryptFromRaw(byte[] body) {
        if (body.length < 1 + 16 + 23) {
            return NONE;
        }
        int cost = body[0] & 0xFF;
        byte[] salt = new byte[16];
        System.arraycopy(body, 1, salt, 0, 16);
        byte[] hash = new byte[23];
        System.arraycopy(body, 17, hash, 0, 23);
        String mcf = "$2a$" + String.format(Locale.ROOT, "%02d", cost) + "$" + bcryptBase64(salt) + bcryptBase64(hash);
        try {
            return PasswordHash.fromBcrypt(mcf);
        } catch (IllegalArgumentException invalid) {
            return NONE;
        }
    }

    /** Та же битовая раскладка, что у стандартного Base64, но с алфавитом bcrypt и без паддинга. */
    private static String bcryptBase64(byte[] bytes) {
        String standard = Base64.getEncoder().withoutPadding().encodeToString(bytes);
        StringBuilder result = new StringBuilder(standard.length());
        for (int i = 0; i < standard.length(); i++) {
            result.append(BCRYPT_ALPHABET.charAt(STANDARD_ALPHABET.indexOf(standard.charAt(i))));
        }
        return result.toString();
    }

    /** {@code writeUTF(соль), writeUTF(hex-хеш)}; порядок полей и итоговый вид строки зависят от шаблона. */
    private static PasswordHash saltedDigest(byte[] body, HashAlgorithm algorithm, String template) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(body))) {
            String salt = in.readUTF();
            String hash = in.readUTF();
            return PasswordHash.imported(algorithm, String.format(Locale.ROOT, template, salt, hash));
        } catch (IOException broken) {
            return NONE;
        }
    }

    private static PasswordHash legacyComposite(byte[] body) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(body))) {
            String salt = in.readUTF();
            String expectedHash = in.readUTF();
            int count = in.readInt();
            List<LegacyChainStep> steps = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                int ordinal = in.readInt();
                if (ordinal < 0 || ordinal >= CHAIN_STEP_BY_BARONESSAUTH_ORDINAL.length) {
                    return NONE;
                }
                LegacyChainStep step = CHAIN_STEP_BY_BARONESSAUTH_ORDINAL[ordinal];
                if (step == null) {
                    // Примитив, которого pnAuth не воспроизводит (см. список в классе) — цепочку не повторить.
                    return NONE;
                }
                steps.add(step);
            }
            return PasswordHash.legacyChain(salt, steps, expectedHash);
        } catch (IOException broken) {
            return NONE;
        }
    }

    private static long readLongBE(byte[] data, int offset) {
        long value = 0;
        for (int i = 0; i < 8; i++) {
            value = (value << 8) | (data[offset + i] & 0xFFL);
        }
        return value;
    }

    private static int readUShortBE(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }
}
