package ru.privatenull.pnauth.flow;

import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.Config;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.network.NetworkProxy;
import org.pnfolder.pnlibrary.api.network.NetworkServer;
import ru.privatenull.pnauth.command.AuthPlatformBridge;
import ru.privatenull.pnauth.display.Screen;
import ru.privatenull.pnauth.display.ScreenAnimation;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Authentication transitions use the library's network, independently of the native proxy. */
public class ProxyAuthActions implements AuthPlatformBridge {
    private final NetworkProxy proxy;
    private final AuthMessages messages;
    private final Function<UUID, String> virtualHost;
    private volatile BackendProbe probe;
    private volatile BackendConnect connect;

    /** Чем кончился переход; {@code reason} — сообщение самого сервера, если прокси его отдаёт. */
    public record Attempt(boolean connected, Component reason) {
    }

    /** Что сервер ответил на пинг; {@code online=false} — не ответил вовсе. */
    public record Probe(boolean online, String serverVersion, int serverProtocol, String clientVersion,
                        int clientProtocol, int players, int maxPlayers) {
    }

    /** Переход средствами самого прокси: только так можно получить причину отказа. */
    @FunctionalInterface
    public interface BackendConnect {
        CompletionStage<Attempt> connect(UUID playerId, String server);
    }

    @FunctionalInterface
    public interface BackendProbe {
        CompletionStage<Probe> probe(UUID playerId, String server);
    }

