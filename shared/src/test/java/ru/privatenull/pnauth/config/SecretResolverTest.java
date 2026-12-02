package ru.privatenull.pnauth.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecretResolverTest {
    @Test
    void resolvesExplicitlyNamedEnvironmentValue() {
        assertEquals("secret", SecretResolver.resolve("${ENV:PNAUTH_SECRET}", Map.of("PNAUTH_SECRET", "secret")));
    }

    @Test
    void rejectsMissingEnvironmentValue() {
        assertThrows(IllegalArgumentException.class, () -> SecretResolver.resolve("${ENV:PNAUTH_SECRET}", Map.of()));
    }

    @Test
    void leavesOrdinaryValuesUnchanged() {
        assertEquals("literal", SecretResolver.resolve("literal", Map.of()));
    }
}
