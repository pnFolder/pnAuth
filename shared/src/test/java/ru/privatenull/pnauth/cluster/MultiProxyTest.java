package ru.privatenull.pnauth.cluster;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.security.IpBanStore;
import ru.privatenull.pnauth.security.SharedLimits;
import ru.privatenull.pnauth.service.core.AuthAttempts;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;
import ru.privatenull.pnauth.verification.bot.BotNetwork;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Два прокси с одной базой. */
class MultiProxyTest {
    @TempDir
    Path folder;

    private final Clock clock = Clock.systemUTC();

    private JdbcAuthRepository repository() throws Exception {
        return new JdbcAuthRepository("jdbc:sqlite:" + folder.resolve("auth.db"), "", "");
    }

    @Test
    void attemptsAndBansAreCountedForTheWholeNetwork() throws Exception {
        try (JdbcAuthRepository first = repository(); JdbcAuthRepository second = repository()) {
            Duration minute = Duration.ofMinutes(1);
            AuthAttempts one = new AuthAttempts(3, minute, clock).share(new SharedLimits(first, clock), "login");
            AuthAttempts two = new AuthAttempts(3, minute, clock).share(new SharedLimits(second, clock), "login");
            UUID player = UUID.randomUUID();
            assertFalse(one.fail(player, "1.2.3.4"));
            assertFalse(two.fail(player, "1.2.3.4"));
            assertTrue(one.fail(player, "1.2.3.4"));
            assertTrue(two.isLocked(player));
            assertTrue(two.lockedSecondsFrom(player, "1.2.3.4") > 0);
            assertEquals(0, two.lockedSecondsFrom(player, "5.6.7.8"));
            two.remove(player);
            assertTrue(two.isLocked(player), "выход игрока не снимает блокировку");
            two.reset(player);
            assertFalse(new AuthAttempts(3, minute, clock).share(new SharedLimits(first, clock), "login").isLocked(player));

            IpBanStore bans = new IpBanStore(clock).share(new SharedLimits(first, clock));
            IpBanStore other = new IpBanStore(clock).share(new SharedLimits(second, clock));
            bans.ban("2001:db8::1", minute);
            assertTrue(other.isBanned("2001:db8::1"));
            other.unban("2001:db8::1");
            assertEquals(0, new IpBanStore(clock).share(new SharedLimits(first, clock)).remainingSeconds("2001:db8::1"));
        }
    }

    @Test
    void onlyOneProxyLeadsAndAnotherTakesOver() throws Exception {
        try (JdbcAuthRepository first = repository(); JdbcAuthRepository second = repository()) {
            BotLeader one = new BotLeader(first, "telegram", "a#1", Duration.ofSeconds(15), true, clock, leads -> {
            });
            BotLeader two = new BotLeader(second, "telegram", "b#1", Duration.ofSeconds(15), true, clock, leads -> {
            });
            one.refresh();
            two.refresh();
            assertTrue(one.leads());
            assertFalse(two.leads());
            one.close();
            two.refresh();
            assertTrue(two.leads());
        }
    }

    @Test
    void findsTheProxyOfAPlayerAndForwards() throws Exception {
        try (JdbcAuthRepository first = repository(); JdbcAuthRepository second = repository()) {
            List<String> published = new ArrayList<>();
            BotNetwork a = new BotNetwork(first, "a", (node, id, payload) -> {
            }, clock);
            BotNetwork b = new BotNetwork(second, "b", (node, id, payload) -> published.add(node + " " + payload.get("op")),
                clock);
            UUID player = UUID.randomUUID();
            a.joined(player);
            assertEquals(Optional.of("a"), b.playerNode(player));
            assertEquals(Optional.empty(), a.playerNode(player));
            b.forward("a", "telegram", "button", player, Map.of("data", "ok:1"));
            assertEquals(List.of("a button"), published);
            b.left(player);
            assertEquals(Optional.of("a"), b.playerNode(player), "чужую запись снять нельзя");
            a.left(player);
            assertEquals(Optional.empty(), b.playerNode(player));
        }
    }
}
