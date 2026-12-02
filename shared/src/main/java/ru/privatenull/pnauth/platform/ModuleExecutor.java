package ru.privatenull.pnauth.platform;

import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.TaskScope;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Delayed;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Java executor contract for HTTP/JDBC integrations; every operation is owned and run by pnLibrary. */
public class ModuleExecutor extends AbstractExecutorService implements ScheduledExecutorService {
    private final TaskScope tasks;
    private final AtomicBoolean stopped = new AtomicBoolean();
    private final Object termination = new Object();
    private int running = 0;
    private final Set<Pending<?>> pending = ConcurrentHashMap.newKeySet();

    public ModuleExecutor(TaskScope tasks) {
        this.tasks = Objects.requireNonNull(tasks, "tasks");
    }

    @Override
    public void execute(Runnable command) {
        Objects.requireNonNull(command, "command");
        Pending<Void> scheduled = enqueue(() -> {
            command.run();
            return null;
        }, Duration.ZERO, null, false);
        // AbstractExecutorService.submit() wraps the command in a separate FutureTask.
        scheduled.whenComplete((ignored, error) -> {
            if (scheduled.isCancelled() && command instanceof Future<?> future) {
                future.cancel(false);
            }
        });
    }

    @Override
    public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
        Objects.requireNonNull(command, "command");
        return schedule(() -> {
            command.run();
            return null;
        }, delay, unit);
    }

    @Override
    public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
        Objects.requireNonNull(callable, "callable");
        Objects.requireNonNull(unit, "unit");
        return enqueue(callable, Duration.ofNanos(Math.max(0L, unit.toNanos(delay))), null, false);
    }

    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long initialDelay, long period, TimeUnit unit) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(unit, "unit");
        if (period <= 0) {
            throw new IllegalArgumentException();
        }
        return enqueue(
            () -> {
                command.run();
                return null;
            },
            Duration.ofNanos(Math.max(0L, unit.toNanos(initialDelay))),
            Duration.ofNanos(unit.toNanos(period)),
            false
        );
    }

    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long initialDelay, long delay, TimeUnit unit) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(unit, "unit");
        if (delay <= 0) {
            throw new IllegalArgumentException();
        }
        return enqueue(
            () -> {
                command.run();
                return null;
            },
            Duration.ofNanos(Math.max(0L, unit.toNanos(initialDelay))),
            Duration.ofNanos(unit.toNanos(delay)),
            true
        );
    }

    private synchronized <V> Pending<V> enqueue(
        Callable<V> callable,
        Duration delay,
        Duration interval,
        boolean fixedDelay
    ) {
        if (stopped.get()) {
            throw new RejectedExecutionException("pnAuth executor is closed");
        }
        Pending<V> result = new Pending<>(System.nanoTime() + delay.toNanos(), interval != null);
        pending.add(result);
        result.whenComplete((ignored, error) -> {
            pending.remove(result);
            result.cancelHandle();
            synchronized (termination) {
                termination.notifyAll();
            }
        });
        try {
            dispatch(result, callable, delay, interval, fixedDelay);
        } catch (Throwable failure) {
            result.completeExceptionally(failure);
            throw failure;
        }
        return result;
    }

    private <V> void dispatch(
        Pending<V> result,
        Callable<V> callable,
        Duration wait,
        Duration interval,
        boolean fixedDelay
    ) {
        long generation = result.nextGeneration();
        TaskHandle handle = tasks.schedule(
            TaskSpec.builder()
                .execution(TaskExecution.async())
                .delay(wait)
                .interval(fixedDelay ? null : interval)
                .action(context -> {
                    boolean admitted;
                    synchronized (termination) {
                        if (result.isDone() || !result.executing.compareAndSet(false, true)) {
                            admitted = false;
                        } else {
                            running++;
                            admitted = true;
                        }
                    }
                    if (admitted) {
                        try {
                            V value = callable.call();
                            if (interval == null) {
                                result.complete(value);
                            }
                        } catch (Throwable failure) {
                            result.completeExceptionally(failure);
                            rethrowUnchecked(failure);
                        } finally {
                            result.executing.set(false);
                            synchronized (termination) {
                                running--;
                                termination.notifyAll();
                            }
                        }
                        if (fixedDelay && !result.isDone()) {
                            try {
                                dispatch(result, callable, Objects.requireNonNull(interval), interval, true);
                            } catch (Throwable failure) {
                                result.completeExceptionally(failure);
                                rethrowUnchecked(failure);
                            }
                        }
                    }
                })
                .build()
        );
        result.installHandle(generation, handle);
    }

    private static void rethrowUnchecked(Throwable failure) {
        if (failure instanceof RuntimeException runtime) {
            throw runtime;
        }
        if (failure instanceof Error error) {
            throw error;
        }
        throw new RuntimeException(failure);
    }

    @Override
    public synchronized void shutdown() {
        synchronized (termination) {
            stopped.set(true);
            termination.notifyAll();
        }
        for (Pending<?> entry : List.copyOf(pending)) {
            if (entry.periodic) {
                entry.cancel(false);
            }
        }
    }

    @Override
    public synchronized List<Runnable> shutdownNow() {
        synchronized (termination) {
            stopped.set(true);
            termination.notifyAll();
        }
        for (Pending<?> entry : List.copyOf(pending)) {
            entry.cancel(false);
        }
        return List.of();
    }

    @Override
    public boolean isShutdown() {
        return stopped.get();
    }

    @Override
    public boolean isTerminated() {
        synchronized (termination) {
            return stopped.get() && pending.isEmpty() && running == 0;
        }
    }

    @Override
    public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
        long deadline = System.nanoTime() + unit.toNanos(timeout);
        synchronized (termination) {
            while (!isTerminated()) {
                long left = deadline - System.nanoTime();
                if (left <= 0) {
                    return false;
                }
                TimeUnit.NANOSECONDS.timedWait(termination, left);
            }
        }
        return true;
    }

    private static final class Pending<V> extends CompletableFuture<V> implements ScheduledFuture<V> {
        private final long due;
        final boolean periodic;
        private TaskHandle handle;
        final AtomicBoolean executing = new AtomicBoolean();
        private long generation = 0L;

        private Pending(long due, boolean periodic) {
            this.due = due;
            this.periodic = periodic;
        }

        synchronized long nextGeneration() {
            return ++generation;
        }

        synchronized void installHandle(long expected, TaskHandle next) {
            if (isDone() || expected != generation) {
                next.cancel();
            } else {
                handle = next;
            }
        }

        synchronized void cancelHandle() {
            if (handle != null) {
                handle.cancel();
            }
        }

        @Override
        public long getDelay(TimeUnit unit) {
            return unit.convert(due - System.nanoTime(), TimeUnit.NANOSECONDS);
        }

        @Override
        public int compareTo(Delayed other) {
            return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS));
        }
    }
}
