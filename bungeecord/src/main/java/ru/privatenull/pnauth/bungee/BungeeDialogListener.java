package ru.privatenull.pnauth.bungee;

import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.event.ServerConnectedEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.ui.AuthUiCoordinator;
import ru.privatenull.pnauth.ui.AuthUiMessages;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BungeeDialogListener implements Listener, AutoCloseable {
    private final PnAuthBungeePlugin plugin;
    private final AuthApi auth;
    private final ProxySettings proxySettings;
    private final AuthEnvironment platform;
    private final AuthUiCoordinator ui;
    private final ConcurrentHashMap<UUID, TaskHandle> pending = new ConcurrentHashMap<>();

    BungeeDialogListener(
        PnAuthBungeePlugin plugin,
        AuthApi auth,
        AuthCommandService commands,
        AuthMessages messages,
        FeatureSettings settings,
        ProcessingTitleSettings processingTitle,
        int maxPasswordLength,
        ProxySettings proxySettings,
        AuthEnvironment platform
    ) {
        this.plugin = plugin;
        this.auth = auth;
        this.proxySettings = proxySettings;
        this.platform = platform;
        this.ui = new AuthUiCoordinator(
            auth,
            commands,
            messages,
            settings,
            processingTitle,
            maxPasswordLength,
            proxySettings::isAuthServer,
            platform,
            new AuthUiMessages(messages)
        );
    }

    @EventHandler
    public void onServerConnected(ServerConnectedEvent event) {
        schedule(event.getPlayer());
    }

    @EventHandler
    public void onPostLogin(PostLoginEvent event) {
        schedule(event.getPlayer());
    }

    @EventHandler
    public void onDisconnect(PlayerDisconnectEvent event) {
        TaskHandle removed = pending.remove(event.getPlayer().getUniqueId());
        if (removed != null) {
            removed.cancel();
        }
        ui.clearSession(event.getPlayer().getUniqueId());
    }

    public boolean allowAuthenticationCommand(ProxiedPlayer player) {
        return ui.allowAuthenticationCommand(player.getUniqueId());
    }

    public void requestCaptcha(ProxiedPlayer player) {
        ui.requestCaptcha(player.getUniqueId());
    }

    private void schedule(ProxiedPlayer player) {
        UUID id = player.getUniqueId();
        TaskHandle existing = pending.remove(id);
        if (existing != null) {
            existing.cancel();
        }
        if (!player.isConnected()) {
            return;
        }
        pending.put(
            id,
            platform.getTasks().schedule(
                TaskSpec.builder()
                    .delay(Duration.ofMillis(50))
                    .interval(Duration.ofMillis(50))
                    .action(ctx -> {
                        if (!player.isConnected() || auth.status(id) != AuthStatus.NOT_LOADED) {
                            TaskHandle handle = pending.remove(id);
                            if (handle != null) {
                                handle.cancel();
                            }
                            if (player.isConnected()) {
                                ui.show(id, auth.status(id), player.getPendingConnection().getVersion());
                            }
                        }
                    })
                    .build()
            )
        );
    }

    @Override
    public void close() {
        pending.values().forEach(TaskHandle::cancel);
        pending.clear();
        ui.close();
    }
}
