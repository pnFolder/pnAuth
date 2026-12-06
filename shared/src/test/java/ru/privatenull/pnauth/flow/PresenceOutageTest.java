package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.service.SecurityIncidents.Incident;
import ru.privatenull.pnauth.service.SecurityIncidents.Kind;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.privatenull.pnauth.event.AuthEvents.authEvents;

class PresenceOutageTest {
    /** Хранилище, которое можно «отключить»: как база за оборванной сетью. */
    private static PresenceStore flaky(PresenceStore real, AtomicBoolean down) {
        return new PresenceStore() {
            @Override
            public Optional<String> find(String namespace, String owner, String key, long now) {
                check();
                return real.find(namespace, owner, key, now);
            }

            @Override
            public java.util.Map<String, String> entries(String namespace, String owner, long now) {
                check();
                return real.entries(namespace, owner, now);
            }

            @Override
            public String claim(String namespace, String owner, String key, String value, long expiresAt, long now) {
                check();
                return real.claim(namespace, owner, key, value, expiresAt, now);
            }

            @Override
            public void release(String namespace, String owner, String key, String value, long now) {
                check();
                real.release(namespace, owner, key, value, now);
            }

            private void check() {
                if (down.get()) {
                    throw new IllegalStateException("база недоступна");
                }
            }
        };
    }

    @Test
    void shortTimeoutIsRaisedToTheSafeMinimum() {
        try {
            OnlinePresence.timeout(Duration.ofSeconds(5));
            assertEquals(Duration.ofMillis(3_000), OnlinePresence.refreshEvery());
            OnlinePresence.timeout(Duration.ofSeconds(30));
            assertEquals(Duration.ofSeconds(6), OnlinePresence.refreshEvery());
        } finally {
            OnlinePresence.timeout(Duration.ofMillis(OnlinePresence.LIFETIME_MILLIS));
        }
    }

    @Test
    void lostConnectionIsReportedAndTheDoubleLoginIsCaughtOnReturn(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            AtomicBoolean down = new AtomicBoolean();
            UUID id = UUID.randomUUID();
            List<UUID> kicked = new ArrayList<>();
            List<Incident> seen = new ArrayList<>();
            EventScope first = authEvents();
            EventScope second = authEvents();
            PresenceStore shared = PresenceStore.of(repository);
            try (OnlinePresence one = new OnlinePresence(first, flaky(shared, down), "one", player -> true, kicked::add, Runnable::run, now::get);
                 OnlinePresence two = new OnlinePresence(second, shared, "two", player -> true, kicked::add, Runnable::run, now::get)) {
                one.incidents(seen::add);
                first.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));

                // Короткий сбой: срок отметки ещё не вышел, тревоги нет.
                down.set(true);
                now.addAndGet(OnlinePresence.LIFETIME_MILLIS / 2);
                one.refreshNow();
                assertTrue(seen.isEmpty(), seen.toString());
                assertFalse(one.lost());

                // Новых игроков, пока базы нет, этот прокси не пускает.
                assertThrows(IllegalStateException.class, () -> one.heldElsewhere("Alex"));

                // Сбой длиннее срока: один раз сообщаем, второе обновление не повторяет.
                now.addAndGet(OnlinePresence.LIFETIME_MILLIS);
                one.refreshNow();
                one.refreshNow();
                assertEquals(List.of(Kind.LEASE_LOST), seen.stream().map(Incident::kind).toList());
                assertTrue(one.lost());

                // Пока первый молчал, ник занял второй прокси.
                UUID other = UUID.randomUUID();
                second.callEvent(new UserAuthenticatedEvent(other, "Steve", UserAuthenticatedEvent.Cause.values()[0]));

