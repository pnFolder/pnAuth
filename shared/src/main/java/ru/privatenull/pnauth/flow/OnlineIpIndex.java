package ru.privatenull.pnauth.flow;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Потокобезопасный индекс количества онлайн-игроков по IP-адресу за O(1).
 * Использует компактное бинарное представление адреса (32-битный int для IPv4, 128 бит для IPv6)
 * вместо обхода списка игроков и аллокации строк на каждом PreLoginEvent.
 */
public final class OnlineIpIndex {
    private final ConcurrentHashMap<UUID, IpKey> playerIps = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<IpKey, Integer> counts = new ConcurrentHashMap<>();

    public void track(UUID playerId, SocketAddress address) {
        if (playerId == null) {
            return;
        }
        IpKey key = keyOf(address);
        playerIps.compute(playerId, (id, existing) -> {
            if (existing != null) {
                if (existing.equals(key)) {
                    return existing;
                }
                decrement(existing);
            }
            counts.merge(key, 1, Integer::sum);
            return key;
        });
    }

    public void untrack(UUID playerId) {
        if (playerId == null) {
            return;
        }
        playerIps.computeIfPresent(playerId, (id, existing) -> {
            decrement(existing);
            return null;
        });
    }

    public int count(SocketAddress address) {
        return counts.getOrDefault(keyOf(address), 0);
    }

    public void clear() {
        playerIps.clear();
        counts.clear();
    }

    private void decrement(IpKey key) {
        counts.computeIfPresent(key, (k, value) -> value <= 1 ? null : value - 1);
    }

    static IpKey keyOf(SocketAddress address) {
        if (!(address instanceof InetSocketAddress inet)) {
            return new IpKey.Raw("unknown");
        }
        InetAddress resolved = inet.getAddress();
        if (resolved == null) {
            String host = inet.getHostString();
            return new IpKey.Raw(host != null ? host : "unknown");
        }
        byte[] bytes = resolved.getAddress();
        if (bytes.length == 4) {
            return new IpKey.V4(packInt(bytes, 0));
        }
        if (bytes.length == 16) {
            if (isIpv4Mapped(bytes)) {
                return new IpKey.V4(packInt(bytes, 12));
            }
            return new IpKey.V6(packLong(bytes, 0), packLong(bytes, 8));
        }
        return new IpKey.Raw(resolved.getHostAddress());
    }

    private static boolean isIpv4Mapped(byte[] bytes) {
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        return bytes[10] == (byte) 0xFF && bytes[11] == (byte) 0xFF;
    }

    private static int packInt(byte[] b, int offset) {
        return ((b[offset] & 0xFF) << 24)
            | ((b[offset + 1] & 0xFF) << 16)
            | ((b[offset + 2] & 0xFF) << 8)
            | (b[offset + 3] & 0xFF);
    }

    private static long packLong(byte[] b, int offset) {
        long result = 0L;
        for (int i = 0; i < 8; i++) {
            result = (result << 8) | (b[offset + i] & 0xFFL);
        }
        return result;
    }

    sealed interface IpKey permits IpKey.V4, IpKey.V6, IpKey.Raw {
        record V4(int address) implements IpKey {
        }

        record V6(long high, long low) implements IpKey {
        }

        record Raw(String host) implements IpKey {
        }
    }
}
