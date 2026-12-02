package ru.privatenull.pnauth.platform;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class StartupResourcesTest {
    @Test
    void unwindsInReverseOrderAndKeepsOriginalFailure() {
        StartupResources resources = new StartupResources();
        List<Integer> closed = new ArrayList<>();
        resources.own((AutoCloseable) () -> closed.add(1));
        resources.own((AutoCloseable) () -> {
            closed.add(2);
            throw new IllegalStateException("close failed");
        });
        resources.own((AutoCloseable) () -> closed.add(3));
        IllegalStateException failure = new IllegalStateException("startup failed");
        resources.rollback(failure);
        assertEquals(List.of(3, 2, 1), closed);
        Throwable[] suppressed = failure.getSuppressed();
        assertEquals(1, suppressed.length);
        assertEquals("close failed", suppressed[0].getMessage());
    }

    @Test
    void doesNotCloseTransferredOrCommittedResources() {
        StartupResources resources = new StartupResources();
        AtomicBoolean closed = new AtomicBoolean();
        AutoCloseable resource = resources.own((AutoCloseable) () -> closed.set(true));
        resources.forget(resource);
        resources.rollback(new IllegalStateException());
        assertFalse(closed.get());
        resources.own(resource);
        resources.commit();
        resources.rollback(new IllegalStateException());
        assertFalse(closed.get());
    }
}
