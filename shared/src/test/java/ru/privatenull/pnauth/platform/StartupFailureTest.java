package ru.privatenull.pnauth.platform;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.settings.CommandSettings;

class StartupFailureTest {
    private final CommandSettings commands = CommandSettings.DEFAULTS;

    @Test
    void passesWhenNothingInTheWay() {
        assertDoesNotThrow(() -> StartupFailure.preflight(commands, id -> false, name -> false));
    }

    @Test
    void refusesNextToAnotherAuthPlugin() {
        var problem = assertThrows(StartupFailure.Problem.class,
            () -> StartupFailure.preflight(commands, "limboauth"::equals, name -> false));
        assertTrue(problem.getMessage().contains("limboauth"));
    }

    @Test
    void namesEveryTakenCommandIncludingAliases() {
        var problem = assertThrows(StartupFailure.Problem.class,
            () -> StartupFailure.preflight(commands, id -> false, name -> name.equals("auth") || name.equals("l")));
        assertTrue(problem.getMessage().contains("/auth"));
        assertTrue(problem.getMessage().contains("/l"));
    }
}
