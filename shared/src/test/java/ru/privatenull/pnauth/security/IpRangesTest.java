package ru.privatenull.pnauth.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IpRangesTest {
    @Test
    void matchesExactAddressesAndSubnets() {
        List<String> rules = List.of("127.0.0.1", "10.0.0.0/8", "192.168.1.128/25", "2001:db8::/32");
        assertTrue(IpRanges.matches(rules, "127.0.0.1"));
        assertTrue(IpRanges.matches(rules, "10.20.30.40"));
        assertTrue(IpRanges.matches(rules, "192.168.1.200"));
        assertFalse(IpRanges.matches(rules, "192.168.1.100"));
        assertTrue(IpRanges.matches(rules, "2001:db8:1::5"));
        assertFalse(IpRanges.matches(rules, "2001:db9::5"));
        assertFalse(IpRanges.matches(rules, "11.0.0.1"));
        assertFalse(IpRanges.matches(rules, ""));
        assertFalse(IpRanges.matches(List.of(), "10.0.0.1"));
    }

    @Test
    void ignoresBrokenRulesAndHostNames() {
        List<String> rules = List.of("10.0.0.0/abc", "example.com/8", "0.0.0.0/0");
        assertTrue(IpRanges.matches(rules, "8.8.8.8"));
        assertFalse(IpRanges.matches(List.of("10.0.0.0/abc", "example.com/8"), "10.0.0.1"));
        assertFalse(IpRanges.matches(List.of("10.0.0.0/8"), "localhost"));
        assertTrue(IpRanges.valid("10.0.0.0/8"));
        assertTrue(IpRanges.valid("::1"));
        assertFalse(IpRanges.valid("10.0.0.0/33"));
        assertFalse(IpRanges.valid("example.com"));
    }
}
