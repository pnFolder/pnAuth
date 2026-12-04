package ru.privatenull.pnauth.hub.addon;

import com.sun.net.httpserver.HttpHandler;
import org.pnfolder.pnlibrary.api.config.ConfigScope;
import org.pnfolder.pnlibrary.config.YamlConfigurations;
import org.pnfolder.pnlibrary.spi.platform.plugin.PlatformOwnership;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthClusterApi;
import ru.privatenull.pnauth.api.ClusterMessenger;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.cluster.DefaultClusterMessenger;
import ru.privatenull.pnauth.hub.client.wire.HubEventWire;
import ru.privatenull.pnauth.hub.http.HubHttpServer;
import ru.privatenull.pnauth.storage.AddonDataKeys;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.VerificationService;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Discovers, enables, and shuts down {@link HubAddon} extensions running inside {@code pnAuth Hub}. */
public final class HubAddonManager implements AutoCloseable {
    private static final System.Logger LOG = System.getLogger(HubAddonManager.class.getName());
    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private final Path addonsDirectory;
    private final AuthRepository repository;
    private final HubHttpServer server;
    private final Clock clock;
    private final ScheduledExecutorService scheduler;
    private final DefaultClusterMessenger messenger;
    private final DefaultVerificationService verification;
    private final List<HubAddon> addons = new ArrayList<>();
    private final List<AutoCloseable> subscriptions = new ArrayList<>();
    private final List<URLClassLoader> loaders = new ArrayList<>();
    private final List<YamlConfigurations> configServices = new ArrayList<>();
    private boolean started;
    private final boolean ownVerification;

    public HubAddonManager(Path addonsDirectory, AuthRepository repository, HubHttpServer server) {
        this(addonsDirectory, repository, server, Clock.systemUTC());
    }

    /** {@code shared} — проверка подтверждений встроенных ботов; она сама получает события прокси. */
    public HubAddonManager(Path addonsDirectory, AuthRepository repository, HubHttpServer server,
                           DefaultVerificationService shared) {
        this(addonsDirectory, repository, server, Clock.systemUTC(), shared);
    }

    public HubAddonManager(
            Path addonsDirectory,
            AuthRepository repository,
            HubHttpServer server,
            Clock clock
    ) {
        this(addonsDirectory, repository, server, clock, null);
    }

    private HubAddonManager(Path addonsDirectory, AuthRepository repository, HubHttpServer server, Clock clock,
                            DefaultVerificationService shared) {
        this.addonsDirectory = Objects.requireNonNull(addonsDirectory, "addonsDirectory");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.server = Objects.requireNonNull(server, "server");
        this.clock = clock != null ? clock : Clock.systemUTC();
        this.scheduler = Executors.newScheduledThreadPool(2, task -> {
            Thread thread = new Thread(task, "pnauth-hub-addons");
            thread.setDaemon(true);
            return thread;
        });
        this.messenger = new DefaultClusterMessenger((channel, targetNode, attributes) ->
                publishHubCustomEvent(channel, targetNode, null, attributes)
        );
        this.ownVerification = shared == null;
        this.verification = shared != null ? shared : new DefaultVerificationService(
                directStorage(DefaultVerificationService.BINDINGS_NAMESPACE),
                directStorage(DefaultVerificationService.LINK_CODES_NAMESPACE),
                directStorage(DefaultVerificationService.REQUEST_STATE_NAMESPACE),
                null,
                new DefaultVerificationService.ClusterBridge() {
                    @Override
                    public void sendToHub(String channel, UUID playerId, Map<String, String> payload) {
                    }

                    @Override
                    public void sendToNode(String targetNode, String channel, UUID playerId, Map<String, String> payload) {
                        publishHubCustomEvent(channel, targetNode, playerId, payload);
                    }
                },
                false,
                this.clock,
                this.scheduler
        );
        this.subscriptions.add(server.events().subscribe(event -> {
            if (event.type() == ClusterEvent.Type.CUSTOM && !AuthClusterApi.HUB_TARGET.equals(event.sourceNode())) {
                if (!messenger.dispatch(event) && ownVerification) {
                    verification.handleClusterEvent(event.sourceNode(), event.ticketId(), event.playerId(), event.attributes());
                }
            }
        }));
    }

