package ru.privatenull.pnauth.service.core

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.function.Supplier

/** Bounded auth work; the standalone Hub supplies its own executor, plugins use module-owned tasks. */
internal class AuthWorkers(threads: Int = configuredThreads(), capacity: Int = 1024, background: Executor? = null) {
    private val lock = Any()
    private val sequence = AtomicLong()
    private val own = if (background == null) {
        ThreadPoolExecutor(
            threads,
            threads,
            0,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue<Runnable>(capacity),
            { task -> Thread(task, "pnauth-hub-worker-${sequence.incrementAndGet()}").apply { isDaemon = true } },
        )
    } else {
        null
    }
    private val executor: Executor = background ?: requireNotNull(own)
    private val pending = HashSet<CompletableFuture<*>>()
    private val limit = threads + capacity
    private var running = 0
    private var closed = false
    private var afterStop: (() -> Unit)? = null

    fun <T> submit(supplier: Supplier<T>): CompletableFuture<T> {
        val result = CompletableFuture<T>()
        synchronized(lock) {
            if (closed || pending.size >= limit) return CompletableFuture.failedFuture(RejectedExecutionException("Auth queue is full or closed"))
            pending.add(result)
        }
        result.whenComplete { _, _ -> synchronized(lock) { pending.remove(result) } }
        try {
            executor.execute {
                val admitted = synchronized(lock) {
                    if (closed || result.isDone) {
                        false
                    } else {
                        running++
                        true
                    }
                }
                if (admitted) {
                    try {
                        result.complete(supplier.get())
                    } catch (
                        failure: Throwable,
                    ) {
                        result.completeExceptionally(failure)
                    } finally {
                        synchronized(lock) {
                            running--
                            finishClose()
                        }
                    }
                }
            }
        } catch (failure: RejectedExecutionException) {
            result.completeExceptionally(failure)
        }
        return result
    }

    fun close(afterStop: () -> Unit = {}) {
        synchronized(lock) {
            if (closed) return
            closed = true
            this.afterStop = afterStop
            pending.toList().forEach { it.cancel(false) }
            (executor as? ExecutorService)?.shutdownNow()
            finishClose()
        }
    }
    private fun finishClose() {
        if (closed && running == 0) {
            val closing = afterStop
            afterStop = null
            closing?.invoke()
        }
    }
    companion object {
        private fun configuredThreads(): Int = (
            System.getProperty("pnauth.workerThreads")?.toIntOrNull()
                ?: Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
            ).coerceIn(1, 64)
    }
}
