package ru.privatenull.pnauth.integration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.pnfolder.pnlibrary.api.diagnostics.report.DiagnosticContainer
import org.pnfolder.pnlibrary.api.logging.LogLevel
import org.pnfolder.pnlibrary.api.logging.MessageBox
import org.pnfolder.pnlibrary.api.logging.PnLogger
import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import org.pnfolder.pnlibrary.api.plugin.PluginBuilder
import org.pnfolder.pnlibrary.api.plugin.PluginRegistration
import org.pnfolder.pnlibrary.api.plugin.PluginRegistry
import org.pnfolder.pnlibrary.api.plugin.lifecycle.PluginLifecycle
import org.pnfolder.pnlibrary.api.runtime.PnLibrary
import org.pnfolder.pnlibrary.api.services.ServiceManager
import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.TaskScope
import ru.privatenull.pnauth.api.AuthApi
import java.lang.reflect.Proxy
import java.nio.file.Path
import java.util.function.Consumer

class PnLibraryRuntimeTest {
    @Test
    fun diagnosticsBelongToTheRegisteredModuleAndRetainPlatformMetadata(@TempDir folder: Path) {
        val fixture = Fixture()
        fixture.runtime.register(folder, "Velocity") { mapOf("version" to "test") }
        try {
            assertEquals("pnauth", fixture.moduleName)
            assertEquals("module", fixture.diagnosticsOwner)
            assertEquals("Velocity", fixture.container!!.collect()["platform"])
            assertEquals("test", fixture.container!!.collect()["version"])
            assertEquals(false, fixture.container!!.collect()["apiAvailable"])
            fixture.runtime.bindApi(stub<AuthApi> { _, _ -> null })
            assertEquals(true, fixture.container!!.collect()["apiAvailable"])
        } finally {
            fixture.runtime.close()
        }
        assertTrue(fixture.closed)
        assertTrue(fixture.taskCancelled)
    }

    @Test
    fun failedStartupIsCriticalAndDoesNotPrintAnEnabledCard(@TempDir folder: Path) {
        val fixture = Fixture()
        fixture.runtime.register(folder, "Velocity") { emptyMap() }
        try {
            fixture.runtime.enabled("Velocity")
            assertEquals(listOf(LogLevel.CRITICAL), fixture.levels)
            assertFalse(fixture.enabledCard)
        } finally {
            fixture.runtime.close()
        }
    }

    @Test
    fun registrationStillClosesWhenTheShutdownCardFails(@TempDir folder: Path) {
        val fixture = Fixture(failCard = true)
        fixture.runtime.register(folder, "Velocity") { emptyMap() }
        assertThrows(IllegalStateException::class.java) { fixture.runtime.close() }
        assertTrue(fixture.closed)
        assertTrue(fixture.taskCancelled)
    }

    @Suppress("UNCHECKED_CAST")
    private class Fixture(private val failCard: Boolean = false) {
        var closed = false
        var enabledCard = false
        var taskCancelled = false
        var moduleName: String? = null
        var diagnosticsOwner: String? = null
        var container: DiagnosticContainer? = null
        val levels = ArrayList<LogLevel>()
        private val logger = object : PnLogger {
            override fun log(level: LogLevel, message: String, error: Throwable?, context: Map<String, *>) {
                levels.add(level)
            }
        }
        private lateinit var builder: PluginBuilder
        private lateinit var box: MessageBox
        private var phase = "plugin"
        private val lifecycle = stub<PluginLifecycle> { method, _ ->
            if (method == "enabled") enabledCard = true
            box
        }
        private val scope = stub<TaskScope> { _, _ ->
            stub<TaskHandle> { method, _ ->
                if (method == "cancel") taskCancelled = true
                null
            }
        }
        private val module = stub<ModuleContext> { method, _ ->
            when (method) {
                "getLogger" -> logger
                "getTasks" -> scope
                "getLifecycle" -> lifecycle
                "getServices" -> stub<ServiceManager> { _, _ -> null }
                "isClosed" -> closed
                else -> null
            }
        }
        private val registration = stub<PluginRegistration> { method, args ->
            when (method) {
                "registerModule" -> {
                    moduleName = args[0].toString()
                    phase = "module"
                    (args[1] as Consumer<PluginBuilder>).accept(builder)
                    module
                }

                "close" -> {
                    closed = true
                    null
                }

                "isClosed" -> closed

                else -> null
            }
        }
        private val registry = stub<PluginRegistry> { _, args ->
            (args[1] as Consumer<PluginBuilder>).accept(builder)
            registration
        }
        val runtime: PnLibraryRuntime
        init {
            box = stub { method, _ ->
                if (method == "show" && failCard) throw IllegalStateException("card failed")
                if (method == "show") null else box
            }
            builder = stub { method, args ->
                if (method == "diagnostics") {
                    diagnosticsOwner = phase
                    container = args[1] as DiagnosticContainer
                }
                builder
            }
            val library = stub<PnLibrary> { method, _ -> if (method == "getPlugins") registry else null }
            val constructor = PnLibraryRuntime::class.java.getDeclaredConstructor(Any::class.java, PnLibrary::class.java)
            constructor.isAccessible = true
            runtime = constructor.newInstance(this, library)
        }
    }

    companion object {
        private inline fun <reified T> stub(crossinline call: (String, Array<out Any?>) -> Any?): T =
            Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
                call(method.name, args ?: emptyArray())
            } as T
    }
}