    public void loadFromDirectory() throws IOException {
        Files.createDirectories(addonsDirectory);
        List<Path> jars;
        try (Stream<Path> entries = Files.list(addonsDirectory)) {
            jars = entries
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .sorted()
                    .toList();
        }
        for (Path jar : jars) {
            URLClassLoader loader = new URLClassLoader(
                    new URL[]{jar.toUri().toURL()},
                    HubAddon.class.getClassLoader()
            );
            loaders.add(loader);
            for (HubAddon addon : ServiceLoader.load(HubAddon.class, loader)) {
                register(addon);
            }
        }
    }

    public void register(HubAddon addon) {
        Objects.requireNonNull(addon, "addon");
        String id = validateId(addon.id());
        for (HubAddon existing : addons) {
            if (existing.id().equals(id)) {
                throw new IllegalStateException("Duplicate Hub addon id: " + id);
            }
        }
        addons.add(addon);
    }

    public void enableAll() throws Exception {
        if (started) {
            return;
        }
        started = true;
        for (HubAddon addon : addons) {
            String id = validateId(addon.id());
            Path folder = addonsDirectory.resolve(id);
            Files.createDirectories(folder);
            YamlConfigurations yamlService = new YamlConfigurations(new PlatformOwnership() {
                @Override
                public Path ownerDataFolder(Object owner) {
                    return folder;
                }

                @Override
                public Map<String, String> ownerDetails(Object owner) {
                    return Map.of("id", id);
                }
            });
            configServices.add(yamlService);
            addon.onEnable(new ContextImpl(id, folder, yamlService.scope(addon)));
        }
    }

    public List<HubAddon> addons() {
        return Collections.unmodifiableList(addons);
    }

    public VerificationService verification() {
        return verification;
    }

    public ClusterMessenger messaging() {
        return messenger;
    }

    @Override
    public void close() {
        for (int i = addons.size() - 1; i >= 0; i--) {
            try {
                addons.get(i).onDisable();
            } catch (Throwable failure) {
                LOG.log(System.Logger.Level.ERROR, "Аддон " + addons.get(i).id() + " не выключился", failure);
            }
        }
        if (ownVerification) {
            verification.close();
        }
        messenger.clear();
        for (AutoCloseable subscription : subscriptions) {
            try {
                subscription.close();
            } catch (Throwable failure) {
                LOG.log(System.Logger.Level.WARNING, "Подписка аддона не закрылась", failure);
            }
        }
        subscriptions.clear();
        scheduler.shutdownNow();
        for (URLClassLoader loader : loaders) {
            try {
                loader.close();
            } catch (IOException failure) {
                LOG.log(System.Logger.Level.WARNING, "Jar аддона не закрылся", failure);
            }
        }
        loaders.clear();
        for (YamlConfigurations yamlService : configServices) {
            try {
                yamlService.close();
            } catch (Throwable failure) {
                LOG.log(System.Logger.Level.WARNING, "Настройки аддона не закрылись", failure);
            }
        }
        configServices.clear();
    }

