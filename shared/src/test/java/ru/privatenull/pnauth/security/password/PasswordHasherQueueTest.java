package ru.privatenull.pnauth.security.password;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.settings.AuthSettings;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherQueueTest {
    @Test
    void everyQueuedCheckStillGetsItsAnswer() {
        PasswordHasher.parallelism(1);
        try {
            PasswordHash hash = PasswordHasher.hash("secret123", AuthSettings.defaults());
            List<CompletableFuture<Boolean>> checks = IntStream.range(0, 8)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> PasswordHasher.matches("secret123", hash))).toList();
            assertTrue(checks.stream().allMatch(CompletableFuture::join));
        } finally {
            PasswordHasher.parallelism(0);
        }
    }
}
