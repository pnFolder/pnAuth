package ru.privatenull.pnauth.security.password;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.Assertions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CheckQueueTest {
    @Test
    void startsInOrderAndNeverMoreThanTheLimit() throws Exception {
        CheckQueue queue = new CheckQueue(() -> 1);
        List<Integer> started = new CopyOnWriteArrayList<>();
        List<CompletableFuture<String>> gates = List.of(new CompletableFuture<>(), new CompletableFuture<>(),
            new CompletableFuture<>());
        List<CompletableFuture<String>> results = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int index = i;
            results.add(queue.run(() -> {
                started.add(index);
                return gates.get(index);
            }));
        }
        assertEquals(List.of(0), started);
        assertFalse(results.get(1).isDone());
        gates.get(1).complete("b");
        gates.get(2).completeExceptionally(new IllegalStateException("broken"));
        gates.get(0).complete("a");
        assertEquals("b", results.get(1).get(5, TimeUnit.SECONDS));
        Assertions.assertThrows(ExecutionException.class,
            () -> results.get(2).get(5, TimeUnit.SECONDS));
        // Третья запускается с отдельного потока: смотрим после того, как она отработала.
        assertEquals(List.of(0, 1, 2), started);
        // Очередь свободна и после ошибки.
        assertEquals("d", queue.run(() -> CompletableFuture.completedFuture("d")).get(5, TimeUnit.SECONDS));
    }
}
