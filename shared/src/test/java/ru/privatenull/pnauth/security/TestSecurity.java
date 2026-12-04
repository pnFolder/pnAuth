package ru.privatenull.pnauth.security;

import ru.privatenull.pnauth.config.files.SecurityFile;

import java.time.Duration;

/** security.yml для тестов: без дополнительных проверок и с быстрым хешем. */
public final class TestSecurity {
    private TestSecurity() {
    }

    public static SecurityFile of(int minLength, int maxLength, int maxAttempts, Duration lockout, int iterations) {
        SecurityFile file = SecurityFile.plain();
        file.PASSWORD.MIN_LENGTH = minLength;
        file.PASSWORD.MAX_LENGTH = maxLength;
        file.ATTEMPTS.MAX = maxAttempts;
        file.ATTEMPTS.LOCKOUT = lockout;
        file.HASHING.PBKDF2_ITERATIONS = iterations;
        return file;
    }
}
