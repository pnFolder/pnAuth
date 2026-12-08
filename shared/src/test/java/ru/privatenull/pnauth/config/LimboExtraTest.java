package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.LimboFile;
import ru.privatenull.pnauth.config.files.ServersFile;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerState;
import ru.privatenull.pnauth.limbo.LimboServers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LimboExtraTest {
    private static LimboFile extra(String provider, int port, boolean enabled) {
        LimboFile file = new LimboFile();
        file.PROVIDER = provider;
        file.PORT = port;
        file.ENABLED = enabled;
        return file;
    }

    @Test
    void keyBecomesServerNameAndOnlyEnabledOnesRun() {
        LimboFile main = new LimboFile();
        main.ENABLED = true;
        main.EXTRA.put("lobby2", extra("paper", 25_567, true));
        main.EXTRA.put("off", extra("nanolimbo", 25_568, false));
        main.check();
        assertEquals("lobby2", main.EXTRA.get("lobby2").SERVER_NAME);
        assertEquals(List.of("auth", "lobby2"), List.copyOf(main.enabledServers().keySet()));
    }

    @Test
    void rejectsPicoPortClashAndSharedName() {
        LimboFile pico = new LimboFile();
        pico.ENABLED = true;
        pico.EXTRA.put("a", extra("pico", 25_570, true));
        assertThrows(IllegalArgumentException.class, pico::check);

        LimboFile clash = new LimboFile();
        clash.ENABLED = true;
        clash.EXTRA.put("a", extra("paper", clash.PORT, true));
        assertThrows(IllegalArgumentException.class, clash::check);

        LimboFile name = new LimboFile();
        name.ENABLED = true;
        name.EXTRA.put("AUTH", extra("paper", 25_571, true));
        assertThrows(IllegalArgumentException.class, name::check);
    }

    @Test
    void reloadNoticesExtraChanges() {
        LimboFile active = new LimboFile();
        LimboFile reloaded = new LimboFile();
        active.EXTRA.put("a", extra("paper", 25_567, true));
        reloaded.EXTRA.put("a", extra("paper", 25_567, true));
        assertTrue(reloaded.sameAs(active));
        reloaded.EXTRA.get("a").PORT = 25_999;
        assertFalse(reloaded.sameAs(active));
    }

    @Test
    void extraServerCountsAsLimboRoute() {
        LimboFile limbo = new LimboFile();
        limbo.ENABLED = true;
        limbo.EXTRA.put("lobby2", extra("paper", 25_567, true));
        ServersFile servers = new ServersFile();
        servers.AUTH = List.of(target("auth"), target("lobby2"), target("plain"));
        assertEquals(ru.privatenull.pnauth.config.settings.ServerTargetType.LIMBO, servers.serverType("lobby2", limbo));
        assertEquals(ru.privatenull.pnauth.config.settings.ServerTargetType.SERVER, servers.serverType("plain", limbo));
    }

    private static ServersFile.Target target(String name) {
        ServersFile.Target target = new ServersFile.Target();
        target.SERVER = name;
        return target;
    }

    @Test
    void groupStartsAndStopsEveryServer() {
        List<String> log = new ArrayList<>();
        Map<String, LimboServer> map = new LinkedHashMap<>();
        map.put("a", fake("a", log));
        map.put("b", fake("b", log));
        LimboServers group = new LimboServers(map);
        group.start();
        group.stop();
        assertEquals(List.of("start a", "start b", "stop a", "stop b"), log);
        assertEquals(2, group.entries().size());
        assertEquals("a", group.id());
    }

    private static LimboServer fake(String id, List<String> log) {
        return new LimboServer() {
            public String id() { return id; }
            public String host() { return "127.0.0.1"; }
            public int port() { return 1; }
            public LimboServerState state() { return LimboServerState.CREATED; }
            public void start() { log.add("start " + id); }
            public void stop() { log.add("stop " + id); }
        };
    }
}
