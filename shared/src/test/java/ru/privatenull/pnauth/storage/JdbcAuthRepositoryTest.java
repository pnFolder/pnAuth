package ru.privatenull.pnauth.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.DialogPreference;

import java.nio.file.Path;
import java.util.UUID;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcAuthRepositoryTest {
    @Test
    void persistsAccountInSqlite(@TempDir Path temporaryDirectory) {
        Path database = temporaryDirectory.resolve("auth.db");
        UUID uniqueId = UUID.randomUUID();
        AuthRecord record = new AuthRecord(
            uniqueId,
            "steve",
            PasswordHash.pbkdf2("salt", "hash", 120_000),
            1000L,
            null
        );

        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + database, "", "")) {
            assertTrue(repository.create(record));
            assertEquals(record, repository.findByUniqueId(uniqueId).orElseThrow());
            assertEquals(record, repository.findByUsername("STEVE").orElseThrow());
            repository.updateLastLogin(uniqueId, 2000L);
            assertEquals(2000L, repository.findByUniqueId(uniqueId).orElseThrow().lastLoginAt());
            repository.updateDialogPreference(uniqueId, DialogPreference.DISABLED);
            assertEquals(DialogPreference.DISABLED, repository.findByUniqueId(uniqueId).orElseThrow().dialogPreference());
        }
    }

    @Test
    void persistsAndExpiresAddonDataInSqlite(@TempDir Path temporaryDirectory) {
        Path database = temporaryDirectory.resolve("addon.db");
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + database, "", "")) {
            String playerOwner = UUID.randomUUID().toString();
            repository.putAddonData("twofa", playerOwner, "provider", "TELEGRAM", null, 1_000L);
            repository.putAddonData("twofa", playerOwner, "telegram_id", "123456", null, 1_000L);
            repository.putAddonData("twofa", playerOwner, "pending_code", "999999", 5_000L, 1_000L);
            repository.putAddonData("other-addon", playerOwner, "provider", "DISCORD", null, 1_000L);

            assertEquals("TELEGRAM", repository.findAddonData("twofa", playerOwner, "provider", 2_000L).orElseThrow());
            assertEquals("DISCORD", repository.findAddonData("other-addon", playerOwner, "provider", 2_000L).orElseThrow());
            assertEquals("999999", repository.findAddonData("twofa", playerOwner, "pending_code", 4_999L).orElseThrow());

            // Overwrite existing key
            repository.putAddonData("twofa", playerOwner, "provider", "VK", null, 3_000L);
            assertEquals("VK", repository.findAddonData("twofa", playerOwner, "provider", 3_100L).orElseThrow());

            // Expired entry disappears from get and entries, and prune removes it
            assertTrue(repository.findAddonData("twofa", playerOwner, "pending_code", 5_000L).isEmpty());
            assertEquals(
                    Map.of("provider", "VK", "telegram_id", "123456"),
                    repository.findAddonEntries("twofa", playerOwner, 5_000L)
            );
            repository.pruneExpiredAddonData(5_000L);

            assertTrue(repository.deleteAddonData("twofa", playerOwner, "telegram_id"));
            assertTrue(repository.findAddonData("twofa", playerOwner, "telegram_id", 5_000L).isEmpty());
        }
    }
}
