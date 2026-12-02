package ru.privatenull.pnauth.platform

import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.TaskScope
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import java.time.Duration
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Delayed
import java.util.concurrent.Future
import java.util.concurrent.FutureTask
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Java executor contract for HTTP/JDBC integrations; every operation is owned and run by pnLibrary. */
class ModuleExecutor(private val tasks: TaskScope) :
    AbstractExecutorService(),
    ScheduledExecutorService {
    private val stopped = AtomicBoolean()
    private val termination = Object()
    private var running = 0
    private val pending = ConcurrentHashMap.newKeySet<Pending<*>>()
    override fun execute(command: Runnable) {
        val scheduled = enqueue(Callable { command.run() }, Duration.ZERO, null)
        // AbstractExecutorService.submit() wraps the command in a separate FutureTask.
        scheduled.whenComplete { _, _ -> if (scheduled.isCancelled) (command as? Future<*>)?.cancel(false) }
    }
    override fun schedule(command: Runnable, delay: Long, unit: TimeUnit): ScheduledFuture<*> = schedule(Callable { command.run() }, delay, unit)
    override fun <V> schedule(callable: Callable<V>, delay: Long, unit: TimeUnit): ScheduledFuture<V> =
        enqueue(callable, Duration.ofNanos(unit.toNanos(delay).coerceAtLeast(0)), null)
    override fun scheduleAtFixedRate(command: Runnable, initialDelay: Long, period: Long, unit: TimeUnit): ScheduledFuture<*> {
        require(period > 0)
        return enqueue(Callable { command.run() }, Duration.ofNanos(unit.toNanos(initialDelay).coerceAtLeast(0)), Duration.ofNanos(unit.toNanos(period)))
    }
    override fun scheduleWithFixedDelay(command: Runnable, initialDelay: Long, delay: Long, unit: TimeUnit): ScheduledFuture<*> {
        require(delay > 0)
        return enqueue(
            Callable { command.run() },
            Duration.ofNanos(unit.toNanos(initialDelay).coerceAtLeast(0)),
            Duration.ofNanos(unit.toNanos(delay)),
            fixedDelay = true,
        )
    }

    @Synchronized
    private fun <V> enqueue(callable: Callable<V>, delay: Duration, interval: Duration?, fixedDelay: Boolean = false): Pending<V> {
        if (stopped.get()) throw RejectedExecutionException("pnAuth executor is closed")
        val result = Pending<V>(System.nanoTime() + delay.toNanos(), interval != null)
        pending.add(result)
        result.whenComplete { _, _ ->
            pending.remove(result)
            result.cancelHandle()
            synchronized(termination) { termination.notifyAll() }
        }
        fun dispatch(wait: Duration) {
            val generation = result.nextGeneration()
            val handle = tasks.schedule(
                TaskSpec.builder().execution(TaskExecution.async()).delay(wait).interval(if (fixedDelay) null else interval)
                    .action {
                        val admitted = synchronized(termination) {
                            if (result.isDone || !result.executing.compareAndSet(false, true)) {
                                false
                            } else {
                                running++
                                true
                            }
                        }
                        if (admitted) {
                            try {
                                val value = callable.call()
                                if (interval == null) result.complete(value)
                            } catch (failure: Throwable) {
                                result.completeExceptionally(failure)
                                throw failure
                            } finally {
                                result.executing.set(false)
                                synchronized(termination) {
                                    running--
                                    termination.notifyAll()
                                }
                            }
                            if (fixedDelay && !result.isDone) {
                                try {
                                    dispatch(requireNotNull(interval))
                                } catch (failure: Throwable) {
                                    result.completeExceptionally(failure)
                                    throw failure
                                }
                            }
                        }
                    }.build(),
            )
            result.installHandle(generation, handle)
        }
        try {
            dispatch(delay)
        } catch (failure: Throwable) {
            result.completeExceptionally(failure)
            throw failure
        }
        return result
    }

    @Synchronized override fun shutdown() {
        synchronized(termination) {
            stopped.set(true)
            termination.notifyAll()
        }
        pending.filter { it.periodic }.forEach { it.cancel(false) }
    }

    @Synchronized override fun shutdownNow(): MutableList<Runnable> {
        synchronized(termination) {
            stopped.set(true)
            termination.notifyAll()
        }
        pending.toList().forEach { it.cancel(false) }
        return mutableListOf()
    }
    override fun isShutdown(): Boolean = stopped.get()
    override fun isTerminated(): Boolean = synchronized(termination) { stopped.get() && pending.isEmpty() && running == 0 }
    override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean {
        val deadline = System.nanoTime() + unit.toNanos(timeout)
        synchronized(termination) {
            while (!isTerminated) {
                val left = deadline - System.nanoTime()
                if (left <= 0) return false
                TimeUnit.NANOSECONDS.timedWait(termination, left)
            }
        }
        return true
    }

    private class Pending<V>(private val due: Long, val periodic: Boolean) :
        CompletableFuture<V>(),
        ScheduledFuture<V> {
        private var handle: TaskHandle? = null
        val executing = AtomicBoolean()
        private var generation = 0L

        @Synchronized fun nextGeneration(): Long = ++generation

        @Synchronized fun installHandle(expected: Long, next: TaskHandle) {
            if (isDone || expected != generation) next.cancel() else handle = next
        }

        @Synchronized fun cancelHandle() {
            handle?.cancel()
        }
        override fun getDelay(unit: TimeUnit): Long = unit.convert(due - System.nanoTime(), TimeUnit.NANOSECONDS)
        override fun compareTo(other: Delayed): Int = getDelay(TimeUnit.NANOSECONDS).compareTo(other.getDelay(TimeUnit.NANOSECONDS))
    }
}
