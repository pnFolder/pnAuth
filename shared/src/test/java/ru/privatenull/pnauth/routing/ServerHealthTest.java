package ru.privatenull.pnauth.routing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.config.files.MessengersFile;

class ServerHealthTest {
    @Test
    void skipsServersThatDoNotAnswerAndForgetsWhenDisabled() {
        ServerHealth.pinger(name -> CompletableFuture.completedFuture(!name.equals("dead")));
        ServerHealth.refresh(List.of("dead", "live"), Duration.ofSeconds(10), 100_000);
        assertEquals(List.of("live"), ServerHealth.alive(List.of("dead", "live")));
        ServerHealth.refresh(List.of("dead", "live"), Duration.ZERO, 100_001);
        assertEquals(List.of("dead", "live"), ServerHealth.alive(List.of("dead", "live")));
        ServerHealth.pinger(null);
    }

    @Test
    void protectedServerMayRequireAParticularMessenger() {
        MessengersFile.Link link = new MessengersFile.Link();
        assertTrue(link.allowsMethods(List.of("vk")));
        assertFalse(link.allowsMethods(List.of()));
        link.REQUIRED_METHODS = List.of("telegram");
        assertFalse(link.allowsMethods(List.of("vk")));
        assertTrue(link.allowsMethods(List.of("vk", "telegram")));
    }
}
