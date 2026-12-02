package ru.privatenull.pnauth.service.core;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Bounded auth work; the standalone Hub supplies its own executor, plugins use module-owned tasks. */
public class AuthWorkers {
    private final Object lock = new Object();
    private final AtomicLong sequence = new AtomicLong();
    private final ThreadPoolExecutor own;
    private final Executor executor;
    private final Set<CompletableFuture<?>> pending = new HashSet<>();
    private final int limit;
    private int running = 0;
    private boolean closed = false;
    private Runnable afterStop = null;

    public AuthWorkers() {
        this(configuredThreads(), 1024, null);
    }

    public AuthWorkers(int threads) {
        this(threads, 1024, null);
    }

    public AuthWorkers(int threads, int capacity) {
        this(threads, capacity, null);
    }

    public AuthWorkers(Executor background) {
        this(configuredThreads(), 1024, background);
    }

    public AuthWorkers(int threads, int capacity, Executor background) {
        if (background == null) {
            this.own = new ThreadPoolExecutor(
                    threads,
                    threads,
                    0,
                    TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(capacity),
                    task -> {
                        Thread thread = new Thread(task, "pnauth-hub-worker-" + sequence.incrementAndGet());
                        thread.setDaemon(true);
                        return thread;
                    }
            );
            this.executor = this.own;
        } else {
            this.own = null;
            this.executor = background;
        }
        this.limit = threads + capacity;
    }

    public <T> CompletableFuture<T> submit(Supplier<T> supplier) {
        CompletableFuture<T> result = new CompletableFuture<>();
        synchronized (lock) {
            if (closed || pending.size() >= limit) {
                return CompletableFuture.failedFuture(new RejectedExecutionException("Auth queue is full or closed"));
            }
            pending.add(result);
        }
        result.whenComplete((ignored, error) -> {
            synchronized (lock) {
                pending.remove(result);
            }
        });
        try {
            executor.execute(() -> {
                boolean admitted;
                synchronized (lock) {
                    if (closed || result.isDone()) {
                        admitted = false;
                    } else {
                        running++;
                        admitted = true;
                    }
                }
                if (admitted) {
                    try {
                        result.complete(supplier.get());
                    } catch (Throwable failure) {
                        result.completeExceptionally(failure);
                    } finally {
                        synchronized (lock) {
                            running--;
                            finishClose();
                        }
                    }
                }
            });
        } catch (RejectedExecutionException failure) {
            result.completeExceptionally(failure);
        }
        return result;
    }

    public void close() {
        close(() -> {
        });
    }

    public void close(Runnable afterStop) {
        synchronized (lock) {
            if (closed) {
                return;
            }
            closed = true;
            this.afterStop = afterStop;
            for (CompletableFuture<?> future : List.copyOf(pending)) {
                future.cancel(false);
            }
            if (executor instanceof ExecutorService service) {
                service.shutdownNow();
            }
            finishClose();
        }
    }

    private void finishClose() {
        if (closed && running == 0) {
            Runnable closing = afterStop;
            afterStop = null;
            if (closing != null) {
                closing.run();
            }
        }
    }

    private static int configuredThreads() {
        String raw = System.getProperty("pnauth.workerThreads");
        Integer parsed = null;
        if (raw != null) {
            try {
                parsed = Integer.valueOf(raw);
            } catch (NumberFormatException ignored) {
            }
        }
        int value = parsed != null ? parsed : Math.max(Runtime.getRuntime().availableProcessors(), 2);
        return Math.max(1, Math.min(value, 64));
    }
}
