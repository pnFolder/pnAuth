package ru.privatenull.pnauth.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.DialogPreference;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthBackupServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);

    private static AuthRecord record(String name, String ip) {
        return new AuthRecord(UUID.randomUUID(), name.toLowerCase(), name, PasswordHash.pbkdf2("salt", "hash-" + name, 1000),
            1000L, 2000L, false, ip, ip, "secret-" + name, DialogPreference.AUTO);
    }

    @Test
    void forcedRestoreReplacesAccountsAndKeepsACopyOfTheOldOnes(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthRecord steve = record("Steve", "1.1.1.1");
            repository.create(steve);
            AuthBackupService backups = new AuthBackupService(repository, dir.resolve("backups"), CLOCK, Runnable::run);
            String name = backups.create("good one").join().name();
            assertEquals("good one", backups.info(name).join().comment());

            repository.updatePassword(steve.uniqueId(), PasswordHash.pbkdf2("salt", "changed", 1000));
            assertEquals(1, backups.restore(name).join().skipped());
            assertEquals("changed", repository.findByUsername("steve").orElseThrow().passwordHash().hash());

            assertEquals(1, backups.restoreOver(name).join().accounts());
            assertEquals("hash-Steve", repository.findByUsername("steve").orElseThrow().passwordHash().hash());
            assertEquals(2, backups.list().join().size(), "the state before replacing is saved");
        }
    }

    @Test
    void restoresDeletedAccountWithCodesAndBindingsButKeepsExistingOnes(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthRecord steve = record("Steve", "1.1.1.1");
            AuthRecord alex = record("Alex", "2.2.2.2");
            repository.create(steve);
            repository.create(alex);
            repository.addRecoveryCode(steve.uniqueId(), "code-1");
            repository.putAddonData("pnauth-tg-chat", steve.uniqueId().toString(), "account", "42", null, 1000L);
            AuthBackupService backups = new AuthBackupService(repository, dir.resolve("backups"), CLOCK, Runnable::run);

            AuthBackupService.Backup backup = backups.createNow();
            assertEquals(2, backup.accounts());
            assertTrue(backup.name().startsWith(AuthBackupService.PREFIX));

            repository.clearRecoveryCodes(steve.uniqueId());
            repository.deleteAddonData("pnauth-tg-chat", steve.uniqueId().toString(), "account");
            repository.deleteByUniqueId(steve.uniqueId());
            repository.updatePassword(alex.uniqueId(), PasswordHash.pbkdf2("salt", "fresh", 1000));

            AuthBackupService.Restored restored = backups.restoreNow(backup.name());
            assertEquals(1, restored.accounts());
            assertEquals(1, restored.skipped());
            assertEquals(1, restored.addonRows());
            assertEquals(steve, repository.findByUniqueId(steve.uniqueId()).orElseThrow());
            assertTrue(repository.consumeRecoveryCode(steve.uniqueId(), "code-1"));
            assertEquals("42", repository.findAddonData("pnauth-tg-chat", steve.uniqueId().toString(), "account", 3000L)
                .orElseThrow());
            assertEquals("fresh", repository.findByUniqueId(alex.uniqueId()).orElseThrow().passwordHash().hash());
        }
    }

    @Test
    void listsNewestFirstAndPrunesOldOnes(@TempDir Path dir) throws Exception {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            Path folder = dir.resolve("backups");
            AuthBackupService backups = new AuthBackupService(repository, folder, CLOCK, Runnable::run);
            for (int i = 0; i < 4; i++) {
                AuthBackupService.Backup backup = backups.createNow();
                Files.setLastModifiedTime(folder.resolve(backup.name()), FileTime.fromMillis(1_000_000L * (i + 1)));
            }
            Files.writeString(folder.resolve("notes.txt"), "not a backup");
            List<AuthBackupService.Backup> all = backups.listNow();
            assertEquals(4, all.size());
            assertTrue(all.get(0).createdAt().isAfter(all.get(3).createdAt()));

            assertEquals(2, backups.pruneNow(2));
            List<AuthBackupService.Backup> left = backups.listNow();
            assertEquals(List.of(all.get(0).name(), all.get(1).name()), left.stream().map(AuthBackupService.Backup::name).toList());
            assertTrue(Files.exists(folder.resolve("notes.txt")));
        }
    }

    @Test
    void refusesNamesOutsideBackupFolder(@TempDir Path dir) throws Exception {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthBackupService backups = new AuthBackupService(repository, dir.resolve("backups"), CLOCK, Runnable::run);
            Files.writeString(dir.resolve("pnauth-x.json.gz"), "outside");
            assertThrows(IllegalArgumentException.class, () -> backups.restoreNow("../pnauth-x.json.gz"));
            assertThrows(IllegalArgumentException.class, () -> backups.restoreNow("pnauth-missing"));
            assertThrows(IllegalArgumentException.class, () -> backups.restoreNow("config.yml"));
            assertFalse(Files.exists(dir.resolve("backups").resolve("config.yml")));
        }
    }

    @Test
    void findsAccountsByRegistrationOrLastIp(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthRecord steve = record("Steve", "1.1.1.1");
            AuthRecord alex = record("Alex", "2.2.2.2");
            repository.create(steve);
            repository.create(alex);
            repository.updateLastIp(alex.uniqueId(), "1.1.1.1");
            assertEquals(List.of("alex", "steve"),
                repository.findByIp("1.1.1.1").stream().map(AuthRecord::username).toList());
            assertEquals(List.of("alex"), repository.findByIp("2.2.2.2").stream().map(AuthRecord::username).toList());
            assertTrue(repository.findByIp("9.9.9.9").isEmpty());
        }
    }
}
