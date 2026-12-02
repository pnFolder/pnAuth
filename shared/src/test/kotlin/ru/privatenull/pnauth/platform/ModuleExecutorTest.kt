package ru.privatenull.pnauth.platform

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.TaskScope
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

class ModuleExecutorTest {
    @Test
    fun orderlyShutdownFinishesAlreadyAcceptedWork() {
        val specs = ArrayList<TaskSpec>()
        val executor = ModuleExecutor(recordingScope(specs))
        val result = executor.submit(Callable { 42 })
        executor.shutdown()
        assertFalse(result.isCancelled)
        assertFalse(executor.isTerminated)
        assertThrows(RejectedExecutionException::class.java) { executor.execute {} }
        run(specs.single())
        assertEquals(42, result.get(1, TimeUnit.SECONDS))
        assertTrue(executor.awaitTermination(1, TimeUnit.SECONDS))
    }

    @Test
    fun fixedDelaySchedulesTheNextInvocationAfterCompletion() {
        val specs = ArrayList<TaskSpec>()
        val executor = ModuleExecutor(recordingScope(specs))
        var invocations = 0
        val result = executor.scheduleWithFixedDelay({ invocations++ }, 0, 3, TimeUnit.SECONDS)
        try {
            assertNull(specs.single().interval)
            run(specs.single())
            assertEquals(1, invocations)
            assertEquals(2, specs.size)
            assertEquals(Duration.ofSeconds(3), specs[1].delay)
            assertNull(specs[1].interval)
            result.cancel(false)
            run(specs[1])
            assertEquals(1, invocations)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun recordingScope(specs: MutableList<TaskSpec>): TaskScope =
        Proxy.newProxyInstance(TaskScope::class.java.classLoader, arrayOf(TaskScope::class.java)) { _, method, args ->
            check(method.name == "schedule")
            specs.add(args[0] as TaskSpec)
            Proxy.newProxyInstance(TaskHandle::class.java.classLoader, arrayOf(TaskHandle::class.java)) { _, _, _ -> null }
        } as TaskScope

    private fun run(spec: TaskSpec) {
        val context = Proxy.newProxyInstance(
            org.pnfolder.pnlibrary.api.tasks.run.TaskContext::class.java.classLoader,
            arrayOf(org.pnfolder.pnlibrary.api.tasks.run.TaskContext::class.java),
        ) { _, _, _ -> null } as org.pnfolder.pnlibrary.api.tasks.run.TaskContext
        spec.action.run(context)
    }

    @Test
    fun cancellingExecutorAlsoCancelsFuturesReturnedBySubmit() {
        val scope = Proxy.newProxyInstance(TaskScope::class.java.classLoader, arrayOf(TaskScope::class.java)) { _, _, _ ->
            Proxy.newProxyInstance(TaskHandle::class.java.classLoader, arrayOf(TaskHandle::class.java)) { _, method, _ ->
                if (method.name == "isCancelled") false else null
            }
        } as TaskScope
        val executor = ModuleExecutor(scope)
        val result = executor.submit(Callable { 42 })
        executor.shutdownNow()
        assertTrue(result.isCancelled)
    }

    @Test
    fun usesTheSuppliedScopeAndCancelsQueuedWorkOnReload() {
        val specs = ArrayList<TaskSpec>()
        val cancelled = ArrayList<Boolean>()
        val scope = Proxy.newProxyInstance(TaskScope::class.java.classLoader, arrayOf(TaskScope::class.java)) { _, method, args ->
            check(method.name == "schedule")
            specs.add(args[0] as TaskSpec)
            val index = cancelled.size
            cancelled.add(false)
            Proxy.newProxyInstance(TaskHandle::class.java.classLoader, arrayOf(TaskHandle::class.java)) { _, operation, _ ->
                when (operation.name) {
                    "cancel" -> {
                        cancelled[index] = true
                        null
                    }

                    "isCancelled" -> cancelled[index]

                    else -> null
                }
            }
        } as TaskScope
        val executor = ModuleExecutor(scope)
        val completed = executor.schedule(Callable { 42 }, 3, TimeUnit.SECONDS)
        assertEquals(TaskExecution.Kind.ASYNC, specs[0].execution.kind)
        assertEquals(Duration.ofSeconds(3), specs[0].delay)
        assertFalse(completed.isDone)
        val context = Proxy.newProxyInstance(
            org.pnfolder.pnlibrary.api.tasks.run.TaskContext::class.java.classLoader,
            arrayOf(org.pnfolder.pnlibrary.api.tasks.run.TaskContext::class.java),
        ) { _, _, _ -> null } as org.pnfolder.pnlibrary.api.tasks.run.TaskContext
        specs[0].action.run(context)
        assertEquals(42, completed.get())
        var ran = false
        val queued = executor.schedule({ ran = true }, 1, TimeUnit.SECONDS)
        val repeating = executor.scheduleAtFixedRate({}, 1, 2, TimeUnit.SECONDS)
        executor.shutdownNow()
        assertTrue(queued.isCancelled)
        assertTrue(repeating.isCancelled)
        assertTrue(cancelled.all { it })
        specs[1].action.run(context)
        assertFalse(ran)
        assertTrue(executor.awaitTermination(1, TimeUnit.SECONDS))
        assertThrows(RejectedExecutionException::class.java) { executor.execute {} }
    }
}
