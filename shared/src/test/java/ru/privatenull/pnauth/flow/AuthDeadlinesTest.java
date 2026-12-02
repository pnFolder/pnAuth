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
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.dialog.UnsupportedPlayerDialogs;
import ru.privatenull.pnauth.display.NoopPlayerDisplay;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;

import java.io.IOException;
import java.io.UncheckedIOException;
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

    private static final class Fixture {
        private boolean immediate;
        private int rejectAt;
        final UUID id = UUID.randomUUID();
        int disconnects = 0;
        final List<TaskSpec> specs = new ArrayList<>();
        final List<Boolean> cancelled = new ArrayList<>();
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
                new NoopPlayerDisplay(),
                network,
                ""
        );
        private final AuthApi auth = stub(AuthApi.class, (name, args) -> switch (name) {
            case "platform" -> environment;
            case "isAuthenticated" -> false;
            default -> null;
        });

        Fixture() {
            this(false, -1);
        }

        Fixture(boolean immediate, int rejectAt) {
            this.immediate = immediate;
            this.rejectAt = rejectAt;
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
                    defaults.actionBarEnabled()
            );
            try {
                return new AuthDeadlines(auth, AuthMessages.load("en"), settings);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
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
