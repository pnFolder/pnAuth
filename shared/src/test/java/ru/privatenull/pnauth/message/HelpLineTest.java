package ru.privatenull.pnauth.message;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelpLineTest {
    @Test
    void expandsShortRow() {
        String row = HelpLine.expand("/pnauth ip <IP | игрок> — аккаунты с одного IP");
        assertTrue(row.contains("<click:suggest_command:'/pnauth ip '>"));
        assertTrue(row.contains("<IP | игрок>"));
        assertEquals("обычная строка", HelpLine.expand("обычная строка"));
    }
}
