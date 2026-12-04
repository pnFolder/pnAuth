package ru.privatenull.pnauth.limbo.picolimbo;

import com.sun.jna.Pointer;
import ru.privatenull.pnauth.config.settings.LimboForwarding;
import ru.privatenull.pnauth.config.settings.LimboSettings;
import ru.privatenull.pnauth.limbo.ForwardingDetector;
import ru.privatenull.pnauth.limbo.LimboServer;
import ru.privatenull.pnauth.limbo.LimboServerState;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class PicoLimboServer implements LimboServer {
    public static final String ID = "pico_limbo";

    private final Path dataDirectory;
    private final Path limboConfigDirectory;
    private final LimboSettings settings;
    private final PicoLimboConfig picoConfig;
    private final ExecutorService providedExecutor;
    private final PicoLimboConfig.Endpoint endpoint;
    private final Object nativeLock = new Object();

    private volatile LimboServerState state = LimboServerState.STOPPED;
    private volatile PicoLimboLibrary.NativeApi nativeApi;
    private volatile Pointer cancellationToken;
    private volatile ExecutorService workerPool;

    public PicoLimboServer(
        Path dataDirectory,
        Path limboConfigDirectory,
        LimboSettings settings,
        PicoLimboConfig picoConfig
    ) {
        this(dataDirectory, limboConfigDirectory, settings, picoConfig, null);
    }

    public PicoLimboServer(
        Path dataDirectory,
        Path limboConfigDirectory,
        LimboSettings settings,
        PicoLimboConfig picoConfig,
        ExecutorService providedExecutor
    ) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
        this.limboConfigDirectory = Objects.requireNonNull(limboConfigDirectory, "limboConfigDirectory");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.picoConfig = Objects.requireNonNull(picoConfig, "picoConfig");
        this.providedExecutor = providedExecutor;
        this.endpoint = endpoint(settings, picoConfig);
    }

    private static PicoLimboConfig.Endpoint endpoint(LimboSettings settings, PicoLimboConfig toml) {
        if (settings.port() != 0) {
            // Свой toml главнее; иначе адрес берётся из limbo.yml.
            return settings.customToml()
                ? toml.endpoint(settings.host(), settings.port())
                : new PicoLimboConfig.Endpoint(settings.host(), settings.port());
        }
        try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getByName(settings.host()))) {
            return new PicoLimboConfig.Endpoint(settings.host(), probe.getLocalPort());
        } catch (IOException error) {
            throw new IllegalStateException("Не удалось найти свободный порт для Limbo на " + settings.host(), error);
        }
    }

    private void applyWorld(Path toml) throws IOException {
        if (settings.customToml()) {
            return;
        }
        // limboConfigDirectory — это <прокси>/plugins/pnAuth/limbo.
        Path pnAuth = limboConfigDirectory.toAbsolutePath().getParent();
        LimboForwarding forwarding = settings.forwarding();
        if (forwarding.mode() == LimboForwarding.Mode.AUTO) {
            forwarding = ForwardingDetector.detect(pnAuth.getParent().getParent());
        }
        String warning = PicoLimboWorldWriter.apply(toml, host() + ":" + port(), settings.world(), forwarding, pnAuth);
        if (warning != null) {
            System.getLogger("pnAuth").log(System.Logger.Level.WARNING, warning);
        }
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String host() {
        return endpoint.host();
    }

    @Override
    public int port() {
        return endpoint.port();
    }

    @Override
    public LimboServerState state() {
        return state;
    }

    @Override
    public synchronized void start() {
        if (state == LimboServerState.RUNNING || state == LimboServerState.STARTING) {
            return;
        }
        state = LimboServerState.STARTING;
        try {
            Files.createDirectories(limboConfigDirectory);
            Path toml = limboConfigDirectory.resolve("pico_limbo.toml");
            new PicoLimboConfigStore().prepareEmbedded(toml, host(), port());
            applyWorld(toml);
            PicoLimboLibrary.NativeApi api = PicoLimboLibrary.load(dataDirectory, settings);
            Pointer token = api.get_cancellation_token();
            if (token == Pointer.NULL) {
                throw new IllegalStateException("Failed to obtain cancellation token for PicoLimbo");
            }
            ExecutorService pool = providedExecutor != null ? providedExecutor : Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "pnAuth-PicoLimbo");
                thread.setDaemon(true);
                return thread;
            });
            String configFile = limboConfigDirectory.resolve("pico_limbo.toml").toAbsolutePath().toString();
            String[] arguments = new String[]{"pico_limbo", "--config", configFile};

            CompletableFuture<Void> startupFuture = CompletableFuture.runAsync(
                () -> api.start_app(token, arguments.length, arguments),
                pool
            );

            startupFuture.whenComplete((ignored, throwable) -> {
                if (throwable != null) {
                    synchronized (nativeLock) {
                        state = LimboServerState.FAILED;
                    }
                }
            });

            waitForPortReady(new InetSocketAddress(host(), port()), 10_000L);

            synchronized (nativeLock) {
                nativeApi = api;
                cancellationToken = token;
                workerPool = pool;
                state = LimboServerState.RUNNING;
            }
        } catch (Exception exception) {
            state = LimboServerState.FAILED;
            stop();
            throw new IllegalStateException("Failed to start PicoLimbo server", exception);
        }
    }

    @Override
    public synchronized void stop() {
        if (state == LimboServerState.STOPPED) {
            return;
        }
        state = LimboServerState.STOPPED;

        Pointer tokenToClean;
        PicoLimboLibrary.NativeApi apiToUse;
        ExecutorService poolToShutdown;

        synchronized (nativeLock) {
            tokenToClean = cancellationToken;
            apiToUse = nativeApi;
            poolToShutdown = workerPool;
            cancellationToken = null;
            nativeApi = null;
            workerPool = null;
        }

        if (apiToUse != null && tokenToClean != null && tokenToClean != Pointer.NULL) {
            try {
                apiToUse.stop_app(tokenToClean);
            } catch (Exception ignored) {
            }
        }

        if (poolToShutdown != null) {
            poolToShutdown.shutdown();
            try {
                if (!poolToShutdown.awaitTermination(5, TimeUnit.SECONDS)) {
                    poolToShutdown.shutdownNow();
                }
            } catch (InterruptedException interrupted) {
                poolToShutdown.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        if (apiToUse != null && tokenToClean != null && tokenToClean != Pointer.NULL) {
            try {
                apiToUse.cleanup_token(tokenToClean);
            } catch (Exception ignored) {
            }
        }

        state = LimboServerState.STOPPED;
    }

    private void waitForPortReady(InetSocketAddress address, long timeoutMillis) throws IOException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (System.currentTimeMillis() < deadline) {
            try (Socket socket = new Socket()) {
                socket.connect(address, 200);
                return;
            } catch (IOException ignored) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while waiting for PicoLimbo", interrupted);
                }
            }
        }
        throw new IOException("PicoLimbo did not become ready on " + address);
    }
}
