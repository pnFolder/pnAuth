package ru.privatenull.pnauth.transport.experiment;

import com.velocitypowered.api.proxy.Player;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Эксперимент: блокировка горизонтального перемещения (X/Z) на чистом Velocity + Netty
 * БЕЗ использования PacketEvents — напрямую через внутренний {@code ChannelPipeline} Velocity.
 * <p>
 * Класс никуда не подключён в боевой код и лежит рядом с {@code transport/packetevents}
 * для изучения устройства Velocity на уровне Netty-байтов.
 * <p>
 * Пайплайн Velocity для подключённого игрока выглядит так:
 * <pre>
 *   Client ──▶ frame-decoder ──▶ compression-decoder ──▶ minecraft-decoder ──▶ [наш handler] ──▶ handler (MinecraftConnection)
 * </pre>
 * Неизвестные для Velocity пакеты уровня Play (например {@code MovePlayerPos}, {@code MovePlayerPosRot})
 * приходят перед {@code "handler"} в виде расшифрованного и распакованного {@link ByteBuf}:
 * {@code [VarInt packetId][payload...]}.
 */
public final class VelocityNettyMovementExperiment {
    private static final String PIPELINE_NAME = "pnauth-exp-netty-move";
    private static final String VELOCITY_HANDLER = "handler";
    private static final double EPSILON_SQ = 1.0e-8;

    private final AuthApi auth;
    private final PnLogger logger;
    private final Map<UUID, Anchor> anchors = new ConcurrentHashMap<>();
    private final AtomicInteger syntheticTeleports = new AtomicInteger(-800_000_000);

    public VelocityNettyMovementExperiment(AuthApi auth, PnLogger logger) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Вешает {@link ChannelDuplexHandler} на Netty-канал игрока (например, в {@code ServerPostConnectEvent}).
     */
    public boolean attach(Player player) {
        if (player == null) {
            return false;
        }
        try {
            Object connection = extractMinecraftConnection(player);
            Channel channel = extractChannel(connection);
            if (channel == null || !channel.isActive()) {
                return false;
            }
            if (channel.pipeline().get(PIPELINE_NAME) != null) {
                return true;
            }
            if (channel.pipeline().get(VELOCITY_HANDLER) == null) {
                return false;
            }
            channel.pipeline().addBefore(
                VELOCITY_HANDLER,
                PIPELINE_NAME,
                new RawPlayMoveHandler(player, connection)
            );
            return true;
        } catch (ReflectiveOperationException | RuntimeException error) {
            logger.debug("[exp-netty] Не удалось повесить Netty-handler на игрока " + player.getUsername() + ": " + error.getMessage());
            return false;
        }
    }

