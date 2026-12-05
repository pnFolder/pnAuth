package ru.privatenull.pnauth.routing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.ServersFile;

class ForcedHostMaskTest {
    @Test
    void exactNameWinsThenLongestMask() {
        Map<String, String> hosts = Map.of("a.example.com", "exact", "*.example.com", "mask", "*.com", "wide");
        assertEquals("exact", ServersFile.forHost(hosts, "A.example.com"));
        assertEquals("mask", ServersFile.forHost(hosts, "b.example.com"));
        assertEquals("wide", ServersFile.forHost(hosts, "other.com"));
        assertNull(ServersFile.forHost(hosts, "example.org"));
        assertNull(ServersFile.forHost(hosts, null));
    }
}
