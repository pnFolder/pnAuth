package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.MultiAccountSettings;
import ru.privatenull.pnauth.event.AdmissionEvaluatedEvent;
import ru.privatenull.pnauth.event.UserRegisteredEvent;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.pnfolder.pnlibrary.api.events.bus.EventScope;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.privatenull.pnauth.event.AuthEvents.authEvents;

class MultiAccountAlertsTest {
    private static AuthRecord record(String name, String registeredIp, String lastIp) {
        return new AuthRecord(UUID.randomUUID(), name.toLowerCase(), name, new PasswordHash("s", "h", 1),
            1000L, null, false, registeredIp, lastIp, null, DialogPreference.AUTO);
    }

    @Test
    void tellsAdminsAboutNewAccountOnSharedIpAndThrottlesRefusals(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthRecord steve = record("Steve", "1.1.1.1", "1.1.1.1");
            AuthRecord alex = record("Alex", "2.2.2.2", "1.1.1.1");
            AuthRecord lonely = record("Lonely", "3.3.3.3", "3.3.3.3");
            repository.create(steve);
            repository.create(alex);
            repository.create(lonely);
            EventScope events = authEvents();
            List<String> console = new ArrayList<>();
            AtomicLong now = new AtomicLong(1_000_000L);
            try (MultiAccountAlerts alerts = new MultiAccountAlerts(events, null, repository, AuthMessages.load("en"),
                FeatureSettings.defaults(), Runnable::run, console::add, now::get)) {
                events.callEvent(new UserRegisteredEvent(steve.uniqueId(), "Steve", "1.1.1.1", false));
                assertEquals(1, console.size());
                assertTrue(console.get(0).contains("Steve") && console.get(0).contains("Alex")
                    && console.get(0).contains("1.1.1.1"), console.get(0));
                assertFalse(console.get(0).contains("Steve, "), "the new account itself is not in the list");

                // Один аккаунт на IP, регистрация админом, исключённый IP: молчим.
                events.callEvent(new UserRegisteredEvent(lonely.uniqueId(), "Lonely", "3.3.3.3", false));
                events.callEvent(new UserRegisteredEvent(steve.uniqueId(), "Steve", "1.1.1.1", true));
                events.callEvent(new UserRegisteredEvent(UUID.randomUUID(), "Local", "127.0.0.1", false));
                assertEquals(1, console.size());

                AdmissionDecision limit = new AdmissionDecision(false, false,
                    AdmissionDecision.Reason.REGISTERED_IP_LIMIT, List.of("Steve"));
                events.callEvent(new AdmissionEvaluatedEvent("Bot1", "1.1.1.1", limit));
                events.callEvent(new AdmissionEvaluatedEvent("Bot2", "1.1.1.1", limit));
                assertEquals(2, console.size(), "a bot reconnecting does not flood admins");
                assertTrue(console.get(1).contains("Bot1") && console.get(1).contains("Steve"), console.get(1));
                now.addAndGet(11 * 60_000L);
                events.callEvent(new AdmissionEvaluatedEvent("Bot3", "1.1.1.1",
                    new AdmissionDecision(false, false, AdmissionDecision.Reason.REGISTERED_IP_LIMIT)));
                assertEquals(3, console.size());
                assertTrue(console.get(2).contains("Steve") && !console.get(2).contains("Alex"),
                    "without names in the decision, only accounts registered from this IP: " + console.get(2));
            }
            events.callEvent(new UserRegisteredEvent(steve.uniqueId(), "Steve", "1.1.1.1", false));
            assertEquals(3, console.size(), "closed alerts no longer listen");
        }
    }

    @Test
    void respectsThresholdAndSwitch(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AuthRecord a = record("A", "1.1.1.1", "1.1.1.1");
            AuthRecord b = record("B", "1.1.1.1", "1.1.1.1");
            repository.create(a);
            repository.create(b);
            EventScope events = authEvents();
            List<String> console = new ArrayList<>();
            FeatureSettings threeOrMore = FeatureSettings.defaults().withMultiAccounts(new MultiAccountSettings(true, true, 3));
            try (MultiAccountAlerts alerts = new MultiAccountAlerts(events, null, repository, AuthMessages.load("en"),
                threeOrMore, Runnable::run, console::add)) {
                events.callEvent(new UserRegisteredEvent(b.uniqueId(), "B", "1.1.1.1", false));
                assertTrue(console.isEmpty(), "two accounts are below the threshold of three");
            }
            FeatureSettings off = FeatureSettings.defaults().withMultiAccounts(new MultiAccountSettings(true, false, 2));
            try (MultiAccountAlerts alerts = new MultiAccountAlerts(events, null, repository, AuthMessages.load("en"),
                off, Runnable::run, console::add)) {
                events.callEvent(new UserRegisteredEvent(b.uniqueId(), "B", "1.1.1.1", false));
                assertTrue(console.isEmpty());
            }
        }
    }

    @Test
    void togglesPerAdminAndShortensLongLists(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            UUID admin = UUID.randomUUID();
            assertFalse(MultiAccountAlerts.muted(repository, admin, 1L));
            assertFalse(MultiAccountAlerts.toggle(repository, admin, 1L));
            assertTrue(MultiAccountAlerts.muted(repository, admin, 2L));
            assertTrue(MultiAccountAlerts.toggle(repository, admin, 3L));
            assertFalse(MultiAccountAlerts.muted(repository, admin, 4L));
        }
        List<String> many = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            many.add("P" + i);
        }
        assertEquals("P1, P2, P3, P4, P5, P6, P7, P8, P9, P10 +2", MultiAccountAlerts.names(many));
        assertEquals("A, B", MultiAccountAlerts.names(List.of("A", "B")));
    }
}