    public ProxyAuthActions refusals(BackendConnect connect, BackendProbe probe) {
        this.connect = connect;
        this.probe = probe;
        return this;
    }
    public ProxyAuthActions(
        NetworkProxy proxy,
        AuthMessages messages,
        Function<UUID, String> virtualHost
    ) {
        this.proxy = proxy;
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
    public void instantly(UUID uniqueId) {
        Duration delay = InstantHold.start(uniqueId, Config.SERVERS.INSTANT_LOGIN_DELAY, System.currentTimeMillis());
        if (!delay.isZero() && !Config.SERVERS.backendServers().isEmpty()) {
            later(delay, () -> {
                InstantHold.end(uniqueId);
                transfer(uniqueId);
            });
        }
    }

    @Override
    public boolean runAsPlayer(UUID uniqueId, String commandLine) {
        PlayerCommandRunner runner = commandRunner;
        return runner != null && runner.run(uniqueId, commandLine);
    }

    /** Чем площадка выполняет команды за игрока: нужно ярлыкам на чужие команды. */
    public interface PlayerCommandRunner {
        boolean run(UUID uniqueId, String commandLine);
    }

    private volatile PlayerCommandRunner commandRunner;

    public ProxyAuthActions commands(PlayerCommandRunner runner) {
        this.commandRunner = runner;
        return this;
    }

    @Override
    public void authenticated(UUID uniqueId, boolean isRegistration) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player == null) {
            return;
        }
        if (isRegistration && OfferHold.holding(uniqueId)) {
            // Игрок решает про защиту аккаунта: переведём, когда решит (OfferHold.end).
            // «Проверяем пароль» на экране сменяется подсказкой про следующий шаг, а не висит до конца.
            OfferHold.after(uniqueId, () -> authenticated(uniqueId, true));
            later(ScreenPacing.checkingLeft(uniqueId), () -> {
                ScreenPacing.forget(uniqueId);
                NetworkPlayer current = proxy.player(uniqueId);
                if (current != null && OfferHold.holding(uniqueId)) {
                    successScreen(current, messages.screen(Config.TEXTS.LOGIN.SCREEN.OFFER.TITLE, Map.of()));
                }
            });
            return;
        }
        String type = isRegistration ? "register" : "login";
        later(ScreenPacing.checkingLeft(uniqueId), () -> {
            ScreenPacing.forget(uniqueId);
            NetworkPlayer current = proxy.player(uniqueId);
            if (current == null) {
                return;
            }
            Message title = "register".equals(type) ? Config.TEXTS.LOGIN.SCREEN.REGISTER_SUCCESS.TITLE : Config.TEXTS.LOGIN.SCREEN.LOGIN_SUCCESS.TITLE;
                successScreen(current, messages.screen(title, Map.of()));
            // Удерживаемого переведёт таймер из instantly().
            if (!Config.SERVERS.backendServers().isEmpty() && !InstantHold.holding(uniqueId, System.currentTimeMillis())) {
                later(ScreenPacing.welcome(), () -> transfer(uniqueId));
            }
        });
    }

    private static void later(Duration delay, Runnable task) {
        if (delay.isZero()) {
            task.run();
            return;
        }
        CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS)
            .execute(task);
    }

    private void transfer(UUID uniqueId) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player == null) {
            return;
        }
        String selected = ProxyAuthFlow.selectBackendServer(proxy, virtualHost.apply(uniqueId));
        NetworkServer target = selected != null ? proxy.server(selected) : null;
        if (target == null) {
            player.disconnect(component(Config.TEXTS.LOGIN.ACCESS.BACKEND_MISSING));
            return;
        }
        BackendConnect own = connect;
        CompletionStage<Attempt> attempt = own != null
            ? own.connect(uniqueId, selected)
            : player.connect(target).thenApply(result -> new Attempt(result.isOnTarget(), null));
        attempt.whenComplete((result, error) -> {
            if ((result == null || !result.connected()) && proxy.player(uniqueId) != null) {
                refused(player, uniqueId, selected, result == null ? null : result.reason());
            }
        });
    }

    /** Переход не удался: сообщение сервера или своя карточка по причине. */
    private void refused(NetworkPlayer player, UUID uniqueId, String server, Component reason) {
        if (reason != null && !Config.SERVERS.ownRefusal()) {
            player.disconnect(reason);
            return;
        }
        BackendProbe check = probe;
        if (check == null) {
            player.disconnect(refusalCard(null, reason));
            return;
        }
        check.probe(uniqueId, server).whenComplete((found, error) -> {
            if (proxy.player(uniqueId) != null) {
                player.disconnect(refusalCard(found, reason));
            }
        });
    }

    /** Какой текст {@code access.*} подходит к причине. */
    static Message refusalText(Probe probe, boolean hasReason) {
        if (probe != null && probe.online()) {
            if (probe.clientProtocol() < probe.serverProtocol()) {
                return Config.TEXTS.LOGIN.ACCESS.BACKEND_OLD_CLIENT;
            }
            if (probe.clientProtocol() > probe.serverProtocol()) {
                return Config.TEXTS.LOGIN.ACCESS.BACKEND_NEW_CLIENT;
            }
            if (probe.maxPlayers() > 0 && probe.players() >= probe.maxPlayers()) {
                return Config.TEXTS.LOGIN.ACCESS.BACKEND_FULL;
            }
        }
        return hasReason ? Config.TEXTS.LOGIN.ACCESS.BACKEND_REFUSED : Config.TEXTS.LOGIN.ACCESS.BACKEND_MISSING;
    }

    private Component refusalCard(Probe probe, Component reason) {
        Map<String, String> values = new HashMap<>();
        values.put("server", probe == null ? "" : probe.serverVersion());
        values.put("client", probe == null ? "" : probe.clientVersion());
        values.put("online", probe == null ? "" : Integer.toString(probe.players()));
        values.put("max", probe == null ? "" : Integer.toString(probe.maxPlayers()));
        values.put("reason", reason == null ? ""
            : PlainTextComponentSerializer.plainText().serialize(reason));
        return MessageComponents.deserialize(
            messages.text(refusalText(probe, reason != null), values), messages.format());
    }

    private void successScreen(NetworkPlayer player, Screen screen) {
        ScreenAnimation.stop(player.getUniqueId());
        if (screen.empty()) {
            return;
        }
        player.showTitle(Title.title(frame(screen.titleAt(Duration.ZERO)), frame(screen.subtitleAt(Duration.ZERO))));
        Duration fadeOut = ScreenPacing.fade();
        ScreenAnimation.play(player.getUniqueId(), screen, ScreenPacing.animation(), (top, bottom, left) -> {
            Duration stay = left.minus(fadeOut);
            player.showTitle(Title.title(frame(top), frame(bottom),
                Title.Times.times(Duration.ZERO, stay.isNegative() ? Duration.ZERO : stay, fadeOut)));
        });
    }

    private Component frame(String text) {
        return MessageComponents.deserialize(text, messages.format());
    }

    @Override
    public void loggedOut(UUID uniqueId) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player != null) {
            player.disconnect(component(Config.TEXTS.COMMANDS.LOGOUT.DISCONNECT));
        }
    }

    @Override
    public void accountDeleted(UUID uniqueId) {
        NetworkPlayer player = proxy.player(uniqueId);
        if (player != null) {
            player.disconnect(component(Config.TEXTS.COMMANDS.UNREGISTER.DISCONNECT));
        }
    }

    @Override
    public void accountDeleted(String username) {
        NetworkPlayer player = proxy.player(username);
        if (player != null) {
            player.disconnect(component(Config.TEXTS.COMMANDS.UNREGISTER.DISCONNECT));
        }
    }

    @Override
    public void broadcast(String message) {
        proxy.sendMessage(
            MessageComponents.deserialize(
                Config.TEXTS.ADMIN.BROADCAST.MESSAGE.text(Map.of("message", message)),
                messages.format()
            )
        );
    }

    private Component component(Message message) {
        return MessageComponents.deserialize(messages.text(message), messages.format());
    }
}
