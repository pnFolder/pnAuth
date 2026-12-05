package ru.privatenull.pnauth.service;

import ru.privatenull.pnauth.service.premium.PremiumSelfService;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import org.pnfolder.pnlibrary.api.events.bus.EventScope;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import org.pnfolder.pnlibrary.api.services.ServiceManager;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthClusterApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.api.ClusterMessenger;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.cluster.ClusterEvent;
import ru.privatenull.pnauth.cluster.DefaultClusterMessenger;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.event.ClusterMessageEvent;
import ru.privatenull.pnauth.event.VerificationResolvedEvent;
import ru.privatenull.pnauth.extension.AuthExtensionRegistry;
import ru.privatenull.pnauth.extension.AuthExtensionRegistration;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.security.authority.AddonDataAuthority;
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.security.authority.CredentialAuthority;
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.account.AccountService;
import ru.privatenull.pnauth.service.admission.AdmissionService;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Authenticator;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.service.core.OperationGuard;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.service.preference.DialogPreferenceService;
import ru.privatenull.pnauth.service.secondfactor.SecondFactorService;
import ru.privatenull.pnauth.service.session.SessionService;
import ru.privatenull.pnauth.storage.AddonDataKeys;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.VerificationService;
import java.time.Clock;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Supplier;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import ru.privatenull.pnauth.api.AccessBlocks;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.security.SharedLimits;
import ru.privatenull.pnauth.storage.AccountDirectory;
import ru.privatenull.pnauth.storage.AddonStore;
import ru.privatenull.pnauth.storage.AuthRecord;

/**
 * Реализация {@link AuthApi}: собирает части сервиса и передаёт им вызовы.
 *
 * Части: {@link SessionService} (подключение и вход), {@link AccountService} (аккаунты и команды администратора),
 * {@link SecondFactorService} (TOTP), {@link AdmissionService} (допуск на сервер), {@link DialogPreferenceService} (диалоги).
 */
