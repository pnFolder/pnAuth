package ru.privatenull.pnauth.security.password;

import org.bouncycastle.crypto.Digest;
import org.bouncycastle.crypto.digests.Blake2bDigest;
import org.bouncycastle.crypto.digests.MD2Digest;
import org.bouncycastle.crypto.digests.MD4Digest;
import org.bouncycastle.crypto.digests.TigerDigest;
import org.bouncycastle.crypto.digests.WhirlpoolDigest;

import java.nio.charset.StandardCharsets;

/**
 * Редкие дайджесты шагов {@link LegacyChainStep}, которых нет в JCE. Берутся из BouncyCastle напрямую, без
 * регистрации провайдера в JVM, чтобы не мешать другим плагинам.
 */
final class LegacyDigests {
    private LegacyDigests() {
    }

    /** {@code null}, если шаг считается стандартным JCE (его обрабатывает {@link PasswordHasher}). */
    static Digest of(LegacyChainStep step) {
        return switch (step) {
            case MD2 -> new MD2Digest();
            case MD4 -> new MD4Digest();
            case TIGER -> new TigerDigest();
            case BLAKE2B_160 -> new Blake2bDigest(160);
            case BLAKE2B_256 -> new Blake2bDigest(256);
            case BLAKE2B_384 -> new Blake2bDigest(384);
            case BLAKE2B_512 -> new Blake2bDigest(512);
            case WHIRLPOOL -> new WhirlpoolDigest();
            default -> null;
        };
    }

    /** Дайджест строки (UTF-8) в нижнем hex, как у остальных шагов цепочки. */
    static String hex(LegacyChainStep step, String value) {
        Digest digest = of(step);
        if (digest == null) {
            throw new IllegalArgumentException("Шаг считается не здесь: " + step);
        }
        byte[] input = value.getBytes(StandardCharsets.UTF_8);
        digest.update(input, 0, input.length);
        byte[] out = new byte[digest.getDigestSize()];
        digest.doFinal(out, 0);
        StringBuilder text = new StringBuilder(out.length * 2);
        for (byte b : out) {
            text.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return text.toString();
    }
}
