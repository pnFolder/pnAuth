package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.nbt.NBTInt;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMapData;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.platform.CaptchaMapView;

import java.util.UUID;
import java.util.function.Function;

/**
 * Кладёт в руку «ненастоящую» заполненную карту и присылает её картинку. Сервер о предмете не знает,
 * поэтому работает и на прокси с лимбо, и на Paper.
 */
public final class PacketEventsCaptchaMap implements CaptchaMapView {
    private static final int MAP_ID = 31_337;
    /** Первая ячейка хотбара в инвентаре игрока. */
    private static final int HOTBAR_SLOT = 36;

    private final Function<UUID, Object> nativePlayer;
    private final boolean proxy;
    private final PnLogger logger;

    /** @param proxy на прокси формат предмета берётся по версии клиента, на Paper — по версии сервера. */
    public PacketEventsCaptchaMap(Function<UUID, Object> nativePlayer, boolean proxy, PnLogger logger) {
        this.nativePlayer = nativePlayer;
        this.proxy = proxy;
        this.logger = logger;
    }

    @Override
    public boolean show(UUID playerId, byte[] pixels) {
        try {
            User user = user(playerId);
            // Формат карты у клиентов старше 1.9 другой.
            if (user == null || user.getClientVersion().isOlderThan(ClientVersion.V_1_9)) {
                return false;
            }
            user.sendPacket(new WrapperPlayServerHeldItemChange(0));
            user.sendPacket(new WrapperPlayServerSetSlot(0, 0, HOTBAR_SLOT, map(version(user))));
            user.sendPacket(new WrapperPlayServerMapData(MAP_ID, (byte) 0, false, true, null, 128, 128, 0, 0, pixels));
            return true;
        } catch (RuntimeException | LinkageError error) {
            logger.warning("Карту капчи показать не удалось, будет капча в чате: " + error);
            return false;
        }
    }

    @Override
    public void hide(UUID playerId) {
        try {
            User user = user(playerId);
            if (user != null) {
                user.sendPacket(new WrapperPlayServerSetSlot(0, 0, HOTBAR_SLOT, ItemStack.EMPTY));
            }
        } catch (RuntimeException | LinkageError error) {
            logger.debug("Не удалось убрать карту капчи: " + error);
        }
    }

    private static ItemStack map(ClientVersion version) {
        ItemStack.Builder builder = ItemStack.builder().type(ItemTypes.FILLED_MAP).amount(1).version(version);
        if (version.isNewerThanOrEquals(ClientVersion.V_1_20_5)) {
            ItemStack map = builder.build();
            map.setComponent(ComponentTypes.MAP_ID, MAP_ID);
            return map;
        }
        if (version.isNewerThanOrEquals(ClientVersion.V_1_13)) {
            return builder.nbt("map", new NBTInt(MAP_ID)).build();
        }
        return builder.legacyData(MAP_ID).build();
    }

    private ClientVersion version(User user) {
        return proxy ? user.getClientVersion()
            : PacketEvents.getAPI().getServerManager().getVersion().toClientVersion();
    }

    private User user(UUID playerId) {
        Object player = nativePlayer.apply(playerId);
        if (player == null) {
            return null;
        }
        User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        // Вне игрового состояния пакеты инвентаря отключили бы клиента.
        return user != null && user.getEncoderState() == ConnectionState.PLAY ? user : null;
    }
}