                // Связь вернулась: первое же обновление находит двойника; давний игрок остаётся, новичка просят уйти.
                down.set(false);
                one.refreshNow();
                assertTrue(kicked.isEmpty(), kicked.toString());
                assertFalse(one.lost());
                assertEquals(List.of(Kind.LEASE_LOST, Kind.DUPLICATE, Kind.RECOVERED), seen.stream().map(Incident::kind).toList());
                assertTrue(seen.get(2).detail().contains("остаются как давние: 1"), seen.get(2).detail());
                one.refreshNow();
                assertEquals(3, seen.size(), "просьба выгнать не повторяется");
                two.refreshNow();
                assertEquals(List.of(other), kicked);
                one.refreshNow();
                assertEquals(1, one.held());
                assertEquals(0, two.held());
            }
        }
    }

    @Test
    void strictModeKicksOwnPlayersTheMomentTheConnectionIsLost(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            AtomicBoolean down = new AtomicBoolean();
            UUID id = UUID.randomUUID();
            List<UUID> kicked = new ArrayList<>();
            EventScope events = authEvents();
            OnlinePresence.kickWhenLost(true);
            try (OnlinePresence one = new OnlinePresence(events, flaky(PresenceStore.of(repository), down), "one",
                player -> true, kicked::add, Runnable::run, now::get)) {
                events.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                down.set(true);
                now.addAndGet(OnlinePresence.LIFETIME_MILLIS + 1);
                one.refreshNow();
                assertEquals(List.of(id), kicked);
                assertEquals(0, one.held());
            } finally {
                OnlinePresence.kickWhenLost(false);
            }
        }
    }

    @Test
    void simultaneousLoginIsLoggedButDoesNotAlertAdmins() {
        assertTrue(Kind.LEASE_LOST.alerts() && Kind.RECOVERED.alerts() && Kind.DUPLICATE.alerts());
        assertFalse(Kind.CONFLICT.alerts());
    }

    @Test
    void lifetimeFollowsTheProxyTimeoutAndHasACeiling() {
        try {
            OnlinePresence.proxyTimeout(Duration.ofSeconds(30));
            OnlinePresence.timeout(Duration.ofSeconds(15));
            assertEquals(45_000L, OnlinePresence.lifetimeMillis(), "не раньше read-timeout прокси плюс запас");
            assertTrue(OnlinePresence.lifetimeNote().contains("таймаут самого прокси"), OnlinePresence.lifetimeNote());
            OnlinePresence.timeout(Duration.ofSeconds(120));
            assertEquals(120_000L, OnlinePresence.lifetimeMillis());
            assertEquals(null, OnlinePresence.lifetimeNote());
            OnlinePresence.timeout(Duration.ofDays(30));
            assertEquals(OnlinePresence.MAX_LIFETIME_MILLIS, OnlinePresence.lifetimeMillis(), "миллионный срок обрезается");
            assertTrue(OnlinePresence.lifetimeNote().contains("потолка"), OnlinePresence.lifetimeNote());
        } finally {
            OnlinePresence.proxyTimeout(null);
            OnlinePresence.timeout(Duration.ofMillis(OnlinePresence.LIFETIME_MILLIS));
        }
    }

    @Test
    void anAbsurdProxyTimeoutIsRefused() {
        try {
            OnlinePresence.proxyTimeout(Duration.ofSeconds(30));
            assertEquals(null, OnlinePresence.proxyTimeoutProblem());
            OnlinePresence.proxyTimeout(Duration.ofSeconds(1000));
            assertTrue(OnlinePresence.proxyTimeoutProblem().contains("1000"), OnlinePresence.proxyTimeoutProblem());
        } finally {
            OnlinePresence.proxyTimeout(null);
        }
    }

    @Test
    void strictModeActsAtHalfTheLifetimeSoNobodyIsLeftWhenTheMarkExpires(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            AtomicBoolean down = new AtomicBoolean();
            UUID id = UUID.randomUUID();
            List<UUID> kicked = new ArrayList<>();
            EventScope events = authEvents();
            OnlinePresence.kickWhenLost(true);
            try (OnlinePresence one = new OnlinePresence(events, flaky(PresenceStore.of(repository), down), "one",
                player -> true, kicked::add, Runnable::run, now::get)) {
                events.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                down.set(true);
                now.addAndGet(OnlinePresence.LIFETIME_MILLIS / 2 - 1_000);
                one.refreshNow();
                assertTrue(kicked.isEmpty(), "ещё рано");
                now.addAndGet(2_000);
                one.refreshNow();
                assertEquals(List.of(id), kicked, "до конца срока отметки игрока уже нет на этом прокси");
            } finally {
                OnlinePresence.kickWhenLost(false);
            }
        }
    }

    @Test
    void aRestartedNodeClearsTheNicksItsCrashedRunLeftBehind(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            UUID id = UUID.randomUUID();
            EventScope first = authEvents();
            OnlinePresence crashed = new OnlinePresence(first, repository, "node-a", player -> true, x -> {
            }, Runnable::run, now::get);
            first.callEvent(new UserAuthenticatedEvent(id, "Steve", UserAuthenticatedEvent.Cause.values()[0]));
            try (OnlinePresence other = new OnlinePresence(authEvents(), repository, "node-b", player -> true, x -> {
            }, Runnable::run, now::get);
                 OnlinePresence restarted = new OnlinePresence(authEvents(), repository, "node-a", player -> true, x -> {
                 }, Runnable::run, now::get)) {
                assertTrue(other.heldElsewhere("Steve"), "упавший запуск ещё держит ник");
                assertEquals(1, restarted.cleanLeftovers());
                assertFalse(other.heldElsewhere("Steve"), "после перезапуска ждать срока не нужно");
                assertEquals(0, restarted.cleanLeftovers());
            }
        }
    }

    @Test
    void anAdminCanReleaseANickByHand(@TempDir Path dir) {
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("a.db"), "", "")) {
            AtomicLong now = new AtomicLong(1_000_000L);
            EventScope first = authEvents();
            List<Incident> seen = new ArrayList<>();
            try (OnlinePresence one = new OnlinePresence(first, repository, "one", player -> true, x -> {
            }, Runnable::run, now::get);
                 OnlinePresence two = new OnlinePresence(authEvents(), repository, "two", player -> true, x -> {
                 }, Runnable::run, now::get)) {
                two.incidents(seen::add);
                first.callEvent(new UserAuthenticatedEvent(UUID.randomUUID(), "Steve", UserAuthenticatedEvent.Cause.values()[0]));
                assertTrue(two.holder("steve").isPresent());
                assertTrue(two.forceRelease("Steve").isPresent());
                assertFalse(two.heldElsewhere("Steve"));
                assertTrue(two.holder("steve").isEmpty());
                assertTrue(two.forceRelease("Steve").isEmpty(), "свободный ник — нечего снимать");
                assertEquals(List.of(Kind.FORCED), seen.stream().map(Incident::kind).toList());
            }
        }
    }
}
