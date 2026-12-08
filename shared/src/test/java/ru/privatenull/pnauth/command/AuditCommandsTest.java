package ru.privatenull.pnauth.command;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditCommandsTest {
    @org.junit.jupiter.api.BeforeAll
    static void texts() throws Exception {
        ru.privatenull.pnauth.message.Messages.use(ru.privatenull.pnauth.message.AuthMessages.load("ru"));
    }

    @Test
    void pageNumbersAreForgiving() {
        assertEquals(1, AuditCommands.page("abc"));
        assertEquals(1, AuditCommands.page("0"));
        assertEquals(1, AuditCommands.page("-4"));
        assertEquals(3, AuditCommands.page(" 3 "));
    }

    @Test
    void slicesPagesAndClampsPastTheEnd() {
        List<Integer> all = IntStream.range(0, 25).boxed().toList();
        assertEquals(3, AuditCommands.pages(25));
        assertEquals(1, AuditCommands.pages(0));
        assertEquals(10, AuditCommands.slice(all, 1).size());
        assertEquals(List.of(20, 21, 22, 23, 24), AuditCommands.slice(all, 3));
        assertEquals(List.of(20, 21, 22, 23, 24), AuditCommands.slice(all, 99), "за последней страницей — последняя");
        assertTrue(AuditCommands.slice(List.<Integer>of(), 5).isEmpty());
    }

    @Test
    void footerOnlyWhenThereIsANextPage() {
        List<String> lines = new ArrayList<>();
        AuditCommands.footer(lines, Config.TEXTS.ADMIN.ADMIN.AUDIT, 3, 3, "/pnauth ip 1.1.1.1");
        assertTrue(lines.isEmpty());
        AuditCommands.footer(lines, Config.TEXTS.ADMIN.ADMIN.AUDIT, 1, 3, "/pnauth ip 1.1.1.1");
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("/pnauth ip 1.1.1.1 2"));
    }

    @Test
    void methodNamesCoverEveryCause() {
        for (var cause : ru.privatenull.pnauth.event.UserAuthenticatedEvent.Cause.values()) {
            assertTrue(!Config.TEXTS.ADMIN.ADMIN.AUDIT.method(cause.name()).isBlank(), cause.name());
        }
    }
}
