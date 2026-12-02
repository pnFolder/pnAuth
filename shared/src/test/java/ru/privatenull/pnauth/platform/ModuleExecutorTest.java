package ru.privatenull.pnauth.platform;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.TaskScope;
import org.pnfolder.pnlibrary.api.tasks.run.TaskContext;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleExecutorTest {
    @Test
    void orderlyShutdownFinishesAlreadyAcceptedWork() throws Exception {
        List<TaskSpec> specs = new ArrayList<>();
        ModuleExecutor executor = new ModuleExecutor(recordingScope(specs));
        Future<Integer> result = executor.submit((Callable<Integer>) () -> 42);
        executor.shutdown();
        assertFalse(result.isCancelled());
        assertFalse(executor.isTerminated());
        assertThrows(RejectedExecutionException.class, () -> executor.execute(() -> {
        }));
        run(single(specs));
        assertEquals(42, result.get(1, TimeUnit.SECONDS));
        assertTrue(executor.awaitTermination(1, TimeUnit.SECONDS));
    }

    @Test
    void fixedDelaySchedulesTheNextInvocationAfterCompletion() {
        List<TaskSpec> specs = new ArrayList<>();
        ModuleExecutor executor = new ModuleExecutor(recordingScope(specs));
        AtomicInteger invocations = new AtomicInteger();
        ScheduledFuture<?> result = executor.scheduleWithFixedDelay(invocations::incrementAndGet, 0, 3, TimeUnit.SECONDS);
        try {
            assertNull(single(specs).getInterval());
            run(single(specs));
            assertEquals(1, invocations.get());
            assertEquals(2, specs.size());
            assertEquals(Duration.ofSeconds(3), specs.get(1).getDelay());
            assertNull(specs.get(1).getInterval());
            result.cancel(false);
            run(specs.get(1));
            assertEquals(1, invocations.get());
        } finally {
            executor.shutdownNow();
        }
    }

    private TaskScope recordingScope(List<TaskSpec> specs) {
        return (TaskScope) Proxy.newProxyInstance(
            TaskScope.class.getClassLoader(),
            new Class<?>[]{TaskScope.class},
            (proxy, method, args) -> {
                if (!"schedule".equals(method.getName())) {
                    throw new IllegalStateException("Unexpected method: " + method.getName());
                }
                specs.add((TaskSpec) args[0]);
                return Proxy.newProxyInstance(
                    TaskHandle.class.getClassLoader(),
                    new Class<?>[]{TaskHandle.class},
                    (handleProxy, handleMethod, handleArgs) -> null
                );
            }
        );
    }

    private void run(TaskSpec spec) {
        TaskContext context = (TaskContext) Proxy.newProxyInstance(
            TaskContext.class.getClassLoader(),
            new Class<?>[]{TaskContext.class},
            (proxy, method, args) -> null
        );
        spec.getAction().run(context);
    }

    @Test
    void cancellingExecutorAlsoCancelsFuturesReturnedBySubmit() {
        TaskScope scope = (TaskScope) Proxy.newProxyInstance(
            TaskScope.class.getClassLoader(),
            new Class<?>[]{TaskScope.class},
            (proxy, method, args) -> Proxy.newProxyInstance(
                TaskHandle.class.getClassLoader(),
                new Class<?>[]{TaskHandle.class},
                (handleProxy, handleMethod, handleArgs) -> "isCancelled".equals(handleMethod.getName()) ? false : null
            )
        );
        ModuleExecutor executor = new ModuleExecutor(scope);
        Future<Integer> result = executor.submit((Callable<Integer>) () -> 42);
        executor.shutdownNow();
        assertTrue(result.isCancelled());
    }

    @Test
    void usesTheSuppliedScopeAndCancelsQueuedWorkOnReload() throws Exception {
        List<TaskSpec> specs = new ArrayList<>();
        List<Boolean> cancelled = new ArrayList<>();
        TaskScope scope = (TaskScope) Proxy.newProxyInstance(
            TaskScope.class.getClassLoader(),
            new Class<?>[]{TaskScope.class},
            (proxy, method, args) -> {
                if (!"schedule".equals(method.getName())) {
                    throw new IllegalStateException("Unexpected method: " + method.getName());
                }
                specs.add((TaskSpec) args[0]);
                int index = cancelled.size();
                cancelled.add(false);
                return Proxy.newProxyInstance(
                    TaskHandle.class.getClassLoader(),
                    new Class<?>[]{TaskHandle.class},
                    (handleProxy, operation, handleArgs) -> switch (operation.getName()) {
                        case "cancel" -> {
                            cancelled.set(index, true);
                            yield null;
                        }
                        case "isCancelled" -> cancelled.get(index);
                        default -> null;
                    }
                );
            }
        );
        ModuleExecutor executor = new ModuleExecutor(scope);
        ScheduledFuture<Integer> completed = executor.schedule((Callable<Integer>) () -> 42, 3, TimeUnit.SECONDS);
        assertEquals(TaskExecution.Kind.ASYNC, specs.get(0).getExecution().getKind());
        assertEquals(Duration.ofSeconds(3), specs.get(0).getDelay());
        assertFalse(completed.isDone());
        TaskContext context = (TaskContext) Proxy.newProxyInstance(
            TaskContext.class.getClassLoader(),
            new Class<?>[]{TaskContext.class},
            (proxy, method, args) -> null
        );
        specs.get(0).getAction().run(context);
        assertEquals(42, completed.get());
        AtomicBoolean ran = new AtomicBoolean();
        ScheduledFuture<?> queued = executor.schedule(() -> ran.set(true), 1, TimeUnit.SECONDS);
        ScheduledFuture<?> repeating = executor.scheduleAtFixedRate(() -> {
        }, 1, 2, TimeUnit.SECONDS);
        executor.shutdownNow();
        assertTrue(queued.isCancelled());
        assertTrue(repeating.isCancelled());
        assertTrue(cancelled.stream().allMatch(Boolean::booleanValue));
        specs.get(1).getAction().run(context);
        assertFalse(ran.get());
        assertTrue(executor.awaitTermination(1, TimeUnit.SECONDS));
        assertThrows(RejectedExecutionException.class, () -> executor.execute(() -> {
        }));
    }

    private static <T> T single(List<T> items) {
        if (items.size() != 1) {
            throw new IllegalStateException("Expected 1 element, got " + items.size());
        }
        return items.get(0);
    }
}
