package ru.privatenull.pnauth.flow;

import org.junit.jupiter.api.Test;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.TaskScope;
import org.pnfolder.pnlibrary.api.tasks.run.TaskContext;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.config.settings.AuthBossBarSettings;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.dialog.UnsupportedPlayerDialogs;
import ru.privatenull.pnauth.display.NoopPlayerDisplay;
import ru.privatenull.pnauth.display.handle.BossBarHandle;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthDeadlinesTest {
    @Test
    void anOldTimeoutCannotDisconnectOrCancelTheNewSession() {
        Fixture fixture = new Fixture();
        AuthDeadlines deadlines = fixture.deadlines();
        try {
            deadlines.start(fixture.id, 0);
            deadlines.start(fixture.id, 0);
            fixture.run(0); // Cancellation cannot stop an invocation that has already started.
            assertEquals(0, fixture.disconnects);
            assertFalse(fixture.cancelled.get(1));
            fixture.run(1);
            assertEquals(1, fixture.disconnects);
        } finally {
            deadlines.close();
        }
    }

    @Test
    void anImmediateTimeoutReleasesItsHandleEvenBeforeScheduleReturns() {
        Fixture fixture = new Fixture(true, -1);
        AuthDeadlines deadlines = fixture.deadlines(Duration.ZERO);
        try {
            deadlines.start(fixture.id, 0);
            assertEquals(1, fixture.disconnects);
            assertEquals(1, fixture.cancelled.size());
            assertTrue(fixture.cancelled.get(0));
        } finally {
            deadlines.close();
        }
    }

    @Test
    void failedTimeoutSchedulingCancelsAnAlreadyScheduledReminder() {
        Fixture fixture = new Fixture(false, 1);
        AuthDeadlines deadlines = fixture.deadlines(Duration.ofSeconds(30), Duration.ofSeconds(1));
        try {
            assertThrows(RejectedExecutionException.class, () -> deadlines.start(fixture.id, 0));
            assertEquals(1, fixture.cancelled.size());
            assertTrue(fixture.cancelled.get(0));
        } finally {
            deadlines.close();
        }
    }

    @Test
    void enabledBossBarShowsCountdownAndRemovesItWhenCancelledOrAuthenticated() {
        Fixture fixture = new Fixture();
        AuthBossBarSettings bossBarSettings = new AuthBossBarSettings(true, BossBarColor.RED, BossBarOverlay.NOTCHED_10);
        AuthDeadlines deadlines = fixture.deadlines(Duration.ofSeconds(45), Duration.ZERO, bossBarSettings);
        try {
            deadlines.start(fixture.id, 0);

            assertTrue(fixture.display.findBossBar(fixture.id, AuthDeadlines.AUTH_BOSS_BAR_ID).isPresent());
            assertEquals(1F, fixture.lastBossBarOptions.progress());
            assertEquals(BossBarColor.RED, fixture.lastBossBarOptions.color());
            assertEquals(BossBarOverlay.NOTCHED_10, fixture.lastBossBarOptions.overlay());
            assertTrue(fixture.lastBossBarOptions.text().contains("45"));
            assertTrue(fixture.lastBossBarOptions.text().contains("Authentication") || fixture.lastBossBarOptions.text().contains("Registration"));

            fixture.run(0); // BossBar 1-second tick
            assertTrue(fixture.display.findBossBar(fixture.id, AuthDeadlines.AUTH_BOSS_BAR_ID).isPresent());
            assertFalse(fixture.bossBarTexts.isEmpty());
            assertFalse(fixture.bossBarProgresses.isEmpty());
            assertTrue(fixture.bossBarProgresses.get(0) <= 1F);

            fixture.authenticated = true;
            fixture.run(0);
            assertTrue(fixture.display.findBossBar(fixture.id, AuthDeadlines.AUTH_BOSS_BAR_ID).isEmpty());
            assertEquals(0, fixture.disconnects);
        } finally {
            deadlines.close();
        }
    }

    @Test
    void lockoutAndDeniedLoginKickThePlayer() {
        Fixture fixture = new Fixture();
        AuthDeadlines deadlines = fixture.deadlines();
        try {
            deadlines.start(fixture.id, 0);
            fixture.events.callEvent(new ru.privatenull.pnauth.event.AuthenticationAttemptEvent(fixture.id, "Steve",
                ru.privatenull.pnauth.extension.AuthOperation.LOGIN, ru.privatenull.pnauth.api.AuthResult.INVALID_PASSWORD, "1.1.1.1"));
            assertEquals(0, fixture.disconnects, "one wrong password is not a reason to kick");
            fixture.events.callEvent(new ru.privatenull.pnauth.event.AuthenticationAttemptEvent(fixture.id, "Steve",
                ru.privatenull.pnauth.extension.AuthOperation.LOGIN, ru.privatenull.pnauth.api.AuthResult.LOCKED_OUT, "1.1.1.1"));
            assertEquals(1, fixture.disconnects);

            fixture.events.callEvent(new ru.privatenull.pnauth.event.VerificationResolvedEvent(login(fixture.id), false,
                "Verification provider failed: offline"));
            assertEquals(1, fixture.disconnects, "a broken bot returns the player to the password");
            fixture.events.callEvent(new ru.privatenull.pnauth.event.VerificationResolvedEvent(login(fixture.id), false,
                "Denied in Telegram"));
            assertEquals(2, fixture.disconnects);
            fixture.events.callEvent(new ru.privatenull.pnauth.event.VerificationResolvedEvent(login(fixture.id), false,
                "Verification timed out"));
            assertEquals(3, fixture.disconnects);

            deadlines.kicks(new ru.privatenull.pnauth.config.settings.LoginKicks(false, false, false, Duration.ZERO, Duration.ZERO));
            fixture.events.callEvent(new ru.privatenull.pnauth.event.VerificationResolvedEvent(login(fixture.id), false,
                "Denied in Telegram"));
            assertEquals(3, fixture.disconnects, "kicks can be turned off");

            fixture.authenticated = true;
            deadlines.kicks(null);
            fixture.events.callEvent(new ru.privatenull.pnauth.event.AuthenticationAttemptEvent(fixture.id, "Steve",
                ru.privatenull.pnauth.extension.AuthOperation.CHANGE_PASSWORD, ru.privatenull.pnauth.api.AuthResult.LOCKED_OUT, "1.1.1.1"));
            assertEquals(3, fixture.disconnects, "a player in the game is never kicked for a wrong old password");
        } finally {
            deadlines.close();
        }
    }

    @Test
    void theWaitingCardComesBackUnlessTurnedOff() {
        for (Duration repeat : List.of(Duration.ofMillis(1), Duration.ZERO)) {
            Fixture fixture = new Fixture();
            AuthMessages messages = AuthMessages.load("en");
            messages.formats(messages.formats().withStepsStyle(messages.formats().steps().withWaiting(
                new ru.privatenull.pnauth.message.StepsStyle.Waiting(true, false, "PURPLE", "PROGRESS", false, true,
                    repeat, true, true))));
            try (AuthDeadlines deadlines = new AuthDeadlines(fixture.auth(), messages, FeatureSettings.defaults())) {
                deadlines.start(fixture.id, 0);
                int before = fixture.specs.size();
                fixture.events.callEvent(new ru.privatenull.pnauth.event.VerificationStartedEvent(UUID.randomUUID(),
                    fixture.id, "Steve", new ru.privatenull.pnauth.verification.VerificationBinding(fixture.id,
                        "telegram", "1", java.util.Map.of(), java.time.Instant.now()),
                    ru.privatenull.pnauth.extension.AuthOperation.LOGIN, java.time.Instant.now().plusSeconds(60)));
                assertEquals(1, fixture.chat);
                fixture.run(before);
                fixture.run(before);
                assertEquals(repeat.isZero() ? 1 : 3, fixture.chat, "repeat-every: " + repeat);
            }
        }
    }

    private static ru.privatenull.pnauth.extension.AuthOperationContext login(UUID id) {
        return new ru.privatenull.pnauth.extension.AuthOperationContext(
            ru.privatenull.pnauth.extension.AuthOperation.LOGIN, id, "Steve", "1.1.1.1", java.util.Map.of());
    }

    private static final class Fixture {
        final org.pnfolder.pnlibrary.api.events.bus.EventScope events = ru.privatenull.pnauth.event.AuthEvents.authEvents();
        private boolean immediate;
        private int rejectAt;
        final UUID id = UUID.randomUUID();
        boolean authenticated = false;
        int disconnects = 0;
        int chat = 0;
        BossBarOptions lastBossBarOptions;
        final List<String> bossBarTexts = new ArrayList<>();
        final List<Float> bossBarProgresses = new ArrayList<>();
        final List<TaskSpec> specs = new ArrayList<>();
        final List<Boolean> cancelled = new ArrayList<>();
        private final NoopPlayerDisplay display = new NoopPlayerDisplay() {
            private final java.util.Map<String, BossBarHandle> recordedBars = new java.util.HashMap<>();

            @Override
            public BossBarHandle bossBar(UUID playerId, String displayId, BossBarOptions options) {
                lastBossBarOptions = options;
                BossBarHandle delegate = super.bossBar(playerId, displayId, options);
                BossBarHandle recording = stub(BossBarHandle.class, (name, args) -> switch (name) {
                    case "text" -> {
                        bossBarTexts.add((String) args[0]);
                        delegate.text((String) args[0]);
                        yield null;
                    }
                    case "progress" -> {
                        bossBarProgresses.add((Float) args[0]);
                        delegate.progress((Float) args[0]);
                        yield null;
                    }
                    default -> null;
                });
                recordedBars.put(playerId + ":" + displayId, recording);
                return recording;
            }

            @Override
            public java.util.Optional<BossBarHandle> findBossBar(UUID playerId, String displayId) {
                return java.util.Optional.ofNullable(recordedBars.get(playerId + ":" + displayId));
            }

            @Override
            public boolean removeBossBar(UUID playerId, String displayId) {
                recordedBars.remove(playerId + ":" + displayId);
                return super.removeBossBar(playerId, displayId);
            }
        };
        private final TaskContext context = stub(TaskContext.class, (name, args) -> null);
        private final TaskScope tasks = stub(TaskScope.class, (name, args) -> {
            if (!"schedule".equals(name)) {
                throw new IllegalStateException("Unexpected method: " + name);
            }
            if (specs.size() == this.rejectAt) {
                throw new RejectedExecutionException("module closed");
            }
            int index = specs.size();
            specs.add((TaskSpec) args[0]);
            cancelled.add(false);
            TaskHandle handle = stub(TaskHandle.class, (method, handleArgs) -> switch (method) {
                case "cancel" -> {
                    cancelled.set(index, true);
                    yield null;
                }
                case "isCancelled" -> cancelled.get(index);
                default -> null;
            });
            if (this.immediate) {
                specs.get(index).getAction().run(context);
            }
            return handle;
        });
        private final NetworkPlayer player = stub(NetworkPlayer.class, (name, args) -> switch (name) {
            case "getUniqueId" -> id;
            case "sendMessage" -> {
                chat++;
                yield null;
            }
            case "disconnect" -> {
                disconnects++;
                yield null;
            }
            default -> null;
        });
        private final NetworkProxy network = stub(NetworkProxy.class, (name, args) -> "player".equals(name) ? player : null);
        private final ModuleContext module = stub(ModuleContext.class, (name, args) -> "getTasks".equals(name) ? tasks : null);
        private final AuthEnvironment environment = new AuthEnvironment(
                stub(Audiences.class, (name, args) -> null),
                module,
                new UnsupportedPlayerDialogs(),
                display,
                network,
                ""
        );
        private final AuthApi auth = stub(AuthApi.class, (name, args) -> switch (name) {
            case "platform" -> environment;
            case "isAuthenticated" -> authenticated;
            case "events" -> events;
            default -> null;
        });

        Fixture() {
            this(false, -1);
        }

        Fixture(boolean immediate, int rejectAt) {
            this.immediate = immediate;
            this.rejectAt = rejectAt;
        }

        AuthApi auth() {
            return auth;
        }

        void run(int index) {
            specs.get(index).getAction().run(context);
        }

        AuthDeadlines deadlines() {
            return deadlines(Duration.ofSeconds(30), Duration.ZERO);
        }

        AuthDeadlines deadlines(Duration timeout) {
            return deadlines(timeout, Duration.ZERO);
        }

        AuthDeadlines deadlines(Duration timeout, Duration reminder) {
            return deadlines(timeout, reminder, AuthBossBarSettings.defaults());
        }

        AuthDeadlines deadlines(Duration timeout, Duration reminder, AuthBossBarSettings bossBar) {
            FeatureSettings defaults = FeatureSettings.defaults();
            FeatureSettings settings = new FeatureSettings(
                    defaults.premiumEnabled(),
                    defaults.restoreSessionOnSameIp(),
                    defaults.sessionLifetime(),
                    timeout,
                    reminder,
                    defaults.banOnFailedLogin(),
                    defaults.banDuration(),
                    defaults.maxOnlineAccountsPerIp(),
                    defaults.maxRegisteredAccountsPerIp(),
                    defaults.excludedIps(),
                    defaults.totpEnabled(),
                    defaults.totpMaxAttempts(),
                    defaults.totpLockoutDuration(),
                    defaults.totpSetupLifetime(),
                    defaults.totpIssuer(),
                    defaults.recoveryCodesAmount(),
                    defaults.repeatPasswordWhenRegister(),
                    defaults.dialogs(),
                    defaults.captcha(),
                    defaults.titleEnabled(),
                    defaults.actionBarEnabled(),
                    bossBar
            );
            return new AuthDeadlines(auth, AuthMessages.load("en"), settings);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> call) {
        return (T) Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[]{type},
                (proxy, method, args) -> call.apply(method.getName(), args != null ? args : new Object[0])
        );
    }
}
