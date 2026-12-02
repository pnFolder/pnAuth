package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OnlineIpIndexTest {
    @Test
    void tracksAndUntracksIpv4AndIpv6InConstantTime() throws Exception {
        OnlineIpIndex index = new OnlineIpIndex();
        InetSocketAddress v4 = new InetSocketAddress(InetAddress.getByName("192.168.1.10"), 25565);
        InetSocketAddress v4DifferentPort = new InetSocketAddress(InetAddress.getByName("192.168.1.10"), 30000);
        InetSocketAddress v6 = new InetSocketAddress(InetAddress.getByName("2001:db8::1"), 25565);

        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();

        index.track(first, v4);
        index.track(first, v4); // idempotent duplicate track
        index.track(second, v4DifferentPort);
        index.track(third, v6);

        assertEquals(2, index.count(v4));
        assertEquals(1, index.count(v6));

        index.untrack(first);
        index.untrack(first); // idempotent duplicate untrack
        assertEquals(1, index.count(v4));

        index.untrack(second);
        index.untrack(third);
        assertEquals(0, index.count(v4));
        assertEquals(0, index.count(v6));
    }

    @Test
    void handlesUnresolvedAndRebindWithoutLeaks() throws Exception {
        OnlineIpIndex index = new OnlineIpIndex();
        InetSocketAddress firstIp = new InetSocketAddress(InetAddress.getByName("10.0.0.1"), 25565);
        InetSocketAddress secondIp = new InetSocketAddress(InetAddress.getByName("10.0.0.2"), 25565);
        InetSocketAddress unresolved = InetSocketAddress.createUnresolved("proxy.local", 25565);

        UUID player = UUID.randomUUID();
        index.track(player, firstIp);
        assertEquals(1, index.count(firstIp));

        index.track(player, secondIp);
        assertEquals(0, index.count(firstIp));
        assertEquals(1, index.count(secondIp));

        index.track(UUID.randomUUID(), unresolved);
        assertEquals(1, index.count(unresolved));

        index.clear();
        assertEquals(0, index.count(secondIp));
        assertEquals(0, index.count(unresolved));
    }
}
