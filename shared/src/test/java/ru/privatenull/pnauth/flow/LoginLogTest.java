package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginLogTest {
    @Test
    void writeAndParseRoundTrip() {
        List<LoginLog.Entry> entries = List.of(new LoginLog.Entry(2000, "1.2.3.4", "PASSWORD"),
            new LoginLog.Entry(1000, "", "SESSION"));
        assertEquals(entries, LoginLog.parse(LoginLog.write(entries)));
    }

    @Test
    void newestFirstAndCapped() {
        List<LoginLog.Entry> log = new ArrayList<>();
        for (int i = 0; i < LoginLog.KEEP + 5; i++) {
            log = LoginLog.add(log, new LoginLog.Entry(i, "ip", "PASSWORD"));
        }
        assertEquals(LoginLog.KEEP, log.size());
        assertEquals(LoginLog.KEEP + 4, log.get(0).at());
    }

    @Test
    void brokenLinesAreSkippedAndPipesInIpDropped() {
        assertTrue(LoginLog.parse("мусор\n12|x\nabc|1.1.1.1|PASSWORD\n").isEmpty());
        assertEquals("1|1.1.1.1|TOTP\n", LoginLog.write(List.of(new LoginLog.Entry(1, "1.1|.1.1", "TOTP"))));
    }
}
