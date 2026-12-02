package ru.privatenull.pnauth.verification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.event.PreVerificationBindEvent;
import ru.privatenull.pnauth.event.VerificationBoundEvent;
import ru.privatenull.pnauth.event.VerificationCompletedEvent;
import ru.privatenull.pnauth.event.VerificationStartedEvent;
import ru.privatenull.pnauth.event.VerificationUnboundEvent;
import ru.privatenull.pnauth.extension.AuthChallenge;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Shared {@link VerificationService} engine powering both proxy nodes and {@code pnAuth Hub}.
 */
public final class DefaultVerificationService implements VerificationService, AutoCloseable {
    public static final String BINDINGS_NAMESPACE = "pnauth-v-bind";
    public static final String LINK_CODES_NAMESPACE = "pnauth-v-code";
    public static final String REQUEST_STATE_NAMESPACE = "pnauth-v-state";

    private static final String CHANNEL_START = "pnauth:v:start";
    private static final String CHANNEL_FINISH = "pnauth:v:finish";
    private static final String CHANNEL_END = "pnauth:v:end";
    private static final String CHANNEL_CODE = "pnauth:v:code";

    private static final String LINK_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int LINK_CODE_LENGTH = 6;
    private static final Duration DECISION_RETENTION = Duration.ofMinutes(3);

    private final AddonStorage bindingsStorage;
    private final AddonStorage linkCodesStorage;
    private final AddonStorage decisionStorage;
    private final EventScope events;
    private final ClusterBridge bridge;
    private final Clock clock;
    private final ScheduledExecutorService scheduler;
    private final ObjectMapper json = new ObjectMapper();
    private final SecureRandom random = new SecureRandom();

    private final ConcurrentHashMap<String, VerificationProvider> providers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ManagedRequest> requestsById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ManagedRequest> requestsByPlayer = new ConcurrentHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean();

    private volatile Set<AuthOperation> verifiedOperations = Set.of(AuthOperation.LOGIN);
    private volatile boolean delegateToHub;

    public DefaultVerificationService(
            AddonStorage bindingsStorage,
            AddonStorage linkCodesStorage,
            AddonStorage decisionStorage,
            EventScope events,
            ClusterBridge bridge,
            boolean delegateToHub,
            Clock clock,
            ScheduledExecutorService scheduler
    ) {
        this.bindingsStorage = Objects.requireNonNull(bindingsStorage, "bindingsStorage");
        this.linkCodesStorage = Objects.requireNonNull(linkCodesStorage, "linkCodesStorage");
        this.decisionStorage = Objects.requireNonNull(decisionStorage, "decisionStorage");
        this.events = events;
        this.bridge = bridge != null ? bridge : ClusterBridge.NOOP;
        this.delegateToHub = delegateToHub;
        this.clock = clock != null ? clock : Clock.systemUTC();
        this.scheduler = scheduler;
    }

    public void setDelegateToHub(boolean delegateToHub) {
        this.delegateToHub = delegateToHub;
    }

    @Override
    public void registerProvider(VerificationProvider provider) {
        Objects.requireNonNull(provider, "provider");
        String id = normalizeId(provider.id());
        providers.put(id, provider);
    }

    @Override
    public boolean unregisterProvider(String providerId) {
        if (providerId == null || providerId.isBlank()) {
            return false;
        }
        return providers.remove(normalizeId(providerId)) != null;
    }

    @Override
    public Optional<VerificationProvider> provider(String providerId) {
        if (providerId == null || providerId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(providers.get(normalizeId(providerId)));
    }

    @Override
    public Collection<VerificationProvider> providers() {
        return Collections.unmodifiableCollection(providers.values());
    }

    @Override
    public void setVerifiedOperations(Set<AuthOperation> operations) {
        if (operations == null || operations.isEmpty()) {
            this.verifiedOperations = Set.of();
        } else {
            this.verifiedOperations = Collections.unmodifiableSet(EnumSet.copyOf(operations));
        }
    }

    @Override
    public Set<AuthOperation> verifiedOperations() {
        return verifiedOperations;
    }

    @Override
    public CompletableFuture<Optional<VerificationBinding>> binding(UUID uniqueId) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        return bindingsStorage.get(uniqueId, "active").thenApply(opt -> opt.map(raw -> readBinding(uniqueId, raw)));
    }

