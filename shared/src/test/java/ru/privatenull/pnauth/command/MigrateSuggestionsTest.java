package ru.privatenull.pnauth.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrateSuggestionsTest {
    private final CommandSuggestions suggestions = new CommandSuggestions(null, null);

    @Test
    void tabCompletesSourceAddressAndCheck() {
        assertEquals(List.of("baronessauth"), suggestions.suggest("auth", List.of("migrate", "bar")));
        assertTrue(suggestions.suggest("pnauth", List.of("migrate", "")).contains("authme"));
        assertTrue(suggestions.suggest("auth", List.of("migrate", "authme", "jdbc:")).contains("jdbc:sqlite:"));
        assertEquals(List.of("--check"), suggestions.suggest("auth", List.of("migrate", "authme", "jdbc:h2:file:x", "--")));
    }
}