    /**
     * Снимает Netty-хендлер при отключении игрока или перезагрузке.
     */
    public void detach(Player player) {
        if (player == null) {
            return;
        }
        anchors.remove(player.getUniqueId());
        try {
            Object connection = extractMinecraftConnection(player);
            Channel channel = extractChannel(connection);
            if (channel != null && channel.pipeline().get(PIPELINE_NAME) != null) {
                channel.pipeline().remove(PIPELINE_NAME);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Канал уже мог закрыться при выходе игрока.
        }
    }

    private static Object extractMinecraftConnection(Player player) throws ReflectiveOperationException {
        // Внутренний класс com.velocitypowered.proxy.connection.client.ConnectedPlayer#getConnection()
        Method getConnection = player.getClass().getMethod("getConnection");
        return getConnection.invoke(player);
    }

    private static Channel extractChannel(Object connection) throws ReflectiveOperationException {
        if (connection == null) {
            return null;
        }
        // com.velocitypowered.proxy.connection.MinecraftConnection#getChannel()
        Method getChannel = connection.getClass().getMethod("getChannel");
        return (Channel) getChannel.invoke(connection);
    }

    private static boolean isPlayState(Object connection) {
        try {
            Object state = connection.getClass().getMethod("getState").invoke(connection);
            return state != null && "PLAY".equals(state.toString());
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    /**
     * Срез ID пакетов по версиям протокола (именно из-за таких таблиц на чистом Netty
     * для поддержки всех версий обычно и выбирают PacketEvents).
     */
    record ProtocolPacketIds(
        int clientTeleportConfirm,
        int clientPosition,
        int clientPositionRotation,
        int serverPositionLook,
        boolean hasModernMovementFlags
    ) {
        static ProtocolPacketIds forProtocol(int protocol) {
            // 1.21.4 (769) / 1.21.2-1.21.3 (768)
            if (protocol >= 768) {
                return new ProtocolPacketIds(0x00, 0x1C, 0x1D, 0x41, true);
            }
            // 1.21 - 1.21.1 (767) / 1.20.5-1.20.6 (766)
            if (protocol >= 766) {
                return new ProtocolPacketIds(0x00, 0x1A, 0x1B, 0x40, false);
            }
            // 1.20.2 - 1.20.4 (764 - 765)
            if (protocol >= 764) {
                return new ProtocolPacketIds(0x00, 0x16, 0x17, 0x3E, false);
            }
            return null;
        }
    }

    private final class RawPlayMoveHandler extends ChannelDuplexHandler {
        private final Player player;
        private final Object connection;
        private final UUID playerId;

        private RawPlayMoveHandler(Player player, Object connection) {
            this.player = player;
            this.connection = connection;
            this.playerId = player.getUniqueId();
        }

        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
            // Трафик Server -> Client (от бэкенд-сервера к игроку)
            if (msg instanceof ByteBuf buf && isPlayState(connection) && auth.status(playerId) != AuthStatus.AUTHENTICATED) {
                ProtocolPacketIds ids = ProtocolPacketIds.forProtocol(player.getProtocolVersion().getProtocol());
                if (ids != null) {
                    inspectServerPacket(buf, ids);
                }
            }
            super.write(ctx, msg, promise);
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            // Трафик Client -> Server (от игрока на бэкенд-сервер)
            if (msg instanceof ByteBuf buf && isPlayState(connection) && auth.status(playerId) != AuthStatus.AUTHENTICATED) {
                ProtocolPacketIds ids = ProtocolPacketIds.forProtocol(player.getProtocolVersion().getProtocol());
                if (ids != null && handleClientPacket(ctx, buf, ids)) {
                    // Пакет поглощён на прокси (например, TELEPORT_CONFIRM нашего синтетического отката).
                    buf.release();
                    return;
                }
            }
            super.channelRead(ctx, msg);
        }

        private void inspectServerPacket(ByteBuf buf, ProtocolPacketIds ids) {
            int readerIndex = buf.readerIndex();
            try {
                int packetId = readVarInt(buf);
                if (packetId != ids.serverPositionLook()) {
                    return;
                }
                if (ids.hasModernMovementFlags()) {
                    // В 1.21.2+: [VarInt teleportId][double x, y, z][double dx, dy, dz][float yaw, pitch][int flags]
                    int teleportId = readVarInt(buf);
                    Anchor anchor = anchors.computeIfAbsent(playerId, ignored -> new Anchor());
                    if (anchor.syntheticTeleports.contains(teleportId)) {
                        return;
                    }
                    double x = buf.readDouble();
                    double y = buf.readDouble();
                    double z = buf.readDouble();
                    buf.skipBytes(Double.BYTES * 3 + Float.BYTES * 2);
                    int flags = buf.readInt();
                    anchor.updateFromServer(x, y, z, (flags & 0x01) != 0, (flags & 0x04) != 0);
                } else {
                    // В 1.19.4 - 1.21.1: [double x, y, z][float yaw, pitch][byte flags][VarInt teleportId]
                    double x = buf.readDouble();
                    double y = buf.readDouble();
                    double z = buf.readDouble();
                    buf.skipBytes(Float.BYTES * 2);
                    byte flags = buf.readByte();
                    int teleportId = readVarInt(buf);
                    Anchor anchor = anchors.computeIfAbsent(playerId, ignored -> new Anchor());
                    if (anchor.syntheticTeleports.contains(teleportId)) {
                        return;
                    }
                    anchor.updateFromServer(x, y, z, (flags & 0x01) != 0, (flags & 0x04) != 0);
                }
            } catch (IndexOutOfBoundsException ignored) {
                // Неполный/нестандартный буфер не трогаем.
            } finally {
                buf.readerIndex(readerIndex);
            }
        }

        private boolean handleClientPacket(ChannelHandlerContext ctx, ByteBuf buf, ProtocolPacketIds ids) {
            int readerIndex = buf.readerIndex();
            try {
                int packetId = readVarInt(buf);
                if (packetId == ids.clientTeleportConfirm()) {
                    int teleportId = readVarInt(buf);
                    Anchor anchor = anchors.get(playerId);
                    return anchor != null && anchor.syntheticTeleports.remove(teleportId);
                }
                if (packetId != ids.clientPosition() && packetId != ids.clientPositionRotation()) {
                    return false;
                }
                // В обоих пакетах первые 24 байта после VarInt packetId — это (double x, double y, double z).
                int xOffset = buf.readerIndex();
                double x = buf.readDouble();
                double y = buf.readDouble();
                int zOffset = buf.readerIndex();
                double z = buf.readDouble();

                Anchor anchor = anchors.computeIfAbsent(playerId, ignored -> new Anchor());
                if (!anchor.anchored) {
                    anchor.anchorX = x;
                    anchor.anchorZ = z;
                    anchor.anchored = true;
                    return false;
                }
                double dx = x - anchor.anchorX;
                double dz = z - anchor.anchorZ;
                if ((dx * dx + dz * dz) <= EPSILON_SQ) {
                    // Изменение только по Y (прыжок/падение) или поворот головы пропускаются как есть.
                    return false;
                }
                // Перезаписываем X и Z прямо в сыром ByteBuf перед передачей на бэкенд, не трогая Y, yaw, pitch и flags.
                buf.setDouble(xOffset, anchor.anchorX);
                buf.setDouble(zOffset, anchor.anchorZ);

                // Шлём клиенту откат обратно в (anchorX, текущий Y, anchorZ).
                sendRawPullback(ctx, ids, anchor);
                return false;
            } catch (IndexOutOfBoundsException ignored) {
                return false;
            } finally {
                buf.readerIndex(readerIndex);
            }
        }

        private void sendRawPullback(ChannelHandlerContext ctx, ProtocolPacketIds ids, Anchor anchor) {
            int fakeTeleportId = syntheticTeleports.decrementAndGet();
            anchor.syntheticTeleports.add(fakeTeleportId);

            ByteBuf pullback = Unpooled.buffer(64);
            writeVarInt(pullback, ids.serverPositionLook());
            if (ids.hasModernMovementFlags()) {
                writeVarInt(pullback, fakeTeleportId);
                pullback.writeDouble(anchor.anchorX);
                pullback.writeDouble(0.0); // Относительный Y = 0 (не сбиваем прыжок/падение)
                pullback.writeDouble(anchor.anchorZ);
                pullback.writeDouble(0.0); // deltaX = 0
                pullback.writeDouble(0.0); // deltaY = 0 (относительный)
                pullback.writeDouble(0.0); // deltaZ = 0
                pullback.writeFloat(0.0f); // Относительный yaw = 0 (не дёргаем камеру)
                pullback.writeFloat(0.0f); // Относительный pitch = 0
                // Биты RelativeFlag: Y(0x02) | YAW(0x08) | PITCH(0x10) | DELTA_Y(0x40) = 0x5A
                pullback.writeInt(0x02 | 0x08 | 0x10 | 0x40);
            } else {
                pullback.writeDouble(anchor.anchorX);
                pullback.writeDouble(0.0);
                pullback.writeDouble(anchor.anchorZ);
                pullback.writeFloat(0.0f);
                pullback.writeFloat(0.0f);
                // Биты флагов: Y(0x02) | YAW(0x08) | PITCH(0x10)
                pullback.writeByte(0x02 | 0x08 | 0x10);
                writeVarInt(pullback, fakeTeleportId);
            }
            // Пишем напрямую в encoder-цепочку перед compression/frame encoder, минуя наш же write().
            ctx.writeAndFlush(pullback);
        }
    }

    private static final class Anchor {
        volatile double anchorX;
        volatile double anchorZ;
        volatile boolean anchored;
        final Set<Integer> syntheticTeleports = ConcurrentHashMap.newKeySet();

        void updateFromServer(double x, double y, double z, boolean relX, boolean relZ) {
            this.anchorX = relX && anchored ? this.anchorX + x : x;
            this.anchorZ = relZ && anchored ? this.anchorZ + z : z;
            this.anchored = true;
        }
    }

    private static int readVarInt(ByteBuf buf) {
        int value = 0;
        int position = 0;
        while (true) {
            byte current = buf.readByte();
            value |= (current & 0x7F) << position;
            if ((current & 0x80) == 0) {
                return value;
            }
            position += 7;
            if (position >= 32) {
                throw new IllegalArgumentException("VarInt too big");
            }
        }
    }

    private static void writeVarInt(ByteBuf buf, int value) {
        while ((value & ~0x7F) != 0) {
            buf.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        buf.writeByte(value);
    }
}
