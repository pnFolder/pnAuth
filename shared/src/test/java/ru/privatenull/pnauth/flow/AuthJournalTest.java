package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import ru.privatenull.pnauth.config.settings.JournalSettings;
import ru.privatenull.pnauth.config.settings.LinkSettings;
import ru.privatenull.pnauth.event.PasswordChangedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserRegisteredEvent;
import ru.privatenull.pnauth.message.DisplayFormats;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.privatenull.pnauth.event.AuthEvents.authEvents;

class AuthJournalTest {
    @Test
    void writesEnabledJournalsAndRotatesBigFiles(@TempDir Path dir) throws Exception {
        EventScope events = authEvents();
        List<String> console = new ArrayList<>();
        JournalSettings settings = new JournalSettings("logs", 1L << 20,
            new JournalSettings.Part(true, false),
            new JournalSettings.Part(false, true),
            JournalSettings.Part.OFF);
        UUID steve = UUID.randomUUID();
        try (AuthJournal journal = new AuthJournal(events, dir, settings, DisplayFormats.defaults("ru"),
            Runnable::run, console::add, id -> "203.0.113.7")) {
            events.callEvent(new UserRegisteredEvent(steve, "Steve", "203.0.113.7", false));
            events.callEvent(new UserAuthenticatedEvent(steve, "Steve", UserAuthenticatedEvent.Cause.PASSWORD));
            events.callEvent(new PasswordChangedEvent(steve, "Steve", false));

            String registrations = Files.readString(dir.resolve("logs").resolve(AuthJournal.REGISTRATIONS));
            assertTrue(registrations.contains("Steve") && registrations.contains("203.0.113.7"), registrations);
            assertFalse(Files.exists(dir.resolve("logs").resolve(AuthJournal.LOGINS)), "logins go to console only");
            assertEquals(1, console.size());
            assertTrue(console.get(0).contains("вход Steve") && console.get(0).contains("password"), console.get(0));
            assertFalse(Files.exists(dir.resolve("logs").resolve(AuthJournal.PASSWORDS)), "password journal is off");

            Files.writeString(dir.resolve("logs").resolve(AuthJournal.REGISTRATIONS), "x".repeat((1 << 20) + 1));
            journal.append(AuthJournal.REGISTRATIONS, "new line");
            assertEquals("new line" + System.lineSeparator(),
                Files.readString(dir.resolve("logs").resolve(AuthJournal.REGISTRATIONS)));
            try (var files = Files.list(dir.resolve("logs"))) {
                assertTrue(files.anyMatch(file -> file.getFileName().toString().endsWith(".log.gz")));
            }
        }
    }

    @Test
    void linkServersAreCaseInsensitive() {
        LinkSettings settings = new LinkSettings(true, Duration.ofSeconds(3), Set.of("Secure", " "), "bypass");
        assertTrue(settings.requiresLink("secure"));
        assertFalse(settings.requiresLink("lobby"));
        assertEquals(Set.of("secure"), settings.servers());
    }
}
