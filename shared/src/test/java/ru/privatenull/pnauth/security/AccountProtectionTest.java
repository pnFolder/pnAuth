package ru.privatenull.pnauth.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountProtectionTest {
    @Test
    void remembersPlacesAndFreezingForgetsThem(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AccountProtection protection = new AccountProtection(repository, Clock.systemUTC());
            UUID id = UUID.randomUUID();
            assertFalse(protection.arrivedFromNewPlace(id, "1.1.1.1"), "the very first login is not news");
            assertFalse(protection.arrivedFromNewPlace(id, "1.1.1.1"));
            assertTrue(protection.arrivedFromNewPlace(id, "2.2.2.2"));

            assertFalse(protection.trusted(id, "1.1.1.1"));
            assertTrue(protection.trust(id, "1.1.1.1"));
            assertTrue(protection.trusted(id, "1.1.1.1"));
            assertFalse(protection.trusted(id, "2.2.2.2"));
            assertEquals(List.of("1.1.1.1"), protection.places(id));

            protection.settings(new AccountProtection.Settings(true, true, Duration.ZERO));
            assertFalse(protection.trusted(id, "1.1.1.1"), "turning the option off ignores old places");
            protection.settings(null);

            protection.freeze(id);
            assertTrue(protection.frozen(id));
            assertTrue(protection.places(id).isEmpty());
            assertFalse(protection.trust(id, "1.1.1.1"));
            assertTrue(protection.unfreeze(id));
            assertFalse(protection.frozen(id));
        }
    }
}
