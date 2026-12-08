package ru.privatenull.pnauth.security.password;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.storage.PasswordHash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Проверка по общеизвестным контрольным значениям: если BouncyCastle или перенос шагов сломается, тест упадёт. */
class LegacyDigestsTest {
    @Test
    void matchesPublishedTestVectorsForAbc() {
        assertEquals("da853b0d3f88d99b30283a69e6ded6bb", LegacyDigests.hex(LegacyChainStep.MD2, "abc"));
        assertEquals("a448017aaf21d8525fc10ae87aa6729d", LegacyDigests.hex(LegacyChainStep.MD4, "abc"));
        assertEquals("2aab1484e8c158f2bfb8c5ff41b57a525129131c957b5f93", LegacyDigests.hex(LegacyChainStep.TIGER, "abc"));
        assertEquals("bddd813c634239723171ef3fee98579b94964e3bb1cb3e427262c8c068d52319",
            LegacyDigests.hex(LegacyChainStep.BLAKE2B_256, "abc"));
        assertEquals("ba80a53f981c4d0d6a2797b69f12f6e94c212f14685ac4b74b12bb6fdbffa2d17d87c5392aab792dc252d5de4533cc9518d38aa8dbf1925ab92386edd4009923",
            LegacyDigests.hex(LegacyChainStep.BLAKE2B_512, "abc"));
        assertEquals("4e2448a4c6f486bb16b6562c73b4020bf3043e3a731bce721ae1b303d97e6d4c7181eebdb6c57e277d0e34957114cbd6c797fc9d95d8b582d225292076d4eef5",
            LegacyDigests.hex(LegacyChainStep.WHIRLPOOL, "abc"));
    }

    @Test
    void blakeLengthsFollowTheStepName() {
        assertEquals(40, LegacyDigests.hex(LegacyChainStep.BLAKE2B_160, "x").length());
        assertEquals(96, LegacyDigests.hex(LegacyChainStep.BLAKE2B_384, "x").length());
    }

    @Test
    void standardStepsAreNotHandledHere() {
        assertFalse(LegacyDigests.of(LegacyChainStep.MD5) != null);
        assertTrue(LegacyDigests.of(LegacyChainStep.MD2) != null);
    }

    @Test
    void newStepsKeepTheOldOrdinals() {
        // В базе лежат номера: порядок прежних шагов менять нельзя.
        assertEquals(0, LegacyChainStep.NONE.ordinal());
        assertEquals(11, LegacyChainStep.SHA3_512.ordinal());
        assertEquals(12, LegacyChainStep.MD2.ordinal());
    }

    @Test
    void chainWithAnOldPrimitiveVerifiesAPassword() {
        // md2(hex(md2(пароль)) + соль): две проходки через шаги MD2 и SALT.
        String salt = "s4lt";
        String first = LegacyDigests.hex(LegacyChainStep.MD2, "secret");
        String expected = LegacyDigests.hex(LegacyChainStep.MD2, first + salt);
        PasswordHash hash = PasswordHash.legacyChain(salt,
            java.util.List.of(LegacyChainStep.MD2, LegacyChainStep.SALT, LegacyChainStep.MD2), expected);
        assertTrue(PasswordHasher.matches("secret", hash));
        assertFalse(PasswordHasher.matches("other", hash));
    }
}
