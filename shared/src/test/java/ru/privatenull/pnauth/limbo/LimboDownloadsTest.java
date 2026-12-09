package ru.privatenull.pnauth.limbo;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimboDownloadsTest {
    @AfterEach
    void reset() {
        LimboDownloads.clear();
    }

    @Test
    void findsFailureAndTellsWhereToPutTheFile() {
        LimboDownloadException failure = new LimboDownloadException("https://example.com/a.jar",
                Path.of("plugins", "a.jar"), new IOException("нет связи"));
        assertTrue(LimboDownloads.find(new IllegalStateException(failure)).isPresent());
        assertEquals(1, LimboDownloads.report().size());
        LimboDownloads.failed(failure);
        String report = String.join("\n", LimboDownloads.report());
        assertTrue(report.contains("plugins/a.jar") && report.contains("https://example.com/a.jar"));
    }
}
