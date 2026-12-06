package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.time.Clock;
import ru.privatenull.pnauth.message.ViewPreferences;
import ru.privatenull.pnauth.service.core.AuthAttempts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.privatenull.pnauth.event.AuthEvents.authEvents;

class LoginSecurityTest {
    @Test
    void remembersGuessingUntilThePlayerAnswers(@TempDir Path dir) {
        ru.privatenull.pnauth.message.Messages.use(AuthMessages.load("ru"));
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            List<Integer> alerts = new ArrayList<>();
            UUID id = UUID.randomUUID();
            try (LoginHistory history = new LoginHistory(authEvents(), null, repository, AuthMessages.load("ru"),
                (player, ip, count) -> alerts.add(count), Runnable::run, now::get,
                Duration.ZERO)) {
                // Две свои опечатки с того же IP: молчим и забываем.
                history.record(id, "1.1.1.1", LoginHistory.Kind.PASSWORD);
                history.record(id, "1.1.1.1", LoginHistory.Kind.PASSWORD);
                assertTrue(history.pending(id, "1.1.1.1").isEmpty());
                assertTrue(alerts.isEmpty());

                for (int i = 0; i < 5; i++) {
                    history.record(id, "6.6.6.6", LoginHistory.Kind.PASSWORD);
                }
                assertEquals(List.of(3), alerts, "messenger is told once, not on every attempt");
                assertEquals(5, history.pending(id, "1.1.1.1").get(0).count());
                assertTrue(LoginHistory.describe(LoginHistory.read(repository, id, now.get()), AuthMessages.load("ru"), false).size() >= 3);

                // Дата и IP спрятаны под наведением, пока игрок не выбрал «Показывать»; выбор сохраняется.
                var hidden = LoginHistory.describe(LoginHistory.read(repository, id, now.get()), AuthMessages.load("ru"), false);
                assertTrue(hidden.stream().anyMatch(line -> line.contains("•••") && line.contains("hover:show_text")), hidden.toString());
                assertTrue(hidden.get(hidden.size() - 1).contains("/pnauth security show"));
                var views = new ViewPreferences(repository);
                assertFalse(views.revealsSecurity(id));
                views.revealSecurity(id, true);
                assertTrue(new ViewPreferences(repository).revealsSecurity(id));
                var open = LoginHistory.describe(LoginHistory.read(repository, id, now.get()), AuthMessages.load("ru"), true);
                assertTrue(open.stream().anyMatch(line -> line.contains("6.6.6.6") && !line.contains("•••")), open.toString());

                assertTrue(LoginHistory.acknowledge(repository, id, now.get()));
                assertTrue(history.pending(id, "1.1.1.1").isEmpty());
                assertFalse(LoginHistory.read(repository, id, now.get()).isEmpty(), "history stays viewable");

                // Отказ в мессенджере виден даже один.
                history.record(id, "6.6.6.6", LoginHistory.Kind.DENIED);
                assertEquals(1, history.pending(id, "6.6.6.6").size());
            }
        }
    }

    @Test
    void oneAccountPlaysThroughOneProxy(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            UUID id = UUID.randomUUID();
            List<UUID> kicked = new ArrayList<>();
            EventScope first = authEvents();
            EventScope second = authEvents();
            try (OnlinePresence one = new OnlinePresence(first, repository, "one", player -> true, kicked::add, Runnable::run, now::get);
                 OnlinePresence two = new OnlinePresence(second, repository, "two", player -> true, kicked::add, Runnable::run, now::get)) {
                first.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                assertTrue(two.heldElsewhere("steve"));
                assertFalse(one.heldElsewhere("Steve"));
                second.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                assertEquals(List.of(id), kicked, "the first one stays");

                // Упавший прокси перестаёт обновлять отметку, и она гаснет.
                now.addAndGet(OnlinePresence.LIFETIME_MILLIS + 1);
                assertFalse(two.heldElsewhere("Steve"));
                one.refresh();
                assertTrue(two.heldElsewhere("Steve"));
                one.release(id);
                assertFalse(two.heldElsewhere("Steve"));

                // Пока первый молчал, ник занял второй: давний игрок остаётся, новичка выгоняют.
                first.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                now.addAndGet(OnlinePresence.LIFETIME_MILLIS + 1);
                UUID other = UUID.randomUUID();
                second.callEvent(new UserAuthenticatedEvent(other, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                one.refreshNow();
                assertEquals(List.of(id), kicked, "давнего игрока не трогают");
                two.refreshNow();
                assertEquals(List.of(id, other), kicked, "новичка выгнали на его прокси");
                one.refreshNow();
                assertEquals(1, one.held());
                assertEquals(0, two.held());
                assertTrue(two.heldElsewhere("Steve"));
            }
        }
    }

    @Test
    void theSameNodeIdOnTwoProxiesStillProtects(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            List<UUID> kicked = new ArrayList<>();
            EventScope first = authEvents();
            try (OnlinePresence one = new OnlinePresence(first, repository, "server-1", player -> true, kicked::add, Runnable::run);
                 OnlinePresence two = new OnlinePresence(authEvents(), repository, "server-1", player -> true, kicked::add, Runnable::run)) {
                first.callEvent(new UserAuthenticatedEvent(UUID.randomUUID(), "Alex", UserAuthenticatedEvent.Cause.values()[0]));
                assertTrue(two.heldElsewhere("alex"), "copied network.yml must not switch the protection off");
                assertFalse(one.instance().equals(two.instance()));
            }
        }
    }

    @Test
    void claimIsTakenByOneNodeOnly(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            assertEquals("a", repository.claimAddonData(OnlinePresence.NAMESPACE, "steve", "node", "a", 2_000L, 1_000L));
            assertEquals("a", repository.claimAddonData(OnlinePresence.NAMESPACE, "steve", "node", "b", 2_000L, 1_500L));
            assertEquals("a", repository.claimAddonData(OnlinePresence.NAMESPACE, "steve", "node", "a", 3_000L, 1_600L));
            assertFalse(repository.releaseAddonData(OnlinePresence.NAMESPACE, "steve", "node", "b", 1_700L));
            assertEquals("b", repository.claimAddonData(OnlinePresence.NAMESPACE, "steve", "node", "b", 5_000L, 3_000L),
                "an expired mark is free");
            assertTrue(repository.releaseAddonData(OnlinePresence.NAMESPACE, "steve", "node", "b", 3_100L));
        }
    }

    @Test
    void lockoutKeepsOutOnlyTheGuessingIp() {
        var attempts = new AuthAttempts(2, Duration.ofMinutes(1), Clock.systemUTC());
        UUID id = UUID.randomUUID();
        attempts.fail(id, "6.6.6.6");
        assertTrue(attempts.fail(id, "6.6.6.6"));
        assertTrue(attempts.lockedSecondsFrom(id, "6.6.6.6") > 0);
        assertEquals(0, attempts.lockedSecondsFrom(id, "1.1.1.1"), "the owner is not kept out by someone else's guessing");
    }
}
