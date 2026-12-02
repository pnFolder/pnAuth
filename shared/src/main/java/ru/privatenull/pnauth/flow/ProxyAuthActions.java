package ru.privatenull.pnauth.flow;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.config.settings.ProxySettings;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.MessageComponents;
import ru.privatenull.pnauth.routing.ServerBalancerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Authentication transitions use the library's network, independently of the native proxy. */
public class ProxyAuthActions implements AuthPlatformBridge {
    private final NetworkProxy proxy;
    private final ProxySettings settings;
    private final AuthMessages messages;
    private final Function<UUID, String> virtualHost;

    public ProxyAuthActions(
        NetworkProxy proxy,
        ProxySettings settings,
        AuthMessages messages,
        Function<UUID, String> virtualHost
    ) {
        this.proxy = proxy;
        this.settings = settings;
        this.messages = messages;
        this.virtualHost = virtualHost;
    }

    @Override
    public void authenticated(UUID uniqueId) {
        authenticated(uniqueId, false);
    }

    @Override
    public void authenticated(String username) {
        NetworkPlayer player = proxy.player(username);
        if (player != null) {
            authenticated(player.getUniqueId());
        }
    }

    @Override
    public void authenticated(UUID uniqueId, boolean isRegistration) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player == null) {
            return;
        }
        String type = isRegistration ? "register" : "login";
        player.showTitle(Title.title(component("title." + type + ".success"), component("subtitle." + type + ".success")));
        if (!settings.hasBackendServer()) {
            return;
        }
        String host = virtualHost.apply(uniqueId);
        String forced = host != null ? settings.forcedHosts().get(host.toLowerCase(Locale.ROOT)) : null;
        List<String> targets = forced != null ? List.of(forced) : settings.getEffectiveBackendServers();
        String selected = ServerBalancerFactory.create(
            settings.balancerMode(),
            settings.maxPlayersPerServer(),
            settings.serverLimits()
        ).selectServer(targets, proxy).orElse(settings.backendServer());
        NetworkServer target = proxy.server(selected);
        if (target == null) {
            player.disconnect(component("access.backend_missing"));
            return;
        }
        player.connect(target).thenAccept(result -> {
            if (!result.isOnTarget() && proxy.player(uniqueId) != null) {
                player.disconnect(component("access.backend_missing"));
            }
        });
    }

    @Override
    public void loggedOut(UUID uniqueId) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player != null) {
            player.disconnect(component("logout.disconnect"));
        }
    }

    @Override
    public void accountDeleted(UUID uniqueId) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player != null) {
            player.disconnect(component("unregister.disconnect"));
        }
    }

    @Override
    public void accountDeleted(String username) {
        NetworkPlayer player = proxy.player(username);
        if (player != null) {
            player.disconnect(component("unregister.disconnect"));
        }
    }

    @Override
    public void broadcast(String message) {
        proxy.sendMessage(
            MessageComponents.deserialize(
                messages.text("broadcast.message", Map.of("message", message)),
                messages.format()
            )
        );
    }

    private Component component(String key) {
        return MessageComponents.deserialize(messages.text(key), messages.format());
    }
}