    @Override
    public CompletableFuture<VerificationBinding> bind(
            UUID uniqueId,
            String providerId,
            String target,
            Map<String, String> metadata
    ) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        String normalizedProvider = normalizeId(providerId);
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("target must not be blank");
        }
        Map<String, String> cleanMeta = metadata != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(metadata))
                : Map.of();

        return binding(uniqueId).thenCompose(previousOpt -> {
            VerificationBinding previous = previousOpt.orElse(null);
            if (events != null) {
                PreVerificationBindEvent pre = new PreVerificationBindEvent(
                        uniqueId, normalizedProvider, target, cleanMeta, previous
                );
                events.callEvent(pre);
                if (pre.cancelled()) {
                    String reason = pre.cancellationReason();
                    return CompletableFuture.failedFuture(new IllegalStateException(
                            (reason != null && !reason.isBlank()) ? reason : "Verification bind cancelled"
                    ));
                }
            }
            VerificationBinding created = new VerificationBinding(
                    uniqueId, normalizedProvider, target, cleanMeta, Instant.ofEpochMilli(clock.millis())
            );
            return bindingsStorage.put(uniqueId, "active", writeBinding(created))
                    .thenApply(ignored -> {
                        if (events != null) {
                            events.callEvent(new VerificationBoundEvent(created, previous));
                        }
                        return created;
                    });
        });
    }

    @Override
    public CompletableFuture<Boolean> unbind(UUID uniqueId) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        return binding(uniqueId).thenCompose(previousOpt -> {
            if (previousOpt.isEmpty()) {
                return CompletableFuture.completedFuture(false);
            }
            return bindingsStorage.delete(uniqueId, "active").thenApply(deleted -> {
                if (deleted && events != null) {
                    events.callEvent(new VerificationUnboundEvent(previousOpt.get()));
                }
                return deleted;
            });
        });
    }

    @Override
    public CompletableFuture<VerificationLinkCode> issueLinkCode(UUID uniqueId, String providerId, Duration ttl) {
        Objects.requireNonNull(uniqueId, "uniqueId");
        String normalizedProvider = normalizeId(providerId);
        Duration effectiveTtl = (ttl == null || ttl.isNegative() || ttl.isZero())
                ? Duration.ofMinutes(5)
                : ttl;
        String code = generateCode();
        Instant expiresAt = Instant.ofEpochMilli(clock.millis()).plus(effectiveTtl);
        VerificationLinkCode link = new VerificationLinkCode(code, uniqueId, normalizedProvider, expiresAt);
        return linkCodesStorage.put(code, writeLinkCode(link), effectiveTtl).thenApply(ignored -> link);
    }

    @Override
    public CompletableFuture<Optional<VerificationLinkCode>> consumeLinkCode(String code) {
        if (code == null || code.isBlank()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        return linkCodesStorage.get(normalized).thenCompose(opt -> {
            if (opt.isEmpty()) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            VerificationLinkCode link = readLinkCode(opt.get());
            return linkCodesStorage.delete(normalized).thenApply(deleted -> {
                if (!deleted || link.expiresAt().toEpochMilli() <= clock.millis()) {
                    return Optional.empty();
                }
                return Optional.of(link);
            });
        });
    }

    @Override
    public Optional<VerificationRequest> findRequest(UUID requestId) {
        if (requestId == null) {
            return Optional.empty();
        }
        ManagedRequest request = requestsById.get(requestId);
        return (request != null && request.isPending()) ? Optional.of(request) : Optional.empty();
    }

    @Override
    public Optional<VerificationRequest> findPlayerRequest(UUID uniqueId) {
        if (uniqueId == null) {
            return Optional.empty();
        }
        ManagedRequest request = requestsByPlayer.get(uniqueId);
        return (request != null && request.isPending()) ? Optional.of(request) : Optional.empty();
    }

    @Override
    public boolean submitCode(UUID uniqueId, String code) {
        if (uniqueId == null || code == null || code.isBlank()) {
            return false;
        }
        ManagedRequest request = requestsByPlayer.get(uniqueId);
        if (request == null || !request.isPending()) {
            return false;
        }
        if (request.remoteOnHub) {
            bridge.sendToHub(CHANNEL_CODE, uniqueId, Map.of(
                    "requestId", request.requestId().toString(),
                    "code", code
            ));
            return true;
        }
        if (request.provider == null) {
            return false;
        }
        request.provider.onCodeInput(request, code);
        return true;
    }

    /** Policy hook entry point registered on proxy {@code AuthExtensionRegistry}. */
    public CompletionStage<AuthPolicyDecision> evaluateOperation(AuthOperationContext context) {
        UUID uniqueId = context.uniqueId();
        if (uniqueId == null || !isTargetPhase(context.operation(), context.phase())) {
            return CompletableFuture.completedFuture(AuthPolicyDecision.allow());
        }
        if (!verifiedOperations.contains(context.operation())) {
            return CompletableFuture.completedFuture(AuthPolicyDecision.allow());
        }
        if (providers.isEmpty() && !delegateToHub) {
            return CompletableFuture.completedFuture(AuthPolicyDecision.allow());
        }

        return binding(uniqueId).thenApply(bindingOpt -> {
            if (bindingOpt.isEmpty()) {
                return AuthPolicyDecision.allow();
            }
            VerificationBinding binding = bindingOpt.get();
            VerificationProvider localProvider = providers.get(binding.providerId());
            if (localProvider == null && !delegateToHub) {
                return AuthPolicyDecision.deny("Verification provider unavailable: " + binding.providerId());
            }

            UUID requestId = UUID.randomUUID();
            Duration timeout = localProvider != null ? localProvider.defaultTimeout() : Duration.ofMinutes(2);
            String prompt = localProvider != null ? localProvider.waitingMessage(binding) : "";
            boolean remoteOnHub = (localProvider == null);

            return AuthPolicyDecision.challenge(prompt != null ? prompt : "", timeout, authChallenge ->
                    startProxyRequest(requestId, context, binding, localProvider, remoteOnHub, authChallenge)
            );
        });
    }

    /** Notification from {@code OperationGuard} / proxy event bus when an {@code AuthChallenge} resolves or cancels. */
    public void onChallengeResolved(AuthOperationContext context, boolean approved, String reason) {
        if (context.uniqueId() == null) {
            return;
        }
        ManagedRequest request = requestsByPlayer.get(context.uniqueId());
        if (request == null || request.operation() != context.operation()) {
            return;
        }
        VerificationEndReason endReason = mapReason(approved, reason);
        request.finish(endReason, false, reason);
    }

    /** Handles incoming verification control messages over {@code HubEventBroker} or {@code ClusterMessageEvent}. */
    public void handleClusterEvent(String sourceNode, String channel, UUID playerId, Map<String, String> payload) {
        if (channel == null || payload == null) {
            return;
        }
        switch (channel) {
            case CHANNEL_START -> handleHubStartRequest(sourceNode, playerId, payload);
            case CHANNEL_FINISH -> handleProxyFinishReply(payload);
            case CHANNEL_END -> handleHubEndNotification(payload);
            case CHANNEL_CODE -> handleHubCodeInput(payload);
            default -> {
            }
        }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        for (ManagedRequest request : requestsById.values()) {
            request.finish(VerificationEndReason.CANCELLED, false, "Service closed");
        }
        requestsById.clear();
        requestsByPlayer.clear();
    }

    private void startProxyRequest(
            UUID requestId,
            AuthOperationContext context,
            VerificationBinding binding,
            VerificationProvider localProvider,
            boolean remoteOnHub,
            AuthChallenge authChallenge
    ) {
        ManagedRequest request = new ManagedRequest(
                requestId,
                context.uniqueId(),
                context.username(),
                context.ip() != null ? context.ip() : "",
                context.operation(),
                binding,
                authChallenge.expiresAt(),
                localProvider,
                authChallenge,
                remoteOnHub,
                null
        );
        registerActiveRequest(request);
        if (events != null) {
            events.callEvent(new VerificationStartedEvent(
                    requestId,
                    request.uniqueId(),
                    request.username(),
                    binding,
                    request.operation(),
                    request.expiresAt()
            ));
        }

        if (remoteOnHub) {
            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("requestId", requestId.toString());
            payload.put("providerId", binding.providerId());
            payload.put("target", binding.target());
            payload.put("username", request.username());
            payload.put("ip", request.ip());
            payload.put("operation", request.operation().name());
            payload.put("expiresAt", Long.toString(request.expiresAt().toEpochMilli()));
            payload.put("boundAt", Long.toString(binding.boundAt().toEpochMilli()));
            payload.put("metaJson", writeStringMap(binding.metadata()));
            bridge.sendToHub(CHANNEL_START, request.uniqueId(), payload);
            scheduleHubStateFallbackPoll(request);
        } else {
            try {
                localProvider.verify(request);
            } catch (Throwable failure) {
                request.deny("Verification provider failed: " + failure.getMessage());
            }
        }
    }

    private void handleHubStartRequest(String sourceProxyNode, UUID playerId, Map<String, String> payload) {
        String rawRequestId = payload.get("requestId");
        String providerId = payload.get("providerId");
        String target = payload.get("target");
        if (rawRequestId == null || providerId == null || target == null || playerId == null) {
            return;
        }
        UUID requestId = UUID.fromString(rawRequestId);
        VerificationProvider provider = providers.get(normalizeId(providerId));
        if (provider == null) {
            String message = "Verification provider is not registered on Hub: " + providerId;
            recordHubDecision(requestId, false, message);
            bridge.sendToNode(sourceProxyNode, CHANNEL_FINISH, playerId, Map.of(
                    "requestId", requestId.toString(),
                    "allow", "false",
                    "reason", message
            ));
            return;
        }

        Instant boundAt = Instant.ofEpochMilli(Long.parseLong(payload.getOrDefault("boundAt", Long.toString(clock.millis()))));
        Instant expiresAt = Instant.ofEpochMilli(Long.parseLong(payload.getOrDefault("expiresAt", Long.toString(clock.millis() + 120_000L))));
        Map<String, String> meta = readStringMap(payload.get("metaJson"));
        AuthOperation operation = AuthOperation.valueOf(payload.getOrDefault("operation", AuthOperation.LOGIN.name()));
        VerificationBinding binding = new VerificationBinding(playerId, normalizeId(providerId), target, meta, boundAt);

        ManagedRequest hubRequest = new ManagedRequest(
                requestId,
                playerId,
                payload.getOrDefault("username", ""),
                payload.getOrDefault("ip", ""),
                operation,
                binding,
                expiresAt,
                provider,
                null,
                false,
                sourceProxyNode
        );
        registerActiveRequest(hubRequest);
        scheduleHubTimeout(hubRequest);

        try {
            provider.verify(hubRequest);
        } catch (Throwable failure) {
            hubRequest.deny("Verification provider failed: " + failure.getMessage());
        }
    }

    private void handleProxyFinishReply(Map<String, String> payload) {
        String rawId = payload.get("requestId");
        if (rawId == null) {
            return;
        }
        ManagedRequest request = requestsById.get(UUID.fromString(rawId));
        if (request == null || !request.isPending()) {
            return;
        }
        if (Boolean.parseBoolean(payload.get("allow"))) {
            request.approve();
        } else {
            request.deny(payload.get("reason"));
        }
    }

    private void handleHubEndNotification(Map<String, String> payload) {
        String rawId = payload.get("requestId");
        if (rawId == null) {
            return;
        }
        ManagedRequest hubRequest = requestsById.get(UUID.fromString(rawId));
        if (hubRequest == null) {
            return;
        }
        VerificationEndReason reason;
        try {
            reason = VerificationEndReason.valueOf(payload.getOrDefault("reason", VerificationEndReason.CANCELLED.name()));
        } catch (IllegalArgumentException ignored) {
            reason = VerificationEndReason.CANCELLED;
        }
        hubRequest.finish(reason, false, null);
    }

    private void handleHubCodeInput(Map<String, String> payload) {
        String rawId = payload.get("requestId");
        String code = payload.get("code");
        if (rawId == null || code == null) {
            return;
        }
        ManagedRequest hubRequest = requestsById.get(UUID.fromString(rawId));
        if (hubRequest != null && hubRequest.isPending() && hubRequest.provider != null) {
            hubRequest.provider.onCodeInput(hubRequest, code);
        }
    }

    private void registerActiveRequest(ManagedRequest request) {
        ManagedRequest previous = requestsByPlayer.put(request.uniqueId(), request);
        if (previous != null && previous != request) {
            previous.finish(VerificationEndReason.CANCELLED, false, "Superseded");
        }
        requestsById.put(request.requestId(), request);
    }

    private void scheduleHubTimeout(ManagedRequest hubRequest) {
        long delay = Math.max(50L, hubRequest.expiresAt().toEpochMilli() - clock.millis());
        Runnable onTimeout = () -> hubRequest.finish(VerificationEndReason.TIMEOUT, false, "Verification timed out");
        if (scheduler != null) {
            hubRequest.auxTask = scheduler.schedule(onTimeout, delay, TimeUnit.MILLISECONDS);
        } else {
            CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS).execute(onTimeout);
        }
    }

    private void scheduleHubStateFallbackPoll(ManagedRequest proxyRequest) {
        if (closed.get() || !proxyRequest.isPending()) {
            return;
        }
        if (scheduler != null) {
            proxyRequest.auxTask = scheduler.scheduleAtFixedRate(
                    () -> checkHubFallbackState(proxyRequest),
                    2, 2, TimeUnit.SECONDS
            );
        } else {
            scheduleDelayedFallback(proxyRequest);
        }
    }

    private void scheduleDelayedFallback(ManagedRequest proxyRequest) {
        if (closed.get() || !proxyRequest.isPending()) {
            return;
        }
        CompletableFuture.delayedExecutor(2, TimeUnit.SECONDS).execute(() -> {
            if (closed.get() || !proxyRequest.isPending()) {
                return;
            }
            checkHubFallbackState(proxyRequest);
            if (!closed.get() && proxyRequest.isPending()) {
                scheduleDelayedFallback(proxyRequest);
            }
        });
    }

    private void checkHubFallbackState(ManagedRequest proxyRequest) {
        if (closed.get() || !proxyRequest.isPending()) {
            proxyRequest.cancelAuxTask();
            return;
        }
        decisionStorage.get(proxyRequest.requestId().toString()).thenAccept(opt -> {
            if (opt.isEmpty() || !proxyRequest.isPending()) {
                return;
            }
            StoredDecision stored = readDecision(opt.get());
            if (stored.allow) {
                proxyRequest.approve();
            } else {
                proxyRequest.deny(stored.reason);
            }
        });
    }

    private void recordHubDecision(UUID requestId, boolean allow, String reason) {
        try {
            String value = json.writeValueAsString(new StoredDecision(allow, reason));
            decisionStorage.put(requestId.toString(), value, DECISION_RETENTION);
        } catch (JsonProcessingException ignored) {
        }
    }

    private static boolean isTargetPhase(AuthOperation operation, AuthPhase phase) {
        return operation == AuthOperation.LOGIN
                ? phase == AuthPhase.CREDENTIAL_VERIFIED
                : phase == AuthPhase.REQUEST;
    }

    private static VerificationEndReason mapReason(boolean approved, String reason) {
        if (approved) {
            return VerificationEndReason.APPROVED;
        }
        if ("Verification timed out".equals(reason)) {
            return VerificationEndReason.TIMEOUT;
        }
        if ("Cancelled".equals(reason)) {
            return VerificationEndReason.CANCELLED;
        }
        return VerificationEndReason.DENIED;
    }

    private static String normalizeId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("providerId must not be blank");
        }
        return id.trim().toLowerCase(Locale.ROOT);
    }

    private String generateCode() {
        StringBuilder sb = new StringBuilder(LINK_CODE_LENGTH);
        for (int i = 0; i < LINK_CODE_LENGTH; i++) {
            sb.append(LINK_ALPHABET.charAt(random.nextInt(LINK_ALPHABET.length())));
        }
        return sb.toString();
    }

    private String writeBinding(VerificationBinding binding) {
        try {
            return json.writeValueAsString(new StoredBinding(
                    binding.providerId(),
                    binding.target(),
                    binding.metadata(),
                    binding.boundAt().toEpochMilli()
            ));
        } catch (JsonProcessingException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private VerificationBinding readBinding(UUID uniqueId, String raw) {
        try {
            StoredBinding stored = json.readValue(raw, StoredBinding.class);
            return new VerificationBinding(
                    uniqueId,
                    stored.providerId,
                    stored.target,
                    stored.metadata,
                    Instant.ofEpochMilli(stored.boundAt)
            );
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private String writeLinkCode(VerificationLinkCode code) {
        try {
            return json.writeValueAsString(new StoredLinkCode(
                    code.code(),
                    code.uniqueId().toString(),
                    code.providerId(),
                    code.expiresAt().toEpochMilli()
            ));
        } catch (JsonProcessingException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private VerificationLinkCode readLinkCode(String raw) {
        try {
            StoredLinkCode stored = json.readValue(raw, StoredLinkCode.class);
            return new VerificationLinkCode(
                    stored.code,
                    UUID.fromString(stored.uniqueId),
                    stored.providerId,
                    Instant.ofEpochMilli(stored.expiresAt)
            );
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private String writeStringMap(Map<String, String> map) {
        try {
            return json.writeValueAsString(map != null ? map : Map.of());
        } catch (JsonProcessingException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private Map<String, String> readStringMap(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        try {
            return json.readValue(raw, new TypeReference<Map<String, String>>() {});
        } catch (IOException ignored) {
            return Map.of();
        }
    }

    private StoredDecision readDecision(String raw) {
        try {
            return json.readValue(raw, StoredDecision.class);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public interface ClusterBridge {
        ClusterBridge NOOP = new ClusterBridge() {
            @Override
            public void sendToHub(String channel, UUID playerId, Map<String, String> payload) {
            }

            @Override
            public void sendToNode(String targetNode, String channel, UUID playerId, Map<String, String> payload) {
            }
        };

        void sendToHub(String channel, UUID playerId, Map<String, String> payload);

        void sendToNode(String targetNode, String channel, UUID playerId, Map<String, String> payload);
    }

    private final class ManagedRequest implements VerificationRequest {
        private final UUID requestId;
        private final UUID uniqueId;
        private final String username;
        private final String ip;
        private final AuthOperation operation;
        private final VerificationBinding binding;
        private final Instant expiresAt;
        private final VerificationProvider provider;
        private final AuthChallenge authChallenge;
        private final boolean remoteOnHub;
        private final String replyNode;
        private final ConcurrentHashMap<String, String> attributes = new ConcurrentHashMap<>();
        private final AtomicBoolean done = new AtomicBoolean();
        private volatile ScheduledFuture<?> auxTask;

        private ManagedRequest(
                UUID requestId,
                UUID uniqueId,
                String username,
                String ip,
                AuthOperation operation,
                VerificationBinding binding,
                Instant expiresAt,
                VerificationProvider provider,
                AuthChallenge authChallenge,
                boolean remoteOnHub,
                String replyNode
        ) {
            this.requestId = requestId;
            this.uniqueId = uniqueId;
            this.username = username;
            this.ip = ip;
            this.operation = operation;
            this.binding = binding;
            this.expiresAt = expiresAt;
            this.provider = provider;
            this.authChallenge = authChallenge;
            this.remoteOnHub = remoteOnHub;
            this.replyNode = replyNode;
        }

        @Override
        public UUID requestId() {
            return requestId;
        }

        @Override
        public UUID uniqueId() {
            return uniqueId;
        }

        @Override
        public String username() {
            return username;
        }

        @Override
        public String ip() {
            return ip;
        }

        @Override
        public AuthOperation operation() {
            return operation;
        }

        @Override
        public VerificationBinding binding() {
            return binding;
        }

        @Override
        public Instant expiresAt() {
            return expiresAt;
        }

        @Override
        public boolean isPending() {
            return !done.get()
                    && clock.millis() < expiresAt.toEpochMilli()
                    && (authChallenge == null || authChallenge.isPending());
        }

        @Override
        public void set(String key, String value) {
            Objects.requireNonNull(key, "key");
            if (value == null) {
                attributes.remove(key);
            } else {
                attributes.put(key, value);
            }
        }

        @Override
        public Optional<String> get(String key) {
            return key == null ? Optional.empty() : Optional.ofNullable(attributes.get(key));
        }

        @Override
        public Map<String, String> attributes() {
            return Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
        }

        @Override
        public boolean approve() {
            return finish(VerificationEndReason.APPROVED, true, null);
        }

        @Override
        public boolean deny(String reason) {
            return finish(VerificationEndReason.DENIED, true, reason);
        }

        private void cancelAuxTask() {
            ScheduledFuture<?> task = auxTask;
            if (task != null) {
                task.cancel(false);
            }
        }

        private boolean finish(VerificationEndReason reason, boolean fromProviderCall, String denyReason) {
            if (!done.compareAndSet(false, true)) {
                return false;
            }
            cancelAuxTask();
            requestsById.remove(requestId, this);
            requestsByPlayer.remove(uniqueId, this);

            if (authChallenge != null) {
                if (fromProviderCall) {
                    if (reason == VerificationEndReason.APPROVED) {
                        authChallenge.approve();
                    } else {
                        authChallenge.deny(denyReason);
                    }
                } else if (remoteOnHub && reason != VerificationEndReason.APPROVED) {
                    bridge.sendToHub(CHANNEL_END, uniqueId, Map.of(
                            "requestId", requestId.toString(),
                            "reason", reason.name()
                    ));
                }
            } else if (replyNode != null && fromProviderCall) {
                boolean allow = reason == VerificationEndReason.APPROVED;
                String msg = denyReason != null ? denyReason : "";
                recordHubDecision(requestId, allow, msg);
                bridge.sendToNode(replyNode, CHANNEL_FINISH, uniqueId, Map.of(
                        "requestId", requestId.toString(),
                        "allow", Boolean.toString(allow),
                        "reason", msg
                ));
            }

            if (provider != null) {
                try {
                    provider.onClose(this, reason);
                } catch (Throwable ignored) {
                }
            }
            if (events != null) {
                events.callEvent(new VerificationCompletedEvent(
                        requestId, uniqueId, binding.providerId(), operation, reason
                ));
            }
            return true;
        }
    }

    private static final class StoredBinding {
        public String providerId = "";
        public String target = "";
        public Map<String, String> metadata = Map.of();
        public long boundAt;

        public StoredBinding() {
        }

        private StoredBinding(String providerId, String target, Map<String, String> metadata, long boundAt) {
            this.providerId = providerId;
            this.target = target;
            this.metadata = metadata != null ? metadata : Map.of();
            this.boundAt = boundAt;
        }
    }

    private static final class StoredLinkCode {
        public String code = "";
        public String uniqueId = "";
        public String providerId = "";
        public long expiresAt;

        public StoredLinkCode() {
        }

        private StoredLinkCode(String code, String uniqueId, String providerId, long expiresAt) {
            this.code = code;
            this.uniqueId = uniqueId;
            this.providerId = providerId;
            this.expiresAt = expiresAt;
        }
    }

    private static final class StoredDecision {
        public boolean allow;
        public String reason;

        public StoredDecision() {
        }

        private StoredDecision(boolean allow, String reason) {
            this.allow = allow;
            this.reason = reason;
        }
    }
}
