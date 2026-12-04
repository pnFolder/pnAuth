package ru.privatenull.pnauth.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRootsTest {
    @Test
    void recognizesOnlyTheExactInternalCommandRoot() {
        assertTrue(CommandRoots.isExactRoot("/pnauthmenu captcha token", "pnauthmenu"));
        assertTrue(CommandRoots.isExactRoot("PnAuThMeNu open", "pnauthmenu"));
        assertTrue(CommandRoots.isExactRoot("  /pnauthmenu\topen", "pnauthmenu"));

        assertFalse(CommandRoots.isExactRoot("/pnauthmenuadmin", "pnauthmenu"));
        assertFalse(CommandRoots.isExactRoot("pnauthmenu-admin", "pnauthmenu"));
        assertFalse(CommandRoots.isExactRoot("//pnauthmenu", "pnauthmenu"));
        assertFalse(CommandRoots.isExactRoot("auth pnauthmenu", "pnauthmenu"));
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
