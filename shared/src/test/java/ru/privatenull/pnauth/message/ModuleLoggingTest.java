package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.message.render.MessageComponents;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.logging.LogLevel;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.core.logging.DiagnosticLogBuffer;
import org.pnfolder.pnlibrary.core.logging.ModuleLogging;
import org.pnfolder.pnlibrary.spi.platform.PlatformIdentity;
import org.pnfolder.pnlibrary.spi.platform.diagnostics.PlatformSnapshotProvider;
import org.pnfolder.pnlibrary.spi.platform.logging.PlatformLogging;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;
import ru.privatenull.pnauth.config.ConfigTestSupport;
import ru.privatenull.pnauth.config.PnAuthConfiguration;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleLoggingTest extends ConfigTestSupport {
    private record JournalEntry(LogLevel level, Throwable error) {
    }

    private final List<LogLevel> console = new ArrayList<>();
    private final List<JournalEntry> journal = new ArrayList<>();
    private final DiagnosticLogBuffer incidents = new DiagnosticLogBuffer();
    private final PlatformLogging nativeLogging = new PlatformLogging() {
        @Override
        public void log(Object owner, LogLevel level, String message, Throwable error) {
            console.add(level);
        }
    };
    private final PlatformOwnership ownership = new PlatformOwnership() {
        @Override
        public Map<String, String> ownerDetails(Object owner) {
            return Map.of("id", "pnauth", "name", "pnAuth");
        }
    };
    private final PnLogger logger = new ModuleLogging(
        nativeLogging,
        ownership,
        stub(PlatformSnapshotProvider.class),
        stub(PlatformIdentity.class),
        incidents,
        (owner, level, message, error, tags) -> journal.add(new JournalEntry(level, error))
    ).logger(this, "pnauth");

    @Test
    void parserWarningsReachTheLibraryJournalWithTheirStack() {
        MessageComponents.logging(logger);
        try {
            MessageComponents.deserialize("<auth:missing_action>button</auth>", MessageFormat.MINI_MESSAGE);
            JournalEntry entry = single(journal);
            assertEquals(LogLevel.WARNING, entry.level());
            assertNotNull(entry.error());
            assertFalse(incidents.snapshot().isEmpty());
        } finally {
            MessageComponents.logging(null);
        }
        MessageComponents.deserialize("<auth:missing_action>button</auth>", MessageFormat.MINI_MESSAGE);
        assertEquals(1, journal.size());
    }

    @Test
    void debugDetailsStayOutOfConsoleButRemainInTheBlackBox() {
        IllegalStateException failure = new IllegalStateException("delivery failed");
        logger.with("component", "auth-ui").debug("Result delivery cancelled", failure);
        assertTrue(console.isEmpty());
        JournalEntry entry = single(journal);
        assertEquals(LogLevel.DEBUG, entry.level());
        assertSame(failure, entry.error());
    }

    @Test
    void configFallbackUsesTheModuleWarningLevel(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("config.yml");
        Files.writeString(file, "messages:\n  format: invalid-format\n");
        PnAuthConfiguration config = configuration(file, logger);
        assertEquals(MessageFormat.MINI_MESSAGE, config.load().messageFormat());
        assertEquals(List.of(LogLevel.WARNING), journal.stream().map(JournalEntry::level).toList());
    }

    private static <T> T single(List<T> items) {
        if (items.size() != 1) {
            throw new IllegalStateException("Expected 1 element, got " + items.size());
        }
        return items.get(0);
    }

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type) {
        return (T) Proxy.newProxyInstance(
            type.getClassLoader(),
            new Class<?>[]{type},
            (proxy, method, args) -> null
        );
    }
}
