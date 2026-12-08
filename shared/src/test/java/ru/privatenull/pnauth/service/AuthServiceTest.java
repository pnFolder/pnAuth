package ru.privatenull.pnauth.service;

import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.MainFile;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.security.TestSecurity;
import ru.privatenull.pnauth.config.files.SecurityFile;
import at.favre.lib.crypto.bcrypt.BCrypt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.command.AuthCommandRequest;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.display.handle.DisplayHandle;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.VerificationRequiredEvent;
import ru.privatenull.pnauth.event.VerificationResolvedEvent;
import ru.privatenull.pnauth.extension.AuthChallenge;
import ru.privatenull.pnauth.extension.AuthExtensionRegistration;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.io.TempDir;
import org.pnfolder.pnlibrary.api.plugin.PluginId;
import org.pnfolder.pnlibrary.core.events.EventDispatcher;
import ru.privatenull.pnauth.api.AccessBlocks;
import ru.privatenull.pnauth.security.authority.AddonDataAuthority;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.privatenull.pnauth.event.AuthEvents.authEvents;

class AuthServiceTest {
    private InMemoryRepository repository;
    private AuthService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryRepository();
        service = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            PnAuthYamlConfig.plain(),
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
    }

    @AfterEach
    void tearDown() {
        service.close();
    }

    @Test
    void diagnosticSnapshotContainsOnlyAggregateSessionState() {
        UUID id = UUID.randomUUID();
        service.onJoin(id, "PrivateAccount").join();
        service.register(id, "PrivateAccount", "private-password", "private-password").join();
        Map<String, Object> snapshot = service.diagnosticSnapshot();
        assertEquals(1, snapshot.get("sessions"));
        assertEquals(Map.of("AUTHENTICATED", 1), snapshot.get("sessionsByStatus"));
        for (String privateValue : List.of(id.toString(), "PrivateAccount", "private-password")) {
            assertFalse(snapshot.toString().contains(privateValue));
        }
        service.onQuit(id);
        assertEquals(0, service.diagnosticSnapshot().get("sessions"));
        service.close();
        assertEquals(true, service.diagnosticSnapshot().get("closed"));
    }

    @Test
    void failingDisplayCleanupStillStopsWorkersAndClosesRepository() {
        AtomicInteger repositoryCloses = new AtomicInteger();
        AuthRepository ownedRepository = new DelegatingRepository(repository) {
            @Override
            public void close() {
                repositoryCloses.incrementAndGet();
            }
        };
        AuthState state = new AuthState(
            ownedRepository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(ownedRepository, new byte[32]),
            PnAuthYamlConfig.plain(),
            Clock.systemUTC(),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        IllegalStateException failure = new IllegalStateException("display close failed");
        Class<DisplayHandle> handleType = DisplayHandle.class;
        DisplayHandle handle = (DisplayHandle) Proxy.newProxyInstance(
            handleType.getClassLoader(),
            new Class<?>[]{handleType},
            (proxy, method, args) -> {
                if ("close".equals(method.getName())) {
                    throw failure;
                }
                return null;
            }
        );
        state.activeChallenges.put("test", handle);

        assertSame(
            failure,
            assertThrows(IllegalStateException.class, state::close)
        );
        assertEquals(1, repositoryCloses.get());
        assertTrue(state.activeChallenges.isEmpty());
        assertTrue(state.workers.submit(() -> 42).isCompletedExceptionally());
        state.close();
        assertEquals(1, repositoryCloses.get());
    }

    @Test
    void policyApprovalCannotMoveRegistrationToAnotherConnection() {
        UUID id = UUID.randomUUID();
        service.onJoin(id, "PolicyUser").join();
        CompletableFuture<AuthPolicyDecision> decision = new CompletableFuture<>();
        AuthExtensionRegistration hook = service.extensions().register("delayed", 0, context -> decision);
        CompletableFuture<AuthResult> registration = service.register(id, "PolicyUser", "password123", "password123");
        service.onQuit(id);
        service.onJoin(id, "PolicyUser").join();
        decision.complete(AuthPolicyDecision.allow());
        assertEquals(AuthResult.NOT_JOINED, registration.join());
        assertFalse(repository.findByUniqueId(id).isPresent());
        assertEquals(AuthStatus.UNREGISTERED, service.status(id));
        hook.close();
    }

    @Test
    void delayedLoginCannotAuthenticateANewConnection() throws InterruptedException {
        UUID id = UUID.randomUUID();
        service.onJoin(id, "Reconnect").join();
        service.register(id, "Reconnect", "password123", "password123").join();
        service.close();
        AtomicBoolean block = new AtomicBoolean(false);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AuthRepository delayed = new DelegatingRepository(repository) {
            @Override
            public Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
                if (block.compareAndSet(true, false)) {
                    started.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting for release");
                        }
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    }
                }
                return super.findByUniqueId(uniqueId);
            }
        };
        service = new AuthService(delayed, TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000), authEvents());
        service.onJoin(id, "Reconnect").join();
        block.set(true);
        CompletableFuture<AuthResult> login = service.login(id, "password123");
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            service.onQuit(id);
            service.onJoin(id, "Reconnect").join();
        } finally {
            release.countDown();
        }
        assertThrows(RuntimeException.class, login::join);
        assertEquals(AuthStatus.UNAUTHENTICATED, service.status(id));
    }

    @Test
    void revokedSessionCannotBeRestoredByInFlightLogin() throws InterruptedException {
        UUID id = UUID.randomUUID();
        service.onJoin(id, "Revoked").join();
        service.register(id, "Revoked", "password123", "password123").join();
        service.logout(id).join();
        AtomicBoolean block = new AtomicBoolean(false);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        service.close();
        AuthRepository delayed = new DelegatingRepository(repository) {
            @Override
            public Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
                if (block.compareAndSet(true, false)) {
                    started.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting for release");
                        }
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    }
                }
                return super.findByUniqueId(uniqueId);
            }
        };
        service = new AuthService(delayed, TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000), authEvents());
        service.onJoin(id, "Revoked").join();
        block.set(true);
        CompletableFuture<AuthResult> login = service.login(id, "password123");
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            service.revokeClusterSession(id);
        } finally {
            release.countDown();
        }
        assertThrows(RuntimeException.class, login::join);
        assertFalse(service.isAuthenticated(id));
    }

    @Test
    void registersAndAuthenticatesUser() {
        UUID uniqueId = UUID.randomUUID();
        assertEquals(AuthStatus.NOT_LOADED, service.status(uniqueId));

        service.onJoin(uniqueId, "TestUser").join();
        assertEquals(AuthStatus.UNREGISTERED, service.status(uniqueId));

        AuthResult regResult = service.register(uniqueId, "TestUser", "password123", "password123").join();
        assertEquals(AuthResult.SUCCESS, regResult);
        assertEquals(AuthStatus.AUTHENTICATED, service.status(uniqueId));
        assertTrue(service.isAuthenticated(uniqueId));

        service.onQuit(uniqueId);
        assertEquals(AuthStatus.NOT_LOADED, service.status(uniqueId));
        assertFalse(service.isAuthenticated(uniqueId));

        service.onJoin(uniqueId, "TestUser").join();
        assertEquals(AuthStatus.UNAUTHENTICATED, service.status(uniqueId));

        AuthResult loginResult = service.login(uniqueId, "password123").join();
        assertEquals(AuthResult.SUCCESS, loginResult);
        assertEquals(AuthStatus.AUTHENTICATED, service.status(uniqueId));
    }

    @Test
    void repeatedPasswordKeepsTheSameVerificationRequest() {
        UUID id = UUID.randomUUID();
        service.onJoin(id, "Confirmed").join();
        service.register(id, "Confirmed", "password123", "password123").join();
        service.onQuit(id);
        service.onJoin(id, "Confirmed").join();
        AtomicInteger requests = new AtomicInteger();
        AuthExtensionRegistration hook = service.extensions().register("messenger", 0, context ->
            CompletableFuture.completedFuture(context.phase() == AuthPhase.CREDENTIAL_VERIFIED
                ? AuthPolicyDecision.challenge("", Duration.ofMinutes(1), challenge -> requests.incrementAndGet())
                : AuthPolicyDecision.allow()));
        assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(id, "password123").join());
        assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(id, "password123").join());
        assertEquals(1, requests.get());
        hook.close();
    }

    @Test
    void rejectsRegistrationMismatch() {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "TestUser").join();
        AuthResult result = service.register(uniqueId, "TestUser", "password123", "mismatch").join();
        assertEquals(AuthResult.PASSWORDS_DO_NOT_MATCH, result);
        assertEquals(AuthStatus.UNREGISTERED, service.status(uniqueId));
    }

    @Test
    void locksOutUserAfterMaxFailedAttempts() {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "LockoutUser").join();
        service.register(uniqueId, "LockoutUser", "correct", "correct").join();

        service.onQuit(uniqueId);
        service.onJoin(uniqueId, "LockoutUser").join();

        for (int i = 0; i < 2; i++) {
            assertEquals(AuthResult.INVALID_PASSWORD, service.login(uniqueId, "wrong").join());
        }

        assertEquals(AuthResult.LOCKED_OUT, service.login(uniqueId, "wrong").join());
        assertEquals(AuthResult.LOCKED_OUT, service.login(uniqueId, "correct").join());
    }

    @Test
    void frozenAccountCannotLogInEvenWithTheRightPassword(@TempDir Path dir) {
        try (var repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("f.db"), "", "");
             AuthService frozen = new AuthService(repository, SecurityFile.plain(),
                 new EventDispatcher((listener, event, error) -> {
                 }).scope(PluginId.of("pnauth-freeze-test")))) {
            UUID player = UUID.randomUUID();
            frozen.onJoin(player, "Frozen").join();
            frozen.register(player, "Frozen", "correct-horse-9", "correct-horse-9").join();
            frozen.logout(player).join();
            frozen.protection().freeze(player);
            assertEquals(AuthResult.LOCKED_OUT, frozen.login(player, "correct-horse-9").join());
        }
    }

    @Test
    void changesPasswordWhenAuthenticated() {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "User").join();
        service.register(uniqueId, "User", "oldPass", "oldPass").join();

        assertEquals(AuthResult.SUCCESS, service.changePassword(uniqueId, "oldPass", "newPass").join());

        assertEquals(AuthStatus.UNAUTHENTICATED, service.status(uniqueId));
        assertEquals(AuthResult.INVALID_PASSWORD, service.login(uniqueId, "oldPass").join());
        assertEquals(AuthResult.SUCCESS, service.login(uniqueId, "newPass").join());

        service.onQuit(uniqueId);
        service.onJoin(uniqueId, "User").join();

        assertEquals(AuthResult.INVALID_PASSWORD, service.login(uniqueId, "oldPass").join());
        assertEquals(AuthResult.SUCCESS, service.login(uniqueId, "newPass").join());
    }

    @Test
    @DisplayName("password change revokes trusted ip session")
    void passwordChangeRevokesTrustedIpSession() {
        try (AuthService restoreService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSessionSettings(),
            authEvents()
        )) {
            UUID uniqueId = UUID.randomUUID();
            assertEquals(AuthStatus.UNREGISTERED, restoreService.onJoin(uniqueId, "SecureUser", "127.0.0.1").join());
            assertEquals(AuthResult.SUCCESS, restoreService.register(uniqueId, "SecureUser", "oldPass", "oldPass").join());
            assertEquals(AuthResult.SUCCESS, restoreService.changePassword(uniqueId, "oldPass", "newPass").join());
            assertEquals(AuthStatus.UNAUTHENTICATED, restoreService.status(uniqueId));

            restoreService.onQuit(uniqueId);
            assertEquals(AuthStatus.UNAUTHENTICATED, restoreService.onJoin(uniqueId, "SecureUser", "127.0.0.1").join());
            assertEquals(AuthResult.SUCCESS, restoreService.login(uniqueId, "newPass").join());
        }
    }

    @Test
    void restoresSessionWithinConfiguredLifetime() {
        PnAuthYamlConfig restoreSettings = restoreSessionSettings();
        AuthService firstService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSettings,
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        UUID uniqueId = UUID.randomUUID();
        firstService.onJoin(uniqueId, "SessionUser", "203.0.113.10").join();
        assertEquals(AuthResult.SUCCESS, firstService.register(uniqueId, "SessionUser", "pass", "pass").join());

        firstService.onQuit(uniqueId);

        Clock clockPlus30s = Clock.fixed(Instant.ofEpochMilli(31_000), ZoneOffset.UTC);
        AuthService secondService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSettings,
            clockPlus30s,
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );

        secondService.onJoin(uniqueId, "SessionUser", "203.0.113.10").join();
        assertEquals(AuthStatus.AUTHENTICATED, secondService.status(uniqueId));
        assertTrue(secondService.isAuthenticated(uniqueId));
    }

    @Test
    void doesNotRestoreSessionWhenIpDiffers() {
        PnAuthYamlConfig restoreSettings = restoreSessionSettings();
        AuthService firstService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSettings,
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        UUID uniqueId = UUID.randomUUID();
        firstService.onJoin(uniqueId, "SessionUser", "203.0.113.10").join();
        assertEquals(AuthResult.SUCCESS, firstService.register(uniqueId, "SessionUser", "pass", "pass").join());

        firstService.onQuit(uniqueId);
        firstService.onJoin(uniqueId, "SessionUser", "203.0.113.11").join();

        assertEquals(AuthStatus.UNAUTHENTICATED, firstService.status(uniqueId));
        assertFalse(firstService.isAuthenticated(uniqueId));
    }

    @Test
    void restoresSessionAcrossMojangAndOfflineUuidForSameUsername() {
        PnAuthYamlConfig restoreSettings = restoreSessionSettings();
        AuthService firstService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSettings,
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        UUID offlineId = UUID.nameUUIDFromBytes("OfflinePlayer:SameUser".getBytes(StandardCharsets.UTF_8));
        UUID mojangId = UUID.randomUUID();

        firstService.onJoin(offlineId, "SameUser", "198.51.100.5").join();
        assertEquals(AuthResult.SUCCESS, firstService.register(offlineId, "SameUser", "secret123", "secret123").join());
        firstService.onQuit(offlineId);

        AuthStatus status = firstService.onJoin(mojangId, "SameUser", "198.51.100.5").join();
        assertEquals(AuthStatus.AUTHENTICATED, status);
        assertEquals(AuthStatus.AUTHENTICATED, firstService.status(mojangId));
        assertTrue(repository.findByUniqueId(mojangId).isPresent());
        assertFalse(repository.findByUniqueId(offlineId).isPresent());
    }

    @Test
    void enforcesSingleSessionPerAccountAcrossRejoins() {
        PnAuthYamlConfig restoreSettings = restoreSessionSettings();
        AuthService sessionService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSettings,
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        UUID uniqueId = UUID.randomUUID();
        sessionService.onJoin(uniqueId, "UserA", "1.1.1.1").join();
        sessionService.register(uniqueId, "UserA", "pass", "pass").join();

        sessionService.onJoin(uniqueId, "UserA", "1.1.1.1").join();
        assertEquals(AuthStatus.AUTHENTICATED, sessionService.status(uniqueId));
    }

    /** Служба с включёнными сессиями и аддоном, который отвечает на SessionDecisionEvent. */
    private AuthService serviceWithAddon(java.util.function.Consumer<ru.privatenull.pnauth.event.SessionDecisionEvent> addon) {
        var events = authEvents();
        events.subscribe(ru.privatenull.pnauth.event.SessionDecisionEvent.class, addon);
        return new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            new TotpService(repository, new byte[32]),
            restoreSessionSettings(),
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            events,
            new DefaultAuthExtensionRegistry()
        );
    }

    @Test
    void addonCanDenyTheIpSession() {
        AuthService denying = serviceWithAddon(event -> event.denySession());
        UUID uniqueId = UUID.randomUUID();
        denying.onJoin(uniqueId, "UserA", "1.1.1.1").join();
        denying.register(uniqueId, "UserA", "pass", "pass").join();

        denying.onJoin(uniqueId, "UserA", "1.1.1.1").join();
        assertEquals(AuthStatus.UNAUTHENTICATED, denying.status(uniqueId), "сессия запрещена: нужен пароль");
        denying.close();
    }

    @Test
    void addonCanLetAPlayerInWithoutPassword() {
        AuthService trusting = serviceWithAddon(event -> {
            if ("Bot".equals(event.username())) {
                event.bypass();
            }
        });
        UUID bot = UUID.randomUUID();
        trusting.onJoin(bot, "Bot", "9.9.9.9").join();
        trusting.register(bot, "Bot", "pass", "pass").join();
        trusting.onQuit(bot);

        trusting.onJoin(bot, "Bot", "203.0.113.50").join();
        assertEquals(AuthStatus.AUTHENTICATED, trusting.status(bot), "другой IP, но аддон впустил");

        UUID other = UUID.randomUUID();
        trusting.onJoin(other, "Other", "9.9.9.9").join();
        trusting.register(other, "Other", "pass", "pass").join();
        trusting.onQuit(other);
        trusting.onJoin(other, "Other", "203.0.113.50").join();
        assertEquals(AuthStatus.UNAUTHENTICATED, trusting.status(other), "остальным аддон не мешает");
        trusting.close();
    }

    @Test
    void bypassDoesNotOpenAFrozenAccount(@TempDir Path dir) {
        var events = authEvents();
        events.subscribe(ru.privatenull.pnauth.event.SessionDecisionEvent.class, event -> event.bypass());
        // Заморозка лежит в общем хранилище, а у тестовой InMemoryRepository его нет: нужна настоящая база.
        try (var db = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("b.db"), "", "");
             AuthService trusting = new AuthService(db, TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
                 new TotpService(db, new byte[32]), restoreSessionSettings(),
                 Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC), events, new DefaultAuthExtensionRegistry())) {
            UUID id = UUID.randomUUID();
            trusting.onJoin(id, "Frozen", "9.9.9.9").join();
            trusting.register(id, "Frozen", "pass", "pass").join();
            trusting.onQuit(id);

            trusting.onJoin(id, "Frozen", "203.0.113.50").join();
            assertEquals(AuthStatus.AUTHENTICATED, trusting.status(id), "без заморозки аддон впускает");
            trusting.onQuit(id);

            trusting.protection().freeze(id);
            trusting.onJoin(id, "Frozen", "203.0.113.50").join();
            assertEquals(AuthStatus.UNAUTHENTICATED, trusting.status(id), "замороженный аккаунт аддон не открывает");
        }
    }

    @Test
    void blocksRegistrationWhenIpLimitExceeded() {
        AuthService limitedService = new AuthService(
            repository,
            limited(),
            new TotpService(repository, new byte[32]),
            PnAuthYamlConfig.plain(),
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        for (int i = 0; i < 2; i++) {
            UUID uid = UUID.randomUUID();
            limitedService.onJoin(uid, "User" + i, "198.51.100.20").join();
            assertEquals(AuthResult.SUCCESS, limitedService.register(uid, "User" + i, "pass", "pass").join());
        }

        AdmissionDecision admission = limitedService.checkAdmission("UserBlocked", "198.51.100.20", 0).join();
        assertFalse(admission.allowed());
        assertEquals(AdmissionDecision.Reason.REGISTERED_IP_LIMIT, admission.reason());
        assertEquals(List.of("User0", "User1"), admission.accounts().stream().sorted().toList());

        AuthService hidden = new AuthService(
            repository,
            hiddenNames(limited()),
            new TotpService(repository, new byte[32]),
            PnAuthYamlConfig.plain(),
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        assertTrue(hidden.checkAdmission("UserBlocked", "198.51.100.20", 0).join().accounts().isEmpty());

        SecurityFile ignored = limited();
        ignored.ACCOUNTS_PER_IP.IGNORE_IPS = List.of("198.51.100.0/24");
        AuthService subnet = new AuthService(
            repository,
            ignored,
            new TotpService(repository, new byte[32]),
            PnAuthYamlConfig.plain(),
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        assertTrue(subnet.checkAdmission("UserBlocked", "198.51.100.20", 0).join().allowed());
    }

    /** Часы, которые тест двигает сам. */
    private static final class TestClock extends Clock {
        private long millis;

        TestClock(long millis) {
            this.millis = millis;
        }

        void advance(Duration duration) {
            millis += duration.toMillis();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public long millis() {
            return millis;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }
    }

    @Test
    void nicknameMustMatchPatternAndOriginalCase() {
        try (AuthService names = new AuthService(
            repository,
            checkedNames(TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000)),
            new TotpService(repository, new byte[32]),
            PnAuthYamlConfig.plain(),
            new TestClock(1_000),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        )) {
            assertEquals(AdmissionDecision.Reason.INVALID_NAME,
                names.checkAdmission("bad name!", "203.0.113.7", 0).join().reason());
            UUID steve = UUID.randomUUID();
            names.onJoin(steve, "Steve", "203.0.113.7").join();
            assertEquals(AuthResult.SUCCESS, names.register(steve, "Steve", "pass", "pass").join());
            names.onQuit(steve);
            AdmissionDecision lower = names.checkAdmission("steve", "203.0.113.7", 0).join();
            assertEquals(AdmissionDecision.Reason.WRONG_NAME_CASE, lower.reason());
            assertEquals(List.of("Steve"), lower.accounts());
            assertTrue(names.checkAdmission("Steve", "203.0.113.7", 0).join().allowed());
        }
        LoginMethodsFile.Session session = new LoginMethodsFile.Session();
        session.IGNORE_IPS = List.of("127.0.0.0/8");
        assertTrue(session.allowedFrom("203.0.113.7"));
        assertFalse(session.allowedFrom("127.0.0.2"));
        MainFile.Login login = new MainFile.Login();
        login.REGISTER_TIMEOUT = Duration.ofSeconds(90);
        assertEquals(Duration.ofSeconds(90), login.timeout(true));
    }

    @Test
    void rejoinDelayStopsQuickReconnectsAndAdminCanLiftBlocks() {
        TestClock clock = new TestClock(1_000);
        try (AuthService rejoin = new AuthService(
            repository,
            rejoinDelayed(TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000)),
            new TotpService(repository, new byte[32]),
            PnAuthYamlConfig.plain(),
            clock,
            authEvents(),
            new DefaultAuthExtensionRegistry()
        )) {
            // Вышел, не войдя: ник ждёт.
            UUID bot = UUID.randomUUID();
            rejoin.onJoin(bot, "Bot", "203.0.113.5").join();
            rejoin.onQuit(bot);
            AdmissionDecision waiting = rejoin.checkAdmission("bot", "203.0.113.9", 0).join();
            assertFalse(waiting.allowed());
            assertEquals(AdmissionDecision.Reason.REJOIN_DELAY, waiting.reason());
            assertEquals(5, waiting.waitSeconds());
            assertTrue(rejoin.checkAdmission("Other", "203.0.113.5", 0).join().allowed(), "only the nickname waits");
            clock.advance(Duration.ofSeconds(3));
            assertEquals(2, rejoin.checkAdmission("Bot", "203.0.113.5", 0).join().waitSeconds());
            assertEquals(2, rejoin.blocks("Bot").join().rejoinSeconds());
            assertEquals(2, rejoin.unlock("Bot").join().rejoinSeconds());
            assertTrue(rejoin.checkAdmission("Bot", "203.0.113.5", 0).join().allowed());
            assertFalse(rejoin.unlock("Bot").join().any());

            // После обычной игры задержки нет (after-play = 0), после истечения времени тоже.
            UUID player = UUID.randomUUID();
            rejoin.onJoin(player, "Player", "203.0.113.6").join();
            assertEquals(AuthResult.SUCCESS, rejoin.register(player, "Player", "pass", "pass").join());
            rejoin.onQuit(player);
            assertTrue(rejoin.checkAdmission("Player", "203.0.113.6", 0).join().allowed());

            // IP из исключений не ждёт.
            UUID local = UUID.randomUUID();
            rejoin.onJoin(local, "Local", "127.0.0.1").join();
            rejoin.onQuit(local);
            assertTrue(rejoin.checkAdmission("Local", "127.0.0.1", 0).join().allowed());

            // Неверные пароли: блокировка входа и бан IP видны и снимаются одной командой.
            rejoin.onJoin(player, "Player", "203.0.113.6").join();
            for (int i = 0; i < 3; i++) {
                rejoin.login(player, "wrong").join();
            }
            rejoin.onQuit(player);
            AccessBlocks blocks = rejoin.blocks("Player").join();
            assertTrue(blocks.lockoutSeconds() > 0 && blocks.banSeconds() > 0 && blocks.rejoinSeconds() == 5, blocks.toString());
            assertEquals(blocks.banSeconds(), rejoin.blocks("203.0.113.6").join().banSeconds());
            assertTrue(rejoin.unlock("Player").join().any());
            assertFalse(rejoin.blocks("Player").join().any());
            assertTrue(rejoin.checkAdmission("Player", "203.0.113.6", 0).join().allowed());
        }
    }

    @Test
    void unregistersUserAndClearsState() {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "UserToDel").join();
        service.register(uniqueId, "UserToDel", "pass", "pass").join();

        assertEquals(AuthResult.SUCCESS, service.unregister(uniqueId, "pass").join());
        assertEquals(AuthStatus.NOT_LOADED, service.status(uniqueId));
        assertFalse(repository.findByUsername("usertodel").isPresent());
    }

    @Test
    void rejectsOperationsWithInvalidInput() {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "ShortUser").join();
        assertEquals(AuthResult.INVALID_PASSWORD_FORMAT, service.register(uniqueId, "ShortUser", "12", "12").join());

        String longPass = "a".repeat(33);
        assertEquals(AuthResult.INVALID_PASSWORD_FORMAT, service.register(uniqueId, "ShortUser", longPass, longPass).join());
    }

    @Test
    void respectsLegacyBcryptHashDuringLogin() {
        UUID uniqueId = UUID.randomUUID();
        String bcryptHashString = BCrypt.withDefaults().hashToString(10, "legacyPass".toCharArray());
        PasswordHash legacyHash = new PasswordHash(HashAlgorithm.BCRYPT, "", bcryptHashString, 10);
        repository.create(
            new AuthRecord(
                uniqueId, "legacyuser", "LegacyUser", legacyHash, 1_000, 1_000L,
                false, "127.0.0.1", "127.0.0.1", null, DialogPreference.AUTO
            )
        );

        service.onJoin(uniqueId, "LegacyUser").join();
        assertEquals(AuthResult.SUCCESS, service.login(uniqueId, "legacyPass").join());

        AuthRecord updatedRecord = repository.findByUniqueId(uniqueId).orElseThrow();
        assertNotEquals(HashAlgorithm.BCRYPT, updatedRecord.passwordHash().algorithm());
    }

    @Test
    void logoutRevokesRestorableIpSession() {
        PnAuthYamlConfig restoreSessions = restoreSessionSettings();
        TotpService totpService = new TotpService(repository, new byte[32]);
        service = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            totpService,
            restoreSessions,
            Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC),
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "SessionUser", "203.0.113.10").join();
        assertEquals(AuthResult.SUCCESS, service.register(uniqueId, "SessionUser", "pass", "pass").join());

        assertEquals(AuthResult.SUCCESS, service.logout(uniqueId).join());
        service.onQuit(uniqueId);

        Clock clockPlus30s = Clock.fixed(Instant.ofEpochMilli(31_000), ZoneOffset.UTC);
        AuthService secondService = new AuthService(
            repository,
            TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000),
            totpService,
            restoreSessions,
            clockPlus30s,
            authEvents(),
            new DefaultAuthExtensionRegistry()
        );

        secondService.onJoin(uniqueId, "SessionUser", "203.0.113.10").join();
        assertEquals(AuthStatus.UNAUTHENTICATED, secondService.status(uniqueId));
        assertFalse(secondService.isAuthenticated(uniqueId));
    }

    @Test
    void verifiesPendingTotpSetupAndClearsItOnLogout() {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "TwoFactorUser").join();
        assertEquals(AuthResult.SUCCESS, service.register(uniqueId, "TwoFactorUser", "pass", "pass").join());

        TotpSetup setup = service.beginTotpSetup(uniqueId, "pass", "pnAuth").join();
        assertFalse(setup.secret().isBlank());
        assertEquals(AuthResult.TOTP_INVALID, service.verifyTotp(uniqueId, "not-a-code").join());

        assertEquals(AuthResult.SUCCESS, service.logout(uniqueId).join());
        assertEquals(AuthResult.TOTP_NOT_ENABLED, service.verifyTotp(uniqueId, "not-a-code").join());
    }

    @Test
    void premiumIsRefusedBeforePasswordLogin() throws IOException {
        UUID uniqueId = UUID.randomUUID();
        service.onJoin(uniqueId, "PremiumUser").join();
        AuthCommandService commands = new AuthCommandService(service, AuthMessages.load("en"));

        List<String> output = commands.execute(
            new AuthCommandRequest(
                uniqueId,
                "PremiumUser",
                "premium",
                List.of(),
                permission -> false
            )
        ).toCompletableFuture().join();

        assertEquals(List.of(Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text()), output);
    }

    @Test
    void executesForceRegisterFromConsoleCommand() throws IOException {
        AuthCommandService commands = new AuthCommandService(service, AuthMessages.load("en"));
        List<String> output = commands.execute(
            new AuthCommandRequest(
                null,
                null,
                "auth",
                List.of("forceregister", "ConsoleUser", "pass"),
                permission -> "pnauth.admin.commands.forceregister".equals(permission)
            )
        ).toCompletableFuture().join();

        assertTrue(output.get(0).contains("ConsoleUser"));
        assertTrue(repository.findByUsername("consoleuser").isPresent());
    }

    @Test
    void challengeCompletesLoginOnApproveAndCancelsOnQuit() throws InterruptedException {
        UUID playerId = UUID.randomUUID();
        service.onJoin(playerId, "ChallengeUser").join();
        service.register(playerId, "ChallengeUser", "secret123", "secret123").join();
        service.logout(playerId).join();
        service.onJoin(playerId, "ChallengeUser").join();

        AtomicReference<AuthChallenge> captured = new AtomicReference<>();
        CountDownLatch requiredLatch = new CountDownLatch(1);
        CountDownLatch authenticatedLatch = new CountDownLatch(1);
        List<Boolean> resolvedStates = new ArrayList<>();

        service.events().subscribe(VerificationRequiredEvent.class, event -> requiredLatch.countDown());
        service.events().subscribe(VerificationResolvedEvent.class, event -> resolvedStates.add(event.approved()));
        service.events().subscribe(UserAuthenticatedEvent.class, event -> {
            if (playerId.equals(event.uniqueId())) {
                authenticatedLatch.countDown();
            }
        });

        AuthExtensionRegistration hook = service.extensions().register(
            "telegram-2fa",
            100,
            AuthOperation.LOGIN,
            AuthPhase.CREDENTIAL_VERIFIED,
            ctx -> AuthPolicyDecision.challenge("Confirm in Telegram", Duration.ofMinutes(1), captured::set)
        );
        try {
            assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(playerId, "secret123").join());
            assertEquals(AuthStatus.UNAUTHENTICATED, service.status(playerId));
            assertTrue(requiredLatch.await(2, TimeUnit.SECONDS));
            assertTrue(captured.get().isPending());

            assertTrue(captured.get().approve());
            assertFalse(captured.get().approve());
            assertTrue(authenticatedLatch.await(2, TimeUnit.SECONDS));
            assertEquals(AuthStatus.AUTHENTICATED, service.status(playerId));
            assertEquals(List.of(true), resolvedStates);

            // Disconnect cancels active challenge without authenticating
            service.logout(playerId).join();
            service.onJoin(playerId, "ChallengeUser").join();
            captured.set(null);
            assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(playerId, "secret123").join());
            AuthChallenge second = captured.get();
            assertTrue(second.isPending());
            service.onQuit(playerId);
            assertFalse(second.isPending());
            assertFalse(second.approve());
        } finally {
            hook.close();
        }
    }

    @Test
    @DisplayName("AddonStorage routes to AddonDataAuthority when installed and validates cluster events")
    void addonStorageDelegationAndClusterValidation() {
        UUID playerId = UUID.randomUUID();
        Map<String, String> backing = new HashMap<>();
        service.installAddonDataAuthority(new AddonDataAuthority() {
            @Override
            public CompletionStage<Optional<String>> get(String namespace, String owner, String key) {
                return CompletableFuture.completedFuture(Optional.ofNullable(backing.get(namespace + ":" + owner + ":" + key)));
            }

            @Override
            public CompletionStage<Map<String, String>> entries(String namespace, String owner) {
                Map<String, String> filtered = new HashMap<>();
                String prefix = namespace + ":" + owner + ":";
                backing.forEach((k, v) -> {
                    if (k.startsWith(prefix)) {
                        filtered.put(k.substring(prefix.length()), v);
                    }
                });
                return CompletableFuture.completedFuture(filtered);
            }

            @Override
            public CompletionStage<Void> put(String namespace, String owner, String key, String value, Duration ttl) {
                backing.put(namespace + ":" + owner + ":" + key, value);
                return CompletableFuture.completedFuture(null);
            }

            @Override
            public CompletionStage<Boolean> delete(String namespace, String owner, String key) {
                return CompletableFuture.completedFuture(backing.remove(namespace + ":" + owner + ":" + key) != null);
            }
        });

        AddonStorage storage = service.addonStorage("my-2fa");
        storage.put(playerId, "provider", "TELEGRAM", Duration.ofMinutes(5)).join();
        assertEquals("TELEGRAM", storage.get(playerId, "provider").join().orElseThrow());
        assertEquals(Map.of("provider", "TELEGRAM"), storage.entries(playerId).join());
        assertTrue(storage.delete(playerId, "provider").join());
        assertTrue(storage.get(playerId, "provider").join().isEmpty());

        List<String> published = new ArrayList<>();
        service.installClusterPublisher((channel, targetNode, targetPlayer, payload) ->
                published.add(channel + "|" + targetNode + "|" + targetPlayer + "|" + payload.get("state")));
        service.publishClusterEvent("2fa:approved", playerId, Map.of("state", "ok"));
        service.publishClusterEvent("2fa:approved", "proxy-2", playerId, Map.of("state", "direct"));
        assertEquals(
                List.of(
                        "2fa:approved|null|" + playerId + "|ok",
                        "2fa:approved|proxy-2|" + playerId + "|direct"
                ),
                published
        );

        Assertions.assertThrows(IllegalArgumentException.class, () ->
                service.publishClusterEvent("2fa:approved", playerId, Map.of("botToken", "forbidden")));
    }

    private PnAuthYamlConfig restoreSessionSettings() {
        PnAuthYamlConfig files = PnAuthYamlConfig.plain();
        files.methods.SESSION.ENABLED = true;
        return files;
    }

    private static SecurityFile limited() {
        SecurityFile file = TestSecurity.of(4, 32, 3, Duration.ofMinutes(1), 10_000);
        file.ACCOUNTS_PER_IP.MAX_REGISTERED = 2;
        return file;
    }

    private static SecurityFile hiddenNames(SecurityFile file) {
        file.ACCOUNTS_PER_IP.SHOW_NAMES = false;
        return file;
    }

    private static class DelegatingRepository implements AuthRepository {
        private final AuthRepository delegate;

        DelegatingRepository(AuthRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
            return delegate.findByUniqueId(uniqueId);
        }

        @Override
        public Optional<AuthRecord> findByUsername(String username) {
            return delegate.findByUsername(username);
        }

        @Override
        public boolean create(AuthRecord record) {
            return delegate.create(record);
        }

        @Override
        public boolean updateUsername(UUID uniqueId, String username) {
            return delegate.updateUsername(uniqueId, username);
        }

        @Override
        public boolean reassignUniqueId(UUID previousUniqueId, UUID currentUniqueId) {
            return delegate.reassignUniqueId(previousUniqueId, currentUniqueId);
        }

        @Override
        public void updateLastLogin(UUID uniqueId, long timestamp) {
            delegate.updateLastLogin(uniqueId, timestamp);
        }

        @Override
        public void updatePassword(UUID uniqueId, PasswordHash passwordHash) {
            delegate.updatePassword(uniqueId, passwordHash);
        }

        @Override
        public void updateLastIp(UUID uniqueId, String ip) {
            delegate.updateLastIp(uniqueId, ip);
        }

        @Override
        public void updatePremium(UUID uniqueId, boolean premium) {
            delegate.updatePremium(uniqueId, premium);
        }

        @Override
        public void updateTotpSecret(UUID uniqueId, String encryptedSecret) {
            delegate.updateTotpSecret(uniqueId, encryptedSecret);
        }

        @Override
        public void updateDialogPreference(UUID uniqueId, DialogPreference preference) {
            delegate.updateDialogPreference(uniqueId, preference);
        }

        @Override
        public long countRegisteredIp(String ip) {
            return delegate.countRegisteredIp(ip);
        }

        @Override
        public List<AuthRecord> findAll() {
            return delegate.findAll();
        }

        @Override
        public void deleteByUniqueId(UUID uniqueId) {
            delegate.deleteByUniqueId(uniqueId);
        }

        @Override
        public void clearRecoveryCodes(UUID uniqueId) {
            delegate.clearRecoveryCodes(uniqueId);
        }

        @Override
        public void addRecoveryCode(UUID uniqueId, String codeHash) {
            delegate.addRecoveryCode(uniqueId, codeHash);
        }

        @Override
        public boolean consumeRecoveryCode(UUID uniqueId, String codeHash) {
            return delegate.consumeRecoveryCode(uniqueId, codeHash);
        }

        @Override
        public void replaceTotpData(UUID uniqueId, String encryptedSecret, List<String> recoveryCodeHashes) {
            delegate.replaceTotpData(uniqueId, encryptedSecret, recoveryCodeHashes);
        }

        @Override
        public void clearTotpData(UUID uniqueId) {
            delegate.clearTotpData(uniqueId);
        }

        @Override
        public Optional<String> findAddonData(String namespace, String owner, String key, long nowMillis) {
            return delegate.findAddonData(namespace, owner, key, nowMillis);
        }

        @Override
        public Map<String, String> findAddonEntries(String namespace, String owner, long nowMillis) {
            return delegate.findAddonEntries(namespace, owner, nowMillis);
        }

        @Override
        public void putAddonData(String namespace, String owner, String key, String value, Long expiresAt, long updatedAt) {
            delegate.putAddonData(namespace, owner, key, value, expiresAt, updatedAt);
        }

        @Override
        public boolean deleteAddonData(String namespace, String owner, String key) {
            return delegate.deleteAddonData(namespace, owner, key);
        }

        @Override
        public void pruneExpiredAddonData(long nowMillis) {
            delegate.pruneExpiredAddonData(nowMillis);
        }

        @Override
        public List<AuthRecord> findByIp(String ip) {
            return delegate.findByIp(ip);
        }

        @Override
        public void close() {
            delegate.close();
        }
    }

    private static final class InMemoryRepository implements AuthRepository {
        private final Map<UUID, AuthRecord> records = new HashMap<>();

        @Override
        public synchronized List<AuthRecord> findByIp(String ip) {
            return records.values().stream()
                .filter(record -> ip.equals(record.registeredIp()) || ip.equals(record.lastIp()))
                .toList();
        }

        @Override
        public synchronized Optional<AuthRecord> findByUniqueId(UUID uniqueId) {
            return Optional.ofNullable(records.get(uniqueId));
        }

        @Override
        public synchronized Optional<AuthRecord> findByUsername(String username) {
            String normalized = username.toLowerCase(Locale.ROOT);
            for (AuthRecord record : records.values()) {
                if (record.username().equalsIgnoreCase(normalized)) {
                    return Optional.of(record);
                }
            }
            return Optional.empty();
        }

        @Override
        public synchronized long countRegisteredIp(String ip) {
            long count = 0;
            for (AuthRecord record : records.values()) {
                if (ip.equalsIgnoreCase(record.registeredIp())) {
                    count++;
                }
            }
            return count;
        }

        @Override
        public synchronized boolean create(AuthRecord record) {
            if (records.containsKey(record.uniqueId()) || findByUsername(record.username()).isPresent()) {
                return false;
            }
            records.put(record.uniqueId(), record);
            return true;
        }

        @Override
        public synchronized boolean updateUsername(UUID uniqueId, String username) {
            AuthRecord current = records.get(uniqueId);
            if (current == null) {
                return false;
            }
            for (AuthRecord record : records.values()) {
                if (!record.uniqueId().equals(uniqueId) && record.username().equalsIgnoreCase(username)) {
                    return false;
                }
            }
            records.put(
                uniqueId,
                new AuthRecord(
                    current.uniqueId(),
                    username,
                    current.passwordHash(),
                    current.registeredAt(),
                    current.lastLoginAt()
                )
            );
            return true;
        }

        @Override
        public synchronized boolean reassignUniqueId(UUID previousUniqueId, UUID currentUniqueId) {
            AuthRecord current = records.get(previousUniqueId);
            if (current == null) {
                return false;
            }
            if (records.containsKey(currentUniqueId)) {
                return false;
            }
            records.remove(previousUniqueId);
            records.put(
                currentUniqueId,
                new AuthRecord(
                    currentUniqueId, current.username(), current.realName(), current.passwordHash(),
                    current.registeredAt(), current.lastLoginAt(), current.premium(), current.registeredIp(),
                    current.lastIp(), current.totpSecret(), current.dialogPreference()
                )
            );
            return true;
        }

        @Override
        public synchronized void updateLastLogin(UUID uniqueId, long timestamp) {
            AuthRecord current = records.get(uniqueId);
            if (current == null) {
                return;
            }
            records.put(
                uniqueId,
                new AuthRecord(
                    current.uniqueId(), current.username(), current.realName(), current.passwordHash(),
                    current.registeredAt(), timestamp, current.premium(), current.registeredIp(), current.lastIp(),
                    current.totpSecret(), current.dialogPreference()
                )
            );
        }

        @Override
        public synchronized void updatePassword(UUID uniqueId, PasswordHash passwordHash) {
            AuthRecord current = records.get(uniqueId);
            if (current == null) {
                return;
            }
            records.put(
                uniqueId,
                new AuthRecord(
                    current.uniqueId(), current.username(), current.realName(), passwordHash,
                    current.registeredAt(), current.lastLoginAt(), current.premium(), current.registeredIp(),
                    current.lastIp(), current.totpSecret(), current.dialogPreference()
                )
            );
        }

        @Override
        public synchronized void updateLastIp(UUID uniqueId, String ip) {
            AuthRecord current = records.get(uniqueId);
            if (current == null) {
                return;
            }
            records.put(
                uniqueId,
                new AuthRecord(
                    current.uniqueId(), current.username(), current.realName(), current.passwordHash(),
                    current.registeredAt(), current.lastLoginAt(), current.premium(), current.registeredIp(), ip,
                    current.totpSecret(), current.dialogPreference()
                )
            );
        }

        @Override
        public synchronized void deleteByUniqueId(UUID uniqueId) {
            records.remove(uniqueId);
        }
    }

    private static SecurityFile checkedNames(SecurityFile file) {
        file.NICKNAME.CHECK_ON_JOIN = true;
        file.NICKNAME.REQUIRE_ORIGINAL_CASE = true;
        return file;
    }

    private static SecurityFile rejoinDelayed(SecurityFile file) {
        file.REJOIN_DELAY.AFTER_FAILED_LOGIN = Duration.ofSeconds(5);
        return file;
    }
}
