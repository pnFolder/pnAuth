package ru.privatenull.pnauth.paperagent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class AgentPartsTest {
    @Test
    void readsTheMinecraftMinorVersionFromEveryBukkitVersionString() {
        assertEquals(8, ServerVersion.minor("1.8.8-R0.1-SNAPSHOT"));
        assertEquals(12, ServerVersion.minor("1.12.2-R0.1-SNAPSHOT"));
        assertEquals(16, ServerVersion.minor("1.16.5-R0.1-SNAPSHOT"));
        assertEquals(21, ServerVersion.minor("1.21.4-R0.1-SNAPSHOT"));
        assertEquals(0, ServerVersion.minor("мусор"));
    }

    @Test
    void bookPagesSurviveTheTripThroughASystemProperty() {
        List<String> pages = Arrays.asList("Это лобби, введите /login", "Страница, 2: запятая и\nперенос");
        assertEquals(pages, LobbyAgentConfig.decodePages(LobbyAgentConfig.encodePages(pages)));
        assertTrue(LobbyAgentConfig.decodePages("").isEmpty());
        assertFalse(LobbyAgentConfig.encodePages(pages).contains(" "));
    }

    @Test
    void ownerWatchFiresOnceWhenTheOwnerIsGone() throws Exception {
        AtomicInteger alive = new AtomicInteger(2);
        CountDownLatch gone = new CountDownLatch(1);
        AtomicInteger fired = new AtomicInteger();
        OwnerWatch.start(() -> alive.getAndDecrement() > 0, 0, () -> {
            fired.incrementAndGet();
            gone.countDown();
        });
        assertTrue(gone.await(5, TimeUnit.SECONDS));
        Thread.sleep(100);
        assertEquals(1, fired.get());
    }

    @Test
    void aMadeUpProcessIsNotAlive() {
        assertFalse(OwnerWatch.alive(2_000_000_000L));
    }

    @Test
    void ownCurrentProcessIsAlive() {
        assertTrue(OwnerWatch.alive(Long.parseLong(java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0])));
    }
}
