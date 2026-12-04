package ru.privatenull.pnauth.security;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Collection;

/** Список IP с подсетями: {@code 127.0.0.1}, {@code 10.0.0.0/8}, {@code 2001:db8::/32}. */
public final class IpRanges {
    private IpRanges() {
    }

    /** Подходит ли IP под одну из записей: точное совпадение или подсеть CIDR. */
    public static boolean matches(Collection<String> rules, String ip) {
        if (rules == null || rules.isEmpty() || ip == null || ip.isBlank()) {
            return false;
        }
        if (rules.contains(ip)) {
            return true;
        }
        byte[] address = null;
        for (String rule : rules) {
            int slash = rule == null ? -1 : rule.indexOf('/');
            if (slash < 0) {
                continue;
            }
            if (address == null) {
                address = literal(ip);
                if (address == null) {
                    return false;
                }
            }
            byte[] network = literal(rule.substring(0, slash).trim());
            int bits;
            try {
                bits = Integer.parseInt(rule.substring(slash + 1).trim());
            } catch (NumberFormatException invalid) {
                continue;
            }
            if (network != null && network.length == address.length && bits >= 0 && bits <= address.length * 8
                && samePrefix(address, network, bits)) {
                return true;
            }
        }
        return false;
    }

    /** Правильная ли запись: IP или подсеть. Для предупреждений о конфиге. */
    public static boolean valid(String rule) {
        if (rule == null || rule.isBlank()) {
            return false;
        }
        int slash = rule.indexOf('/');
        if (slash < 0) {
            return literal(rule.trim()) != null;
        }
        byte[] network = literal(rule.substring(0, slash).trim());
        try {
            int bits = Integer.parseInt(rule.substring(slash + 1).trim());
            return network != null && bits >= 0 && bits <= network.length * 8;
        } catch (NumberFormatException invalid) {
            return false;
        }
    }

    private static boolean samePrefix(byte[] a, byte[] b, int bits) {
        int full = bits / 8;
        for (int i = 0; i < full; i++) {
            if (a[i] != b[i]) {
                return false;
            }
        }
        int rest = bits % 8;
        if (rest == 0) {
            return true;
        }
        int mask = 0xFF << (8 - rest) & 0xFF;
        return (a[full] & mask) == (b[full] & mask);
    }

    /** Байты IP только для записи-адреса: имена хостов не резолвим. */
    private static byte[] literal(String value) {
        if (value.isEmpty() || !value.matches("[0-9a-fA-F:.%]+") || !(value.contains(".") || value.contains(":"))) {
            return null;
        }
        if (!value.contains(":") && !value.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            return null;
        }
        try {
            return InetAddress.getByName(value).getAddress();
        } catch (UnknownHostException | SecurityException invalid) {
            return null;
        }
    }
}
