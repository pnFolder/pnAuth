package ru.privatenull.pnauth.security.password;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Очередь проверок паролей по порядку прихода. Ждущие не занимают потоков: их проверка просто
 * ещё не запущена, поэтому остальная работа сервера идёт как обычно.
 */
public final class CheckQueue {
    private final IntSupplier limit;
    private final Deque<Runnable> waiting = new ArrayDeque<>();
    private int running;

    public CheckQueue(IntSupplier limit) {
        this.limit = limit;
    }

    public <T> CompletableFuture<T> run(Supplier<CompletionStage<T>> check) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Runnable start = () -> {
            CompletionStage<T> stage;
            try {
                stage = check.get();
            } catch (Throwable failure) {
                stage = CompletableFuture.failedFuture(failure);
            }
            stage.whenComplete((value, error) -> {
                next();
                if (error != null) {
                    result.completeExceptionally(error);
                } else {
                    result.complete(value);
                }
            });
        };
        synchronized (this) {
            if (running >= Math.max(1, limit.getAsInt())) {
                waiting.add(start);
                return result;
            }
            running++;
        }
        start.run();
        return result;
    }

    private void next() {
        Runnable following;
        synchronized (this) {
            following = waiting.poll();
            if (following == null) {
                running--;
                return;
            }
        }
        // С чистого стека: цепочка мгновенных отказов не должна уходить в рекурсию.
        CompletableFuture.runAsync(following);
    }
}
