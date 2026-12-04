package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.teleport.RelativeFlag;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPosition;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPositionAndRotation;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTeleportConfirm;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientVehicleMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerPositionAndLook;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Прокси-блокировщик горизонтального перемещения (X/Z) через PacketEvents для Velocity и BungeeCord.
 * <p>
 * Пока игрок не авторизован ({@link AuthStatus#AUTHENTICATED}), движение в стороны отменяется и
 * возвращается в точку спавна, тогда как движение по вертикали (ось Y: прыжки, падение, полёт)
 * и вращение камеры (yaw/pitch) остаются полностью свободными.
 */
public final class PacketEventsMovementBlocker implements AutoCloseable {
    private static final RelativeFlag BASE_PULLBACK_FLAGS =
        RelativeFlag.Y.combine(RelativeFlag.YAW).combine(RelativeFlag.PITCH);
    private static final RelativeFlag MODERN_PULLBACK_FLAGS =
        BASE_PULLBACK_FLAGS.combine(RelativeFlag.DELTA_Y);

    private final AuthApi auth;
    private final PnLogger logger;
    private final boolean enabled;
    private final HorizontalMoveGuard guard = new HorizontalMoveGuard();
    private final PacketEventsAPI<?> packets;
    private final PacketListenerCommon listener;

    public PacketEventsMovementBlocker(AuthApi auth, boolean enabled, PnLogger logger) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.enabled = enabled;
        if (!enabled) {
            this.packets = null;
            this.listener = null;
            return;
        }
        this.packets = PacketEvents.getAPI();
        if (this.packets == null || !this.packets.isLoaded()) {
            throw new IllegalStateException("PacketEvents must be initialized before PacketEventsMovementBlocker");
        }
        this.listener = this.packets.getEventManager().registerListener(new MovementListener());
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Принудительно очищает состояние игрока при выходе с прокси.
     */
    public void clearPlayer(UUID playerId) {
        guard.reset(playerId);
    }

    @Override
    public void close() {
        if (packets != null && listener != null) {
            packets.getEventManager().unregisterListener(listener);
        }
        guard.clearAll();
    }

    private boolean isBlocking(UUID playerId) {
        if (!enabled || playerId == null) {
            return false;
        }
        if (auth.status(playerId) == AuthStatus.AUTHENTICATED) {
            guard.onAuthenticated(playerId);
            return false;
        }
        return true;
    }

    private static UUID resolvePlayerId(User user, Object player) {
        if (user != null && user.getUUID() != null) {
            return user.getUUID();
        }
        if (player == null) {
            return null;
        }
        try {
            Object value = player.getClass().getMethod("getUniqueId").invoke(player);
            return value instanceof UUID uuid ? uuid : null;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static RelativeFlag pullbackFlags(ClientVersion version) {
        if (version != null && version.isNewerThanOrEquals(ClientVersion.V_1_21_2)) {
            return MODERN_PULLBACK_FLAGS;
        }
        return BASE_PULLBACK_FLAGS;
    }

    private final class MovementListener extends PacketListenerAbstract {
        @Override
        public void onUserDisconnect(UserDisconnectEvent event) {
            UUID playerId = event.getUser() != null ? event.getUser().getUUID() : null;
            guard.reset(playerId);
        }

        @Override
        public void onPacketSend(PacketSendEvent event) {
            PacketTypeCommon type = event.getPacketType();
            if (type != PacketType.Play.Server.PLAYER_POSITION_AND_LOOK
                && type != PacketType.Play.Server.JOIN_GAME
                && type != PacketType.Play.Server.RESPAWN) {
                return;
            }
            UUID playerId = resolvePlayerId(event.getUser(), event.getPlayer());
            if (playerId == null) {
                return;
            }
            if (type == PacketType.Play.Server.JOIN_GAME || type == PacketType.Play.Server.RESPAWN) {
                guard.reset(playerId);
                return;
            }
            if (!isBlocking(playerId)) {
                return;
            }
            try {
                WrapperPlayServerPlayerPositionAndLook wrapper = new WrapperPlayServerPlayerPositionAndLook(event);
                if (guard.isSyntheticTeleport(playerId, wrapper.getTeleportId())) {
                    return;
                }
                guard.recordServerTeleport(
                    playerId,
                    wrapper.getX(),
                    wrapper.getY(),
                    wrapper.getZ(),
                    wrapper.isRelativeFlag(RelativeFlag.X),
                    wrapper.isRelativeFlag(RelativeFlag.Y),
                    wrapper.isRelativeFlag(RelativeFlag.Z)
                );
            } catch (RuntimeException error) {
                logger.debug("[movement] Failed to inspect outgoing position packet: " + error.getMessage());
            }
        }

        @Override
        public void onPacketReceive(PacketReceiveEvent event) {
            PacketTypeCommon type = event.getPacketType();
            if (type != PacketType.Play.Client.PLAYER_POSITION
                && type != PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION
                && type != PacketType.Play.Client.TELEPORT_CONFIRM
                && type != PacketType.Play.Client.VEHICLE_MOVE) {
                return;
            }
            UUID playerId = resolvePlayerId(event.getUser(), event.getPlayer());
            if (playerId == null) {
                return;
            }
            if (type == PacketType.Play.Client.TELEPORT_CONFIRM) {
                handleTeleportConfirm(event, playerId);
                return;
            }
            if (!isBlocking(playerId)) {
                return;
            }
            try {
                if (type == PacketType.Play.Client.PLAYER_POSITION) {
                    WrapperPlayClientPlayerPosition wrapper = new WrapperPlayClientPlayerPosition(event);
                    enforceHorizontalAnchor(event, playerId, wrapper.getPosition(), true, wrapper::setPosition);
                } else if (type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) {
                    WrapperPlayClientPlayerPositionAndRotation wrapper = new WrapperPlayClientPlayerPositionAndRotation(event);
                    enforceHorizontalAnchor(event, playerId, wrapper.getPosition(), true, wrapper::setPosition);
                } else if (type == PacketType.Play.Client.VEHICLE_MOVE) {
                    WrapperPlayClientVehicleMove wrapper = new WrapperPlayClientVehicleMove(event);
                    enforceHorizontalAnchor(event, playerId, wrapper.getPosition(), false, wrapper::setPosition);
                }
            } catch (RuntimeException error) {
                logger.debug("[movement] Failed to filter incoming movement packet: " + error.getMessage());
            }
        }

        private void handleTeleportConfirm(PacketReceiveEvent event, UUID playerId) {
            try {
                WrapperPlayClientTeleportConfirm wrapper = new WrapperPlayClientTeleportConfirm(event);
                boolean blocking = enabled && auth.status(playerId) != AuthStatus.AUTHENTICATED;
                if (guard.consumeSyntheticTeleport(playerId, wrapper.getTeleportId(), blocking)) {
                    event.setCancelled(true);
                }
            } catch (RuntimeException error) {
                logger.debug("[movement] Failed to inspect teleport confirm packet: " + error.getMessage());
            }
        }

        private void enforceHorizontalAnchor(
            PacketReceiveEvent event,
            UUID playerId,
            Vector3d position,
            boolean allowPullback,
            Consumer<Vector3d> positionWriter
        ) {
            HorizontalMoveGuard.MoveDecision decision = guard.processClientMove(
                playerId,
                position.getX(),
                position.getY(),
                position.getZ(),
                System.nanoTime()
            );
            if (!decision.clamped()) {
                return;
            }
            positionWriter.accept(new Vector3d(decision.x(), decision.y(), decision.z()));
            event.markForReEncode(true);
            if (!allowPullback || !decision.sendPullback()) {
                return;
            }
            User user = event.getUser();
            if (user == null) {
                return;
            }
            WrapperPlayServerPlayerPositionAndLook pullback = new WrapperPlayServerPlayerPositionAndLook(
                decision.teleportId(),
                new Vector3d(decision.x(), 0.0, decision.z()),
                Vector3d.zero(),
                0.0f,
                0.0f,
                pullbackFlags(user.getClientVersion())
            );
            user.sendPacketSilently(pullback);
        }
    }
}
