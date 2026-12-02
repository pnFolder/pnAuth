package ru.privatenull.pnauth.message

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.pnfolder.pnlibrary.api.logging.LogLevel
import org.pnfolder.pnlibrary.core.logging.DiagnosticLogBuffer
import org.pnfolder.pnlibrary.core.logging.JournalSink
import org.pnfolder.pnlibrary.core.logging.ModuleLogging
import org.pnfolder.pnlibrary.spi.platform.PlatformIdentity
import org.pnfolder.pnlibrary.spi.platform.diagnostics.PlatformSnapshotProvider
import org.pnfolder.pnlibrary.spi.platform.logging.PlatformLogging
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership
import ru.privatenull.pnauth.config.ConfigTestSupport
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.nio.file.Path

class ModuleLoggingTest : ConfigTestSupport() {
    private val console = ArrayList<LogLevel>()
    private val journal = ArrayList<Pair<LogLevel, Throwable?>>()
    private val incidents = DiagnosticLogBuffer()
    private val native = object : PlatformLogging {
        override fun log(owner: Any, level: LogLevel, message: String, error: Throwable?) {
            console.add(level)
        }
    }
    private val ownership = object : PlatformOwnership {
        override fun ownerDetails(owner: Any): Map<String, String> = mapOf("id" to "pnauth", "name" to "pnAuth")
    }
    private val logger = ModuleLogging(
        native,
        ownership,
        stub<PlatformSnapshotProvider>(),
        stub<PlatformIdentity>(),
        incidents,
        JournalSink { _, level, _, error, _ -> journal.add(level to error) },
    ).logger(this, "pnauth")

    @Test
    fun parserWarningsReachTheLibraryJournalWithTheirStack() {
        MessageComponents.logging(logger)
        try {
            MessageComponents.deserialize("<auth:missing_action>button</auth>", MessageFormat.MINI_MESSAGE)
            assertEquals(LogLevel.WARNING, journal.single().first)
            assertNotNull(journal.single().second)
            assertFalse(incidents.snapshot().isEmpty())
        } finally {
            MessageComponents.logging(null)
        }
        MessageComponents.deserialize("<auth:missing_action>button</auth>", MessageFormat.MINI_MESSAGE)
        assertEquals(1, journal.size)
    }

    @Test
    fun debugDetailsStayOutOfConsoleButRemainInTheBlackBox() {
        val failure = IllegalStateException("delivery failed")
        logger.with("component", "auth-ui").debug("Result delivery cancelled", failure)
        assertTrue(console.isEmpty())
        assertEquals(LogLevel.DEBUG, journal.single().first)
        assertSame(failure, journal.single().second)
    }

    @Test
    fun configFallbackUsesTheModuleWarningLevel(@TempDir directory: Path) {
        val file = directory.resolve("config.yml")
        Files.writeString(file, "messages:\n  format: invalid-format\n")
        val config = configuration(file, logger)
        assertEquals(MessageFormat.MINI_MESSAGE, config.load().messageFormat)
        assertEquals(listOf(LogLevel.WARNING), journal.map { it.first })
    }

    private inline fun <reified T> stub(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java),
    ) { _, _, _ -> null } as T
}
