package ru.privatenull.pnauth.paperagent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Следит, жив ли процесс, который запустил этот сервер: умер прокси — сервер выключается сам, а не висит сиротой.
 * Работает и на Java 8 (там нет {@code ProcessHandle}): раз в несколько секунд спрашивает у системы.
 */
final class OwnerWatch {
    private OwnerWatch() {
    }

    /** Запускает проверку в отдельном потоке; {@code onGone} вызывается один раз, когда процесса нет. */
    static void start(long pid, long periodSeconds, Runnable onGone) {
        start(() -> alive(pid), periodSeconds, onGone);
    }

    static Thread start(BooleanSupplier alive, long periodSeconds, Runnable onGone) {
        Thread thread = new Thread(() -> {
            while (alive.getAsBoolean()) {
                try {
                    TimeUnit.SECONDS.sleep(periodSeconds);
                } catch (InterruptedException stop) {
                    return;
                }
            }
            onGone.run();
        }, "pnAuth-owner-watch");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        byte[] chunk = new byte[1024];
        for (int read = in.read(chunk); read != -1; read = in.read(chunk)) {
            result.write(chunk, 0, read);
        }
        return new String(result.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Если спросить систему не вышло, считаем, что процесс жив: лучше лишний раз не выключить сервер. */
    static boolean alive(long pid) {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String[] command = windows
            ? new String[] {"tasklist", "/FI", "PID eq " + pid, "/NH"}
            : new String[] {"kill", "-0", Long.toString(pid)};
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String output = readAll(process.getInputStream());
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return true;
            }
            if (windows) {
                return output.contains(Long.toString(pid));
            }
            return process.exitValue() == 0;
        } catch (IOException | InterruptedException unavailable) {
            return true;
        }
    }
}
