package ru.privatenull.pnauth.flow;

import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.display.model.ActionBarOptions;
import ru.privatenull.pnauth.display.model.TitleOptions;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class AuthDeadlines implements AutoCloseable {
    private final AuthApi auth;
    private final AuthMessages messages;
    private final FeatureSettings settings;
    private final AuthEnvironment environment;
    private final Object lock = new Object();
    private final HashMap<UUID, Deadline> tasks = new HashMap<>();
    private boolean closed = false;

    public AuthDeadlines(AuthApi auth, AuthMessages messages, FeatureSettings settings) {
        this.auth = auth;
        this.messages = messages;
        this.settings = settings;
        AuthEnvironment env = auth.platform();
        if (env == null) {
            throw new IllegalArgumentException("Required value was null.");
        }
        this.environment = env;
    }

    public void start(UUID id, int protocol) {
        synchronized (lock) {
            if (closed) {
                throw new IllegalStateException("Auth deadlines are closed");
            }
            cancel(id);
            Deadline deadline = new Deadline();
            tasks.put(id, deadline);
            try {
                if (!settings.reminderInterval().isZero()) {
                    deadline.own(
                        environment.getTasks().schedule(
                            TaskSpec.builder()
                                .delay(settings.reminderInterval())
                                .interval(settings.reminderInterval())
                                .action(context -> remind(id, protocol, deadline))
                                .build()
                        )
                    );
                }
                if (tasks.get(id) == deadline) {
                    deadline.own(
                        environment.getTasks().schedule(
                            TaskSpec.builder()
                                .delay(settings.authTimeout())
                                .action(context -> timeout(id, deadline))
                                .build()
                        )
                    );
                }
            } catch (RuntimeException | Error failure) {
                if (tasks.get(id) == deadline) {
                    cancel(id);
                }
                throw failure;
            }
        }
    }

    private void remind(UUID id, int protocol, Deadline deadline) {
        synchronized (lock) {
            if (tasks.get(id) != deadline) {
                return;
            }
            NetworkProxy proxy = environment.getProxy();
            NetworkPlayer player = proxy != null ? proxy.player(id) : null;
            if (player == null || auth.isAuthenticated(id)) {
                cancel(id);
                return;
            }
            boolean supported = environment.getDialogs().supported(player);
            if (auth.shouldUseDialog(id, protocol, supported) || !auth.shouldUseCommandFallback(id, protocol, supported)) {
                return;
            }
            String key = auth.status(id) == AuthStatus.UNREGISTERED ? "reminder.register" : "reminder.login";
            player.sendMessage(MessageComponents.deserialize(messages.text(key), messages.format()));
            if (settings.actionBarEnabled()) {
                environment.getDisplay().actionBar(id, "auth-reminder", ActionBarOptions.once(messages.text("display.actionbar")));
            }
            if (settings.titleEnabled()) {
                environment.getDisplay().title(
                    id,
                    "auth-reminder",
                    new TitleOptions(
                        messages.text("display.title"),
                        messages.text("display.subtitle"),
                        Duration.ZERO,
                        Duration.ofSeconds(1),
                        Duration.ofMillis(250),
                        null,
                        null
                    )
                );
            }
        }
    }

    private void timeout(UUID id, Deadline deadline) {
        synchronized (lock) {
            if (tasks.get(id) != deadline) {
                return;
            }
            try {
                if (!auth.isAuthenticated(id)) {
                    NetworkProxy proxy = environment.getProxy();
                    NetworkPlayer player = proxy != null ? proxy.player(id) : null;
                    if (player != null) {
                        player.disconnect(MessageComponents.deserialize(messages.text("kick.timeout"), messages.format()));
                    }
                }
            } finally {
                if (tasks.get(id) == deadline) {
                    cancel(id);
                }
            }
        }
    }

    public void cancel(UUID id) {
        synchronized (lock) {
            Deadline removed = tasks.remove(id);
            if (removed != null) {
                removed.close();
            }
        }
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            for (UUID id : List.copyOf(tasks.keySet())) {
                cancel(id);
            }
        }
    }

    // A task can finish before schedule() returns its handle.
    private static final class Deadline {
        private final ArrayList<TaskHandle> handles = new ArrayList<>();
        private boolean closed = false;

        private void own(TaskHandle handle) {
            if (closed) {
                handle.cancel();
            } else {
                handles.add(handle);
            }
        }

        private void close() {
            closed = true;
            for (TaskHandle handle : handles) {
                handle.cancel();
            }
            handles.clear();
        }
    }
}
