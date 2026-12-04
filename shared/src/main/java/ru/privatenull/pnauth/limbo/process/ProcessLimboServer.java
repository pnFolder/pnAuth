package ru.privatenull.pnauth.limbo.process;

import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerState;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Встроенный сервер в отдельном процессе Java. Запускается в фоне (первый запуск качает файлы),
 * проверяется раз в 15 секунд и перезапускается, если упал или не отвечает.
 */
public final class ProcessLimboServer implements LimboServer {
    /** Что запустить; готовится при каждом запуске. */
    public record Launch(Path java, List<String> jvmFlags, Path jar, List<String> arguments,
                         List<String> consoleCommands) {
    }

    @FunctionalInterface
    public interface Preparation {
        Launch prepare(Path folder, String host, int port) throws IOException;
    }

    private static final int MAX_RESTARTS = 3;
    private static final long CHECK_MILLIS = 15_000;
    private static final long START_LIMIT_MILLIS = 5 * 60_000;
    private static final long STABLE_MILLIS = 10 * 60_000;
    private static final System.Logger LOG = System.getLogger("pnAuth");

    private final String id;
    private final Path folder;
    private final String host;
    private final int port;
    private final Preparation preparation;

    private volatile LimboServerState state = LimboServerState.STOPPED;
    private volatile Process process;
    private volatile Thread supervisor;
    private Thread shutdownHook;

    public ProcessLimboServer(String id, Path folder, String host, int port, Preparation preparation) {
        this.id = id;
        this.folder = folder;
        this.host = host;
        this.port = port != 0 ? port : freePort(host);
        this.preparation = preparation;
    }

    private static int freePort(String host) {
        try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getByName(host))) {
            return probe.getLocalPort();
        } catch (IOException error) {
            throw new IllegalStateException("Не удалось найти свободный порт на " + host, error);
        }
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String host() {
        return host;
    }

    @Override
    public int port() {
        return port;
    }

    @Override
    public LimboServerState state() {
        return state;
    }

    @Override
    public synchronized void start() {
        // После FAILED поток уже закончился, и start запускает всё заново.
        if (supervisor != null && supervisor.isAlive()) {
            return;
        }
        state = LimboServerState.STARTING;
        if (shutdownHook == null) {
            shutdownHook = new Thread(this::kill, "pnAuth-" + id + "-shutdown");
            Runtime.getRuntime().addShutdownHook(shutdownHook);
        }
        supervisor = new Thread(this::supervise, "pnAuth-" + id);
        supervisor.setDaemon(true);
        supervisor.start();
    }

    private void supervise() {
        Thread self = Thread.currentThread();
        int restarts = 0;
        while (supervisor == self) {
            long started = System.currentTimeMillis();
            try {
                run(self);
            } catch (InterruptedException stopped) {
                return;
            } catch (Exception error) {
                if (supervisor != self) {
                    return;
                }
                LOG.log(System.Logger.Level.ERROR, "Встроенный сервер " + id + ": " + error.getMessage()
                    + ". Подробности: " + folder.resolve("console.log"));
            }
            if (supervisor != self) {
                return;
            }
            kill();
            if (System.currentTimeMillis() - started > STABLE_MILLIS) {
                restarts = 0;
            }
            if (++restarts > MAX_RESTARTS) {
                state = LimboServerState.FAILED;
                LOG.log(System.Logger.Level.ERROR, "Встроенный сервер " + id + " падает снова и снова, "
                    + "больше не перезапускаю. Исправьте причину и выполните /pnauth limbo restart.");
                return;
            }
            state = LimboServerState.STARTING;
            try {
                Thread.sleep(5_000L * restarts);
            } catch (InterruptedException stopped) {
                return;
            }
        }
    }

    /** Один запуск; всегда заканчивается исключением, когда сервер упал или перестал отвечать. */
    private void run(Thread self) throws IOException, InterruptedException {
        Files.createDirectories(folder);
        killLeftover();
        Launch launch = preparation.prepare(folder, host, port);
        List<String> command = new ArrayList<>();
        command.add(launch.java().toAbsolutePath().toString());
        command.addAll(launch.jvmFlags());
        command.add("-jar");
        command.add(launch.jar().toAbsolutePath().toString());
        command.addAll(launch.arguments());
        Process started;
        synchronized (this) {
            if (supervisor != self) {
                throw new InterruptedException();
            }
            started = new ProcessBuilder(command)
                .directory(folder.toFile())
                .redirectErrorStream(true)
                .redirectOutput(folder.resolve("console.log").toFile())
                .start();
            process = started;
        }
        Files.writeString(folder.resolve("server.pid"), Long.toString(started.pid()));

        long deadline = System.currentTimeMillis() + START_LIMIT_MILLIS;
        while (!answers()) {
            if (!started.isAlive()) {
                throw new IOException("процесс завершился с кодом " + started.exitValue());
            }
            if (System.currentTimeMillis() > deadline) {
                throw new IOException("не открыл порт " + port + " за 5 минут");
            }
            Thread.sleep(500);
        }
        state = LimboServerState.RUNNING;
        LOG.log(System.Logger.Level.INFO, "Встроенный сервер " + id + " запущен на " + host + ":" + port);
        for (String line : launch.consoleCommands()) {
            send(started, line);
        }

        int failures = 0;
        while (!started.waitFor(CHECK_MILLIS, TimeUnit.MILLISECONDS)) {
            failures = answers() ? 0 : failures + 1;
            if (failures >= 3) {
                throw new IOException("не отвечает на порту " + port);
            }
        }
        throw new IOException("процесс завершился с кодом " + started.exitValue());
    }

    private boolean answers() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 500);
            return true;
        } catch (IOException closed) {
            return false;
        }
    }

    private static void send(Process target, String line) {
        try {
            OutputStream input = target.getOutputStream();
            input.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            input.flush();
        } catch (IOException ignored) {
            // Процесс уже закрыл ввод.
        }
    }

    /** Если прокси упал, прошлый сервер мог остаться жить и занимать порт. */
    private void killLeftover() throws IOException {
        Path pid = folder.resolve("server.pid");
        if (!Files.isRegularFile(pid)) {
            return;
        }
        try {
            ProcessHandle.of(Long.parseLong(Files.readString(pid).trim()))
                // Номер мог достаться чужому процессу: трогаем только java.
                .filter(handle -> handle.info().command()
                    .map(path -> path.endsWith("java") || path.endsWith("java.exe")).orElse(false))
                .ifPresent(handle -> {
                    handle.destroyForcibly();
                    handle.onExit().completeOnTimeout(handle, 10, TimeUnit.SECONDS).join();
                });
        } catch (NumberFormatException broken) {
            LOG.log(System.Logger.Level.WARNING, "Повреждён " + pid);
        }
        Files.delete(pid);
    }

    private void kill() {
        Process running = process;
        process = null;
        if (running == null || !running.isAlive()) {
            return;
        }
        // "stop" понимают и Paper, и NanoLimbo.
        send(running, "stop");
        try {
            if (!running.waitFor(10, TimeUnit.SECONDS)) {
                running.destroyForcibly();
            }
        } catch (InterruptedException interrupted) {
            running.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void stop() {
        Thread old;
        synchronized (this) {
            old = supervisor;
            supervisor = null;
        }
        if (old == null) {
            return;
        }
        old.interrupt();
        kill();
        try {
            // Ждём поток, чтобы следующий start не столкнулся с ним.
            old.join(5_000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        state = LimboServerState.STOPPED;
    }
}
