package ru.privatenull.pnauth.verification;

import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.files.SecurityFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.event.AuthEvents;
import ru.privatenull.pnauth.event.PreVerificationBindEvent;
import ru.privatenull.pnauth.event.VerificationBoundEvent;
import ru.privatenull.pnauth.event.VerificationCompletedEvent;
import ru.privatenull.pnauth.event.VerificationUnboundEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry;
import ru.privatenull.pnauth.security.totp.TotpKeyStore;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.JdbcAuthRepository;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.VerificationStartedEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VerificationServiceTest {
    @Test
    void enforcesExclusiveBindingsLinkCodesAttributesCodeInputAndEvents(@TempDir Path dir) throws Exception {
        String dbUrl = "jdbc:sqlite:" + dir.resolve("verify.db");
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
        try (JdbcAuthRepository repository = new JdbcAuthRepository(dbUrl, "", "");
             AuthService service = new AuthService(
                     repository,
                     SecurityFile.plain(),
                     new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                     PnAuthYamlConfig.plain(),
                     AuthEvents.authEvents(),
                     new DefaultAuthExtensionRegistry(),
                     executor
             )) {
            VerificationService verification = service.verification();
            AtomicBoolean blockSwitchToVk = new AtomicBoolean(false);
            List<String> boundProviders = new ArrayList<>();
            List<VerificationEndReason> completedReasons = new ArrayList<>();
            List<String> startedProviders = new ArrayList<>();
            CountDownLatch completedLatch = new CountDownLatch(1);
            CountDownLatch authenticatedLatch = new CountDownLatch(1);

            service.events().subscribe(VerificationStartedEvent.class, event ->
                    startedProviders.add(event.binding().providerId()));
            service.events().subscribe(UserAuthenticatedEvent.class, event -> {
                if (event.cause() == UserAuthenticatedEvent.Cause.PASSWORD) {
                    authenticatedLatch.countDown();
                }
            });

            service.events().subscribe(PreVerificationBindEvent.class, event -> {
                if (blockSwitchToVk.get() && "vk".equals(event.providerId())) {
                    event.cancel("VK disabled for test");
                }
            });
            service.events().subscribe(VerificationBoundEvent.class, event ->
                    boundProviders.add(event.binding().providerId()
                            + "<-" + event.previousBinding().map(VerificationBinding::providerId).orElse("none")));
            service.events().subscribe(VerificationUnboundEvent.class, event ->
                    boundProviders.add("unbound:" + event.previousBinding().providerId()));
            service.events().subscribe(VerificationCompletedEvent.class, event -> {
                completedReasons.add(event.reason());
                completedLatch.countDown();
            });

            UUID playerId = UUID.randomUUID();
            service.onJoin(playerId, "Alex", "127.0.0.1").join();
            assertEquals(AuthResult.SUCCESS, service.register(playerId, "Alex", "secret123", "secret123").join());
            service.logout(playerId).join();

            // Issue and consume one-time link code
            VerificationLinkCode linkCode = verification.issueLinkCode(playerId, "telegram", Duration.ofMinutes(5)).join();
            assertEquals(playerId, verification.consumeLinkCode(linkCode.code()).join().orElseThrow().uniqueId());
            assertTrue(verification.consumeLinkCode(linkCode.code()).join().isEmpty());

            // Each method keeps its own binding: discord and telegram live side by side, vk cancelled when blocked
            verification.bind(playerId, "discord", "dc-1", Map.of()).join();
            VerificationBinding active = verification.bind(playerId, "telegram", "tg-42", Map.of("lang", "ru")).join();
            assertEquals("telegram", active.providerId());
            assertEquals("ru", active.meta("lang").orElseThrow());

            blockSwitchToVk.set(true);
            assertThrows(CompletionException.class, () -> verification.bind(playerId, "vk", "vk-9").join());
            assertEquals(List.of("discord", "telegram"), verification.bindings(playerId).join().stream()
                    .map(VerificationBinding::providerId).sorted().toList());
            assertEquals(List.of("discord<-none", "telegram<-none"), boundProviders);

            // Register Telegram provider supporting both request attributes and /2fa code input
            AtomicReference<String> msgIdOnFinish = new AtomicReference<>();
            AtomicReference<VerificationEndReason> providerEndReason = new AtomicReference<>();
            verification.registerProvider(new VerificationProvider() {
                @Override
                public String id() {
                    return "telegram";
                }

                @Override
                public String displayName() {
                    return "Telegram";
                }

                @Override
                public void verify(VerificationRequest request) {
                    request.set("tg_message_id", "msg-777");
                }

                @Override
                public void onCodeInput(VerificationRequest request, String code) {
                    if ("654321".equals(code)) {
                        request.approve();
                    } else {
                        request.deny("Wrong code");
                    }
                }

                @Override
                public void onClose(VerificationRequest request, VerificationEndReason reason) {
                    msgIdOnFinish.set(request.get("tg_message_id").orElse(null));
                    providerEndReason.set(reason);
                }
            });

            service.onJoin(playerId, "Alex", "127.0.0.1").join();
            assertEquals(AuthResult.ADDITIONAL_VERIFICATION_REQUIRED, service.login(playerId, "secret123").join());
            assertEquals(AuthStatus.UNAUTHENTICATED, service.status(playerId));

            VerificationRequest activeReq = verification.findPlayerRequest(playerId).orElseThrow();
            assertEquals(AuthOperation.LOGIN, activeReq.operation());
            assertEquals("tg-42", activeReq.binding().target());
            assertEquals("msg-777", activeReq.get("tg_message_id").orElseThrow());

            assertTrue(verification.submitCode(playerId, "654321"));
            assertTrue(completedLatch.await(3, TimeUnit.SECONDS));
            assertTrue(authenticatedLatch.await(3, TimeUnit.SECONDS));
            assertEquals(AuthStatus.AUTHENTICATED, service.status(playerId));
            assertEquals("msg-777", msgIdOnFinish.get());
            assertEquals(VerificationEndReason.APPROVED, providerEndReason.get());
            assertEquals(List.of(VerificationEndReason.APPROVED), completedReasons);
            assertEquals(List.of("telegram"), startedProviders);
            assertFalse(verification.findRequest(activeReq.requestId()).isPresent());

            // Unbind cleans up
            assertTrue(verification.unbind(playerId).join());
            assertTrue(verification.binding(playerId).join().isEmpty());
            assertTrue(boundProviders.containsAll(List.of("unbound:telegram", "unbound:discord")), boundProviders.toString());
        } finally {
            executor.shutdownNow();
        }
    }

    /** Игрок с 2FA: пароль даёт TOTP_REQUIRED, подтверждение в боте должно прийти после кода. */
    @Test
    void asksBotConfirmationAfterTotpCode(@TempDir Path dir) throws Exception {
        ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
        try (JdbcAuthRepository repository = new JdbcAuthRepository("jdbc:sqlite:" + dir.resolve("totp.db"), "", "");
             AuthService service = new AuthService(repository, SecurityFile.plain(),
                     new TotpService(repository, TotpKeyStore.loadOrCreate(dir.resolve("totp.key"))),
                     PnAuthYamlConfig.plain(), AuthEvents.authEvents(), new DefaultAuthExtensionRegistry(), executor)) {
            DefaultVerificationService verification = (DefaultVerificationService) service.verification();
            assertTrue(verification.verifiedOperations().contains(AuthOperation.TOTP_VERIFY));
            UUID id = UUID.randomUUID();
            verification.bind(id, "telegram", "tg-1", Map.of()).join();
            verification.registerProvider(new VerificationProvider() {
                @Override public String id() { return "telegram"; }
                @Override public String displayName() { return "Telegram"; }
                @Override public void verify(VerificationRequest request) { }
                @Override public void onCodeInput(VerificationRequest request, String code) { }
                @Override public void onClose(VerificationRequest request, VerificationEndReason reason) { }
            });
            AuthPolicyDecision afterCode = verification.evaluateOperation(new AuthOperationContext(
                    AuthOperation.TOTP_VERIFY, AuthPhase.CREDENTIAL_VERIFIED, id, "Alex", "127.0.0.1", Map.of()))
                    .toCompletableFuture().join();
            assertTrue(afterCode instanceof AuthPolicyDecision.Challenge, "после кода 2FA нужно подтверждение в боте");
            // Настройка 2FA (фаза REQUEST) подтверждения не просит.
            AuthPolicyDecision setup = verification.evaluateOperation(new AuthOperationContext(
                    AuthOperation.TOTP_VERIFY, AuthPhase.REQUEST, id, "Alex", "127.0.0.1", Map.of()))
                    .toCompletableFuture().join();
            assertFalse(setup instanceof AuthPolicyDecision.Challenge);
        } finally {
            executor.shutdownNow();
        }
    }
}
