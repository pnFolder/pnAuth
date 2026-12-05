package ru.privatenull.pnauth.security.password;

import java.util.Arrays;
import ru.privatenull.pnauth.security.TestSecurity;
import ru.privatenull.pnauth.config.files.SecurityFile;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {
    @Test
    void verifiesImportedAuthMeHashes() {
        PasswordHash stored = PasswordHash.imported(HashAlgorithm.SHA256_AUTHME, "$SHA$0123456789abcdef$8a7973a686819e59953a49e2834757647a7d616a394fd3ade3d10c9b4a40e54f");
        assertTrue(PasswordHasher.matches("correct-password", stored));
        assertFalse(PasswordHasher.matches("wrong-password", stored));
        assertFalse(PasswordHasher.matches("correct-password", PasswordHash.imported(HashAlgorithm.SHA256_AUTHME, "$SHA$salt$invalid")));
    }

    @Test
    void supportsConfiguredPasswordAlgorithms() {
        for (HashAlgorithm algorithm : Arrays.stream(HashAlgorithm.values()).filter(HashAlgorithm::forNewPasswords).toList()) {
            SecurityFile settings = TestSecurity.of(4, 64, 5, Duration.ofMinutes(1), 10_000);
            settings.HASHING.ALGORITHM = algorithm.name();
            settings.HASHING.BCRYPT_COST = 4;
            settings.HASHING.ARGON2.ITERATIONS = 1;
            settings.HASHING.ARGON2.MEMORY_KB = 8_192;
            PasswordHash hash = PasswordHasher.hash("correct-password", settings);
            assertTrue(PasswordHasher.matches("correct-password", hash), algorithm.name());
            assertFalse(PasswordHasher.matches("wrong-password", hash), algorithm.name());
            if (algorithm == HashAlgorithm.ARGON2) {
                assertTrue(hash.hash().startsWith("$argon2id$"));
            }
        }
    }

    @Test
    void rejectsMalformedStoredHashesWithoutThrowing() {
        assertFalse(PasswordHasher.matches("password", new PasswordHash(HashAlgorithm.PBKDF2, "not-base64", "also-not-base64", 1)));
        assertFalse(PasswordHasher.matches("password", new PasswordHash(HashAlgorithm.NONE, "", "hash", 1)));
    }

    @Test
    void marksLegacyHashesForUpgradeAfterTheyAreVerified() {
        SecurityFile settings = TestSecurity.of(4, 64, 5, Duration.ofMinutes(1), 10_000);
        assertTrue(PasswordHasher.needsRehash(PasswordHash.imported(HashAlgorithm.SHA256, "hash"), settings));
        assertFalse(PasswordHasher.needsRehash(PasswordHasher.hash("password", settings), settings));
    }
}
