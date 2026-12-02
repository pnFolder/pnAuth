package ru.privatenull.pnauth.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRootsTest {
    @Test
    void recognizesOnlyTheExactInternalCommandRoot() {
        assertTrue(CommandRoots.isExactRoot("/pnauthui captcha token", "pnauthui"));
        assertTrue(CommandRoots.isExactRoot("PnAuThUi open", "pnauthui"));
        assertTrue(CommandRoots.isExactRoot("  /pnauthui\topen", "pnauthui"));

        assertFalse(CommandRoots.isExactRoot("/pnauthuiadmin", "pnauthui"));
        assertFalse(CommandRoots.isExactRoot("pnauthui-admin", "pnauthui"));
        assertFalse(CommandRoots.isExactRoot("//pnauthui", "pnauthui"));
        assertFalse(CommandRoots.isExactRoot("auth pnauthui", "pnauthui"));
    }

    @Test
    void recognizesPlayerPasswordAuthenticationCommandsAndAliases() {
        assertTrue(CommandRoots.isPasswordAuthenticationCommand("/login password"));
        assertTrue(CommandRoots.isPasswordAuthenticationCommand("l password"));
        assertTrue(CommandRoots.isPasswordAuthenticationCommand("/register password confirmation"));
        assertTrue(CommandRoots.isPasswordAuthenticationCommand("reg password confirmation"));
        assertTrue(CommandRoots.isPasswordAuthenticationCommand("/auth login password"));
        assertTrue(CommandRoots.isPasswordAuthenticationCommand("pnauth l password"));

        assertFalse(CommandRoots.isPasswordAuthenticationCommand("/auth register player password"));
        assertFalse(CommandRoots.isPasswordAuthenticationCommand("/totp verify 123456"));
        assertFalse(CommandRoots.isPasswordAuthenticationCommand("/loginbackup password"));
    }
}