public class AuthService implements AuthApi, PremiumSelfService {
    private final AuthState state;
    @Override
    public AuthState premiumState() { return state; }
    private final Authenticator authenticator;
    private final OperationGuard guard;
    private final SessionService sessions;
    private final AccountService accounts;
    private final SecondFactorService secondFactor;
    private final AdmissionService admission;
    private final DialogPreferenceService preferences;
    private final DefaultClusterMessenger messenger;
    private final DefaultVerificationService verification;
    private final AuthExtensionRegistration verificationHook;
    private final EventSubscription verificationResolvedSub;
    private final EventSubscription verificationClusterSub;

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            Clock clock,
            EventScope events,
            AuthExtensionRegistry extensions,
            Executor background
    ) {
        this.state = new AuthState(repository, settings, totp, files, clock, events, extensions, background);
        this.authenticator = new Authenticator(state);
        this.guard = new OperationGuard(state, authenticator);
        this.sessions = new SessionService(state, guard, authenticator);
        this.accounts = new AccountService(state, guard, authenticator);
        this.secondFactor = new SecondFactorService(state, guard, authenticator);
        this.admission = new AdmissionService(state);
        this.preferences = new DialogPreferenceService(state);
        this.messenger = new DefaultClusterMessenger((channel, targetNode, attributes) ->
                publishClusterEvent(channel, targetNode, null, attributes));
        this.verification = new DefaultVerificationService(
                addonStorage(DefaultVerificationService.BINDINGS_NAMESPACE),
                addonStorage(DefaultVerificationService.LINK_CODES_NAMESPACE),
                addonStorage(DefaultVerificationService.REQUEST_STATE_NAMESPACE),
                events,
                new DefaultVerificationService.ClusterBridge() {
                    @Override
                    public void sendToHub(String channel, UUID playerId, Map<String, String> payload) {
                        publishClusterEvent(channel, AuthClusterApi.HUB_TARGET, playerId, payload);
                    }

                    @Override
                    public void sendToNode(String targetNode, String channel, UUID playerId, Map<String, String> payload) {
                        publishClusterEvent(channel, targetNode, playerId, payload);
                    }
                },
                false,
                clock,
                background instanceof ScheduledExecutorService scheduled ? scheduled : null
        );
        this.verification.trustedPlaces(state.protection::trusted);
        this.verificationHook = extensions.register("pnauth:verification", -100, verification::evaluateOperation);
        this.verificationResolvedSub = events.subscribe(VerificationResolvedEvent.class, event ->
                verification.onChallengeResolved(event.context(), event.approved(), event.reason())
        );
        this.verificationClusterSub = events.subscribe(ClusterMessageEvent.class, event ->
                verification.handleClusterEvent(event.sourceNode(), event.channel(), event.playerId(), event.payload())
        );
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            EventScope events,
            AuthExtensionRegistry extensions,
            Executor background
    ) {
        this(repository, settings, totp, files, Clock.systemUTC(), events, extensions, background);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            EventScope events,
            AuthExtensionRegistry extensions
    ) {
        this(repository, settings, totp, files, Clock.systemUTC(), events, extensions, null);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            EventScope events,
            Executor background
    ) {
        this(repository, settings, totp, files, Clock.systemUTC(), events, new DefaultAuthExtensionRegistry(), background);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            EventScope events) {
        this(repository, settings, totp, files, Clock.systemUTC(), events, new DefaultAuthExtensionRegistry(), null);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            EventScope events
    ) {
        this(repository, settings, totp, PnAuthYamlConfig.plain(), Clock.systemUTC(), events, new DefaultAuthExtensionRegistry(), null);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            EventScope events
    ) {
        this(repository, settings, new TotpService(repository, Credentials.randomKey()),
            PnAuthYamlConfig.plain(), Clock.systemUTC(), events, new DefaultAuthExtensionRegistry(), null);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            Clock clock,
            EventScope events
    ) {
        this(repository, settings, new TotpService(repository, Credentials.randomKey()),
            PnAuthYamlConfig.plain(), clock, events, new DefaultAuthExtensionRegistry(), null);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            Clock clock,
            EventScope events
    ) {
        this(repository, settings, totp, files, clock, events, new DefaultAuthExtensionRegistry(), null);
    }

    public AuthService(
            AuthRepository repository,
            SecurityFile settings,
            TotpService totp,
            PnAuthYamlConfig files,
            Clock clock,
            EventScope events,
            AuthExtensionRegistry extensions
    ) {
        this(repository, settings, totp, files, clock, events, extensions, null);
    }

    // Подключение и вход

    @Override
    public CompletableFuture<AuthStatus> onJoin(UUID uniqueId, String username) {
        return sessions.onJoin(uniqueId, username, null);
    }

    @Override
    public CompletableFuture<AuthStatus> onJoin(UUID uniqueId, String username, String ip) {
        return sessions.onJoin(uniqueId, username, ip);
    }

    @Override
    public void onQuit(UUID uniqueId) {
        sessions.onQuit(uniqueId);
    }

    /** Заморозка и запомненные места аккаунтов. */
    public AccountProtection protection() {
        return state.protection;
    }

    @Override
    public CompletableFuture<AuthResult> login(UUID uniqueId, String password) {
        return sessions.login(uniqueId, password);
    }

    @Override
    public CompletableFuture<AuthResult> logout(UUID uniqueId) {
        return sessions.logout(uniqueId);
    }

    @Override
    public AuthStatus status(UUID uniqueId) {
        return sessions.status(uniqueId);
    }

    @Override
    public Optional<AuthUser> user(UUID uniqueId) {
        return sessions.user(uniqueId);
    }

    @Override
    public boolean isAuthenticated(UUID uniqueId) {
        return sessions.isAuthenticated(uniqueId);
    }

    // Аккаунты

    @Override
    public CompletableFuture<AuthResult> register(UUID uniqueId, String username, String password, String confirmation) {
        return accounts.register(uniqueId, username, password, confirmation);
    }

    @Override
    public CompletableFuture<AuthResult> changePassword(UUID uniqueId, String oldPassword, String newPassword) {
        return accounts.changePassword(uniqueId, oldPassword, newPassword);
    }

    @Override
    public CompletableFuture<AuthResult> unregister(UUID uniqueId, String password) {
        return accounts.unregister(uniqueId, password);
    }

    @Override
    public CompletableFuture<Boolean> isPremium(String username) {
        return accounts.isPremium(username);
    }

    @Override
    public CompletableFuture<AuthResult> togglePremium(UUID uniqueId) {
        return accounts.togglePremium(uniqueId);
    }

    // Команды администратора

    @Override
    public CompletableFuture<AuthResult> unregister(String username) {
        return accounts.unregister(username);
    }

    @Override
    public CompletableFuture<AuthResult> adminChangePassword(String username, String newPassword) {
        return accounts.adminChangePassword(username, newPassword);
    }

    @Override
    public CompletableFuture<AuthResult> importBcryptPassword(String username, String bcryptHash) {
        return accounts.importBcryptPassword(username, bcryptHash);
    }
    @Override
    public CompletableFuture<AuthResult> forceRegister(String username, String password) {
        return accounts.forceRegister(username, password);
    }

    @Override
    public CompletableFuture<AuthResult> forceLogin(String username) {
        return accounts.forceLogin(username);
    }

    @Override
    public CompletableFuture<AuthResult> togglePremium(String username) {
        return accounts.togglePremium(username);
    }

    @Override
    public CompletableFuture<AccessBlocks> blocks(String nameOrIp) {
        return admission.blocks(nameOrIp, false);
    }

    @Override
    public CompletableFuture<AccessBlocks> unlock(String nameOrIp) {
        return admission.blocks(nameOrIp, true);
    }

    // TOTP

    @Override
    public CompletableFuture<TotpSetup> beginTotpSetup(UUID uniqueId, String password, String issuer) {
        return secondFactor.beginTotpSetup(uniqueId, password, issuer);
    }

    @Override
    public CompletableFuture<AuthResult> confirmTotpSetup(UUID uniqueId, String code) {
        return secondFactor.confirmTotpSetup(uniqueId, code);
    }

    @Override
    public CompletableFuture<AuthResult> verifyTotp(UUID uniqueId, String code) {
        return secondFactor.verifyTotp(uniqueId, code);
    }

    @Override
    public CompletableFuture<AuthResult> disableTotp(UUID uniqueId, String password, String code) {
        return secondFactor.disableTotp(uniqueId, password, code);
    }

    // Допуск и диалоги

    @Override
    public CompletableFuture<AdmissionDecision> checkAdmission(String username, String ip, int onlineAccountsFromIp) {
        return admission.checkAdmission(username, ip, onlineAccountsFromIp);
    }

    @Override
    public DialogPreference dialogPreference(UUID uniqueId) {
        return preferences.dialogPreference(uniqueId);
    }

    @Override
    public CompletableFuture<AuthResult> setDialogPreference(UUID uniqueId, DialogPreference preference) {
        return preferences.setDialogPreference(uniqueId, preference);
    }

    @Override
    public boolean shouldUseDialog(UUID uniqueId, int clientProtocol, boolean platformSupportsDialogs) {
        return preferences.shouldUseDialog(uniqueId, clientProtocol, platformSupportsDialogs);
    }

    @Override
    public boolean shouldUseCommandFallback(UUID uniqueId, int clientProtocol, boolean platformSupportsDialogs) {
        return preferences.shouldUseCommandFallback(uniqueId, clientProtocol, platformSupportsDialogs);
    }

    // Окружение

    @Override
    public EventScope events() {
        return state.events;
    }

    @Override
    public AuthExtensionRegistry extensions() {
        return state.extensions;
    }

    @Override
    public PlayerDisplay display() {
        return state.display;
    }

    @Override
    public AuthEnvironment platform() {
        return state.platform;
    }

    @Override
    public ServiceManager services() {
        return state.services();
    }

    /** Ставит вывод для игроков от адаптера сервера. */
    public void installDisplay(PlayerDisplay display) {
        state.setDisplay(display);
    }

    /** Ставит окружение активного адаптера сервера. */
    /** Подключает источник признаков клиента для проверки при входе без пароля. */
    public void installClientInfo(Function<UUID, Map<String, String>> source) {
        state.clientInfo = source;
    }

    public void installPlatform(AuthEnvironment platform) {
        state.platform = platform;
    }

    /** {@code false}: лицензию никто не проверяет, поэтому лицензионный аккаунт тоже входит по паролю. */
    public void premiumVerifiable(boolean value) {
        state.premiumVerifiable = value;
    }

    /** Пароли проверяет внешний источник (Hub), а не своя база. */
    public void installCredentialAuthority(CredentialAuthority authority) {
        state.credentialAuthority = authority;
        state.protection.onFreeze(authority::forgetSession);
    }

    /** TOTP проверяет внешний источник. */
    public void installSecondFactorAuthority(SecondFactorAuthority authority) {
        state.secondFactorAuthority = authority;
    }

    /** Аккаунтами и допуском управляет внешний источник. */
    public void installCentralAccountAuthority(CentralAccountAuthority authority) {
        state.centralAccountAuthority = authority;
    }

    /** Хранилищем данных аддонов управляет внешний источник (Hub). */
    public void installAddonDataAuthority(AddonDataAuthority authority) {
        state.addonDataAuthority = authority;
        state.limits.use(authority);
        state.sharedStore = sharedData();
        state.protection.use(authority);
    }

    /** Аккаунты всей сети: для команд администратора и уведомлений. */
    public AccountDirectory directory() {
        var central = state.centralAccountAuthority;
        if (central == null) {
            return state.repository;
        }
        var shared = sharedData();
        return new AccountDirectory() {
            private List<AuthRecord> ask(String by, String value) {
                return central.accounts(by, value).toCompletableFuture()
                    .orTimeout(5, TimeUnit.SECONDS).join();
            }

            @Override
            public Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
                return ask("uuid", uniqueId.toString()).stream().findFirst();
            }

            @Override
            public Optional<AuthRecord> findByUsername(String username) {
                return ask("name", username).stream().findFirst();
            }

            @Override
            public List<AuthRecord> findByIp(String ip) {
                return ask("ip", ip);
            }

            @Override
            public Optional<String> findAddonData(String namespace, String owner, String key, long now) {
                return shared.findAddonData(namespace, owner, key, now);
            }

            @Override
            public void putAddonData(String namespace, String owner, String key, String value, Long expiresAt,
                                     long now) {
                shared.putAddonData(namespace, owner, key, value, expiresAt, now);
            }

            @Override
            public boolean deleteAddonData(String namespace, String owner, String key) {
                return shared.deleteAddonData(namespace, owner, key);
            }
        };
    }

    /** Записи, которые должны видеть все прокси и боты. В режиме HUB вызовы ждут ответа: не из игрового потока. */
    public AddonStore sharedData() {
        var hub = state.addonDataAuthority;
        if (hub == null) {
            return state.repository;
        }
        return new AddonStore() {
            @Override
            public Optional<String> findAddonData(String namespace, String owner, String key, long now) {
                return hub.get(namespace, owner, key).toCompletableFuture()
                    .orTimeout(3, TimeUnit.SECONDS).join();
            }

            @Override
            public void putAddonData(String namespace, String owner, String key, String value, Long expiresAt,
                                     long now) {
                hub.put(namespace, owner, key, value,
                        expiresAt == null ? null : Duration.ofMillis(Math.max(1, expiresAt - now)))
                    .toCompletableFuture().orTimeout(3, TimeUnit.SECONDS).join();
            }

            @Override
            public boolean deleteAddonData(String namespace, String owner, String key) {
                return hub.delete(namespace, owner, key).toCompletableFuture()
                    .orTimeout(3, TimeUnit.SECONDS).join();
            }
        };
    }

    /** Блокировки, общие для всех прокси. */
    public SharedLimits limits() {
        return state.limits;
    }

    /** Подключает публикацию пользовательских событий между узлами кластера. */
    public void installClusterPublisher(AuthState.ClusterEventPublisher publisher) {
        state.clusterPublisher = publisher;
    }

    /** Устанавливает загруженный пакет локализованных сообщений. */
    public void installMessages(AuthMessages messages) {
        if (messages != null) {
            state.messages = messages;
        }
    }

    @Override
    public AuthMessages messages() {
        return state.messages;
    }

    /** Включает делегирование 2FA-провайдеров центральному Hub (для ClusterMode.HUB). */
    public void enableHubVerificationDelegation() {
        verification.setDelegateToHub(true);
    }

    @Override
    public VerificationService verification() {
        return verification;
    }

    @Override
    public ClusterMessenger messaging() {
        return messenger;
    }

    /** Передаёт входящее бинарное событие кластера слушателям {@link ClusterMessenger}. */
    public void dispatchBinaryClusterEvent(ClusterEvent event) {
        messenger.dispatch(event);
    }

    @Override
    public AddonStorage addonStorage(String namespace) {
        return new NamespaceAddonStorage(AddonDataKeys.requireNamespace(namespace));
    }

    @Override
    public void publishClusterEvent(String channel, String targetNode, UUID playerId, Map<String, String> payload) {
        String normalizedChannel = AddonDataKeys.requireBounded(
                channel,
                "channel",
                AddonDataKeys.MAX_NAMESPACE_LENGTH,
                false
        );
        String normalizedTarget = (targetNode != null && !targetNode.isBlank())
                ? AddonDataKeys.requireBounded(targetNode, "targetNode", AddonDataKeys.MAX_NAMESPACE_LENGTH, false)
                : null;
        Map<String, String> normalizedPayload = copyClusterPayload(payload);
        AuthState.ClusterEventPublisher publisher = state.clusterPublisher;
        if (publisher != null) {
            publisher.publish(normalizedChannel, normalizedTarget, playerId, normalizedPayload);
        }
    }

    // Кластер и обслуживание

    /** Сбрасывает локальную сессию по событию другого узла. */
    public void invalidateClusterSession(UUID uniqueId) {
        state.invalidateClusterSession(uniqueId);
    }

    /** Отзывает вход по событию другого узла; игрок остаётся на сервере. */
    public void revokeClusterSession(UUID uniqueId) {
        state.revokeClusterSession(uniqueId);
    }

    /** Чистит просроченные блокировки, баны и незавершённые настройки TOTP. */
    public void maintenance() {
        state.maintenance();
    }

    public CompletableFuture<Integer> migrationWork(Supplier<Integer> work) {
        return state.workers.submit(work);
    }

    /** Счётчики для диагностики библиотеки; данных аккаунтов и паролей здесь нет. */
    public Map<String, Object> diagnosticSnapshot() {
        Map<String, Integer> sessionsByStatus = new LinkedHashMap<>();
        for (Session session : state.sessions.values()) {
            sessionsByStatus.merge(session.status().name(), 1, Integer::sum);
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("closed", state.closed.get());
        snapshot.put("sessions", state.sessions.size());
        snapshot.put("joining", state.joining.size());
        snapshot.put("sessionsByStatus", sessionsByStatus);
        snapshot.put("pendingVerifications", state.activeChallenges.size());
        snapshot.put("pendingTotpSetups", state.pendingTotpSetups.size());
        return snapshot;
    }

    @Override
    public void close() {
        verificationHook.close();
        verificationResolvedSub.close();
        verificationClusterSub.close();
        verification.close();
        messenger.clear();
        state.close();
    }

    private static Map<String, String> copyClusterPayload(Map<String, String> payload) {
        if (payload == null || payload.isEmpty()) {
            return Map.of();
        }
        Map<String, String> copy = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : payload.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || value == null) {
                throw new IllegalArgumentException("Cluster payload keys and values must not be null");
            }
            copy.put(key, value);
        }
        ClusterEvent.rejectSensitiveAttributes(copy);
        return Collections.unmodifiableMap(copy);
    }

    private final class NamespaceAddonStorage implements AddonStorage {
        private final String namespace;

        private NamespaceAddonStorage(String namespace) {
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
            AddonDataAuthority authority = state.addonDataAuthority;
            if (authority != null) {
                return authority.get(namespace, normalizedOwner, normalizedKey).toCompletableFuture();
            }
            return state.workers.submit(() ->
                    state.repository.findAddonData(namespace, normalizedOwner, normalizedKey, state.clock.millis())
            );
        }

        @Override
        public CompletableFuture<Map<String, String>> entries(String owner) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            AddonDataAuthority authority = state.addonDataAuthority;
            if (authority != null) {
                return authority.entries(namespace, normalizedOwner).toCompletableFuture();
            }
            return state.workers.submit(() ->
                    state.repository.findAddonEntries(namespace, normalizedOwner, state.clock.millis())
            );
        }

        @Override
        public CompletableFuture<Void> put(String owner, String key, String value, Duration ttl) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            String normalizedKey = AddonDataKeys.requireKey(key);
            if (value == null) {
                throw new IllegalArgumentException("value must not be null");
            }
            AddonDataAuthority authority = state.addonDataAuthority;
            if (authority != null) {
                return authority.put(namespace, normalizedOwner, normalizedKey, value, ttl).toCompletableFuture();
            }
            return state.workers.submit(() -> {
                long now = state.clock.millis();
                Long expiresAt = ttl != null ? now + ttl.toMillis() : null;
                state.repository.putAddonData(namespace, normalizedOwner, normalizedKey, value, expiresAt, now);
                return null;
            });
        }

        @Override
        public CompletableFuture<Boolean> delete(String owner, String key) {
            String normalizedOwner = AddonDataKeys.requireOwner(owner);
            String normalizedKey = AddonDataKeys.requireKey(key);
            AddonDataAuthority authority = state.addonDataAuthority;
            if (authority != null) {
                return authority.delete(namespace, normalizedOwner, normalizedKey).toCompletableFuture();
            }
            return state.workers.submit(() ->
                    state.repository.deleteAddonData(namespace, normalizedOwner, normalizedKey)
            );
        }
    }
}