    private static String validateId(String id) {
        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("Hub addon id must match [A-Za-z0-9._-]{1,64}");
        }
        return id;
    }

    private static HubAccountInfo toInfo(AuthRecord record) {
        return new HubAccountInfo(
                record.uniqueId(),
                record.username(),
                record.realName(),
                record.premium(),
                record.totpSecret() != null && !record.totpSecret().isBlank()
        );
    }

    private final class ContextImpl implements HubAddonContext {
        private final String addonId;
        private final Path folder;
        private final ConfigScope configScope;

        private ContextImpl(String addonId, Path folder, ConfigScope configScope) {
            this.addonId = addonId;
            this.folder = folder;
            this.configScope = configScope;
        }

        @Override
        public Path dataFolder() {
            return folder;
        }

        @Override
        public ConfigScope configs() {
            return configScope;
        }

        @Override
        public AddonStorage addonStorage(String namespace) {
            return directStorage(AddonDataKeys.requireNamespace(namespace));
        }

        @Override
        public VerificationService verification() {
            return verification;
        }

        @Override
        public ClusterMessenger messaging() {
            return messenger;
        }

        @Override
        public AutoCloseable subscribe(Consumer<ClusterEvent> listener) {
            Objects.requireNonNull(listener, "listener");
            AutoCloseable sub = server.events().subscribe(event -> {
                if (!Objects.equals(hubNodeId(), event.sourceNode())) {
                    listener.accept(event);
                }
            });
            subscriptions.add(sub);
            return sub;
        }

        @Override
        public AutoCloseable subscribe(String channel, Consumer<ClusterEvent> listener) {
            String normalizedChannel = AddonDataKeys.requireBounded(
                    channel, "channel", AddonDataKeys.MAX_NAMESPACE_LENGTH, false
            );
            Objects.requireNonNull(listener, "listener");
            return subscribe(event -> {
                if (event.type() == ClusterEvent.Type.CUSTOM && Objects.equals(normalizedChannel, event.ticketId())) {
                    listener.accept(event);
                }
            });
        }

        @Override
        public long publishEvent(String channel, String targetNode, UUID playerId, Map<String, String> payload) {
            return publishHubCustomEvent(channel, targetNode, playerId, payload);
        }

        @Override
        public Optional<HubAccountInfo> findAccount(UUID uniqueId) {
            return uniqueId == null ? Optional.empty() : repository.findByUniqueId(uniqueId).map(HubAddonManager::toInfo);
        }

        @Override
        public Optional<HubAccountInfo> findAccount(String username) {
            if (username == null || username.isBlank()) {
                return Optional.empty();
            }
            return repository.findByUsername(username.toLowerCase(Locale.ROOT)).map(HubAddonManager::toInfo);
        }

        @Override
        public ScheduledExecutorService scheduler() {
            return scheduler;
        }

        @Override
        public void registerHttpRoute(String relativePath, HttpHandler handler) {
            Objects.requireNonNull(handler, "handler");
            String clean = relativePath == null ? "" : relativePath.strip();
            while (clean.startsWith("/")) {
                clean = clean.substring(1);
            }
            if (clean.isEmpty()) {
                throw new IllegalArgumentException("relativePath must not be empty");
            }
            server.registerAddonRoute("/addons/" + addonId + "/" + clean, handler);
        }
    }

    private AddonStorage directStorage(String namespace) {
        return new DirectAddonStorage(namespace);
    }

    private long publishHubCustomEvent(String channel, String targetNode, UUID playerId, Map<String, String> payload) {
        String normalizedChannel = AddonDataKeys.requireBounded(
                channel, "channel", AddonDataKeys.MAX_NAMESPACE_LENGTH, false
        );
        String normalizedTarget = (targetNode != null && !targetNode.isBlank())
                ? AddonDataKeys.requireBounded(targetNode, "targetNode", AddonDataKeys.MAX_NAMESPACE_LENGTH, false)
                : null;
        Map<String, String> copy = payload != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(payload))
                : Map.of();
        ClusterEvent.rejectSensitiveAttributes(copy);
        ClusterEvent event = new ClusterEvent(
                UUID.randomUUID(),
                ClusterEvent.Type.CUSTOM,
                AuthClusterApi.HUB_TARGET,
                normalizedTarget,
                playerId,
                normalizedChannel,
                Instant.ofEpochMilli(clock.millis()),
                copy
        );
        return server.events().publish(HubEventWire.from(event));
    }

    private final class DirectAddonStorage implements AddonStorage {
        private final String namespace;

        private DirectAddonStorage(String namespace) {
            this.namespace = namespace;
        }

        @Override
        public String namespace() {
            return namespace;
        }

        @Override
        public CompletableFuture<Optional<String>> get(String owner, String key) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            String normalizedKey = AddonDataKeys.requireKey(key);
            return CompletableFuture.supplyAsync(
                    () -> repository.findAddonData(namespace, normalizedOwner, normalizedKey, clock.millis()),
                    scheduler
            );
        }

        @Override
        public CompletableFuture<Map<String, String>> entries(String owner) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            return CompletableFuture.supplyAsync(
                    () -> repository.findAddonEntries(namespace, normalizedOwner, clock.millis()),
                    scheduler
            );
        }

        @Override
        public CompletableFuture<Void> put(String owner, String key, String value, Duration ttl) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            String normalizedKey = AddonDataKeys.requireKey(key);
            if (value == null) {
                throw new IllegalArgumentException("value must not be null");
            }
            return CompletableFuture.runAsync(() -> {
                long now = clock.millis();
                Long expiresAt = ttl != null ? now + ttl.toMillis() : null;
                repository.putAddonData(namespace, normalizedOwner, normalizedKey, value, expiresAt, now);
            }, scheduler);
        }

        @Override
        public CompletableFuture<Boolean> delete(String owner, String key) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            String normalizedKey = AddonDataKeys.requireKey(key);
            return CompletableFuture.supplyAsync(
                    () -> repository.deleteAddonData(namespace, normalizedOwner, normalizedKey),
                    scheduler
            );
        }
    }
}
