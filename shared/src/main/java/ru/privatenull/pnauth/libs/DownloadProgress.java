package ru.privatenull.pnauth.libs;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Сообщения о долгой загрузке, чтобы она не выглядела зависанием. Быстрая загрузка проходит молча:
 * первая строка появляется только через {@link #PERIOD_MILLIS}.
 */
public final class DownloadProgress {
    static final long PERIOD_MILLIS = 3_000;
    /** Столько без единого нового байта — связь считается оборванной. */
    private static final long STALL_MILLIS = 30_000;

    private static volatile Consumer<String> log = line -> {
    };

    /** Идущее ожидание; {@code close} пишет итог, если до этого что-то было написано. */
    public interface Watch extends AutoCloseable {
        @Override
        void close();
    }

    private DownloadProgress() {
    }

    public static void use(Consumer<String> value) {
        log = value;
    }

    /** Раз в период пишет {@code status}, пока не закрыт. */
    public static Watch watch(String title, Supplier<String> status, Consumer<String> out) {
        return watch(title, status, out, PERIOD_MILLIS);
    }

    static Watch watch(String title, Supplier<String> status, Consumer<String> out, long period) {
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "pnauth-download-progress");
            thread.setDaemon(true);
            return thread;
        });
        long started = System.nanoTime();
        AtomicLong printed = new AtomicLong();
        timer.scheduleAtFixedRate(() -> {
            printed.incrementAndGet();
            out.accept(title + ": " + status.get() + ", подождите…");
        }, period, period, TimeUnit.MILLISECONDS);
        return () -> {
            timer.shutdownNow();
            if (printed.get() > 0) {
                out.accept(title + ": загружено за " + (System.nanoTime() - started) / 1_000_000_000L
                        + " с, продолжаю запуск.");
            }
        };
    }

    public static void note(String line) {
        log.accept(line);
    }

    /**
     * Копирует скачиваемый файл и сообщает, сколько мегабайт из скольких пришло.
     *
     * @param total размер из ответа сервера; 0 и меньше — неизвестен
     * @throws IOException файл больше {@code max} или связь замерла
     */
    public static void copy(String title, InputStream input, OutputStream output, long total, long max)
            throws IOException {
        AtomicLong done = new AtomicLong();
        AtomicLong lastByte = new AtomicLong(System.nanoTime());
        Supplier<String> status = () -> {
            // Чтение из сети само не прерывается: замершую связь обрываем закрытием потока.
            if (System.nanoTime() - lastByte.get() > STALL_MILLIS * 1_000_000L) {
                try {
                    input.close();
                } catch (IOException ignored) {
                    // чтение всё равно завершится ошибкой
                }
            }
            return total > 0
                    ? "скачано " + megabytes(done.get()) + " из " + megabytes(total) + " МБ ("
                    + done.get() * 100 / total + "%)"
                    : "скачано " + megabytes(done.get()) + " МБ";
        };
        try (Watch ignored = watch(title, status, log)) {
            byte[] buffer = new byte[65_536];
            for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
                if (done.addAndGet(read) > max) {
                    throw new IOException(title + ": файл больше допустимого размера");
                }
                lastByte.set(System.nanoTime());
                output.write(buffer, 0, read);
            }
        }
        if (total > 0 && done.get() < total) {
            throw new IOException(title + ": загрузка оборвалась, проверьте связь и перезапустите сервер");
        }
    }

    private static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f", bytes / 1_048_576.0);
    }
}
