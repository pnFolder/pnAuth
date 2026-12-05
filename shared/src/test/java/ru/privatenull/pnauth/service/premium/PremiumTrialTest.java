package ru.privatenull.pnauth.service.premium;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

class PremiumTrialTest {
    @Test
    void turnsItselfOffOnlyAfterTheDeadlineAndNotAfterALicensedLogin(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthRecord record = AuthRecord.registered(UUID.randomUUID(), "steve", "Steve",
                PasswordHash.pbkdf2("c2FsdA==", "aGFzaA==", 1), 1, "10.0.0.1");
            assertTrue(repository.create(record));
            repository.updatePremium(record.uniqueId(), true);

            PremiumTrial.start(repository, "steve", 1_000, 1);
            assertFalse(PremiumTrial.rollbackExpired(repository, record, 1_000));
            assertTrue(repository.findByUsername("steve").orElseThrow().premium());
            assertTrue(PremiumTrial.rollbackExpired(repository, record, 1_001));
            assertFalse(repository.findByUsername("steve").orElseThrow().premium());

            repository.updatePremium(record.uniqueId(), true);
            PremiumTrial.start(repository, "steve", 1_000, 1);
            PremiumTrial.clear(repository, "steve");
            assertFalse(PremiumTrial.rollbackExpired(repository, record, 9_999));
            assertTrue(repository.findByUsername("steve").orElseThrow().premium());
        }
    }
}
