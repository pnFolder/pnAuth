package ru.privatenull.pnauth.libs;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DownloadProgressTest {
    @Test
    void speaksOnlyWhenSlow() throws InterruptedException {
        List<String> lines = new CopyOnWriteArrayList<>();
        DownloadProgress.watch("Файл", () -> "идёт", lines::add, 60_000).close();
        assertTrue(lines.isEmpty());
        try (DownloadProgress.Watch ignored = DownloadProgress.watch("Файл", () -> "идёт", lines::add, 10)) {
            Thread.sleep(100);
        }
        assertTrue(lines.get(0).startsWith("Файл: идёт"));
        assertTrue(lines.get(lines.size() - 1).contains("продолжаю запуск"));
    }

    @Test
    void copiesAndRejectsCutOrOversizedFiles() throws IOException {
        byte[] data = {1, 2, 3};
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        DownloadProgress.copy("Файл", new ByteArrayInputStream(data), output, 3, 10);
        assertArrayEquals(data, output.toByteArray());
        assertThrows(IOException.class, () -> DownloadProgress.copy("Файл", new ByteArrayInputStream(data),
                new ByteArrayOutputStream(), 5, 10));
        assertThrows(IOException.class, () -> DownloadProgress.copy("Файл", new ByteArrayInputStream(data),
                new ByteArrayOutputStream(), 3, 2));
    }
}
