package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Прячет предметы в инвентаре игрока, пока он не вошёл: клиенту уходят пустые слоты.
 * Реальные вещи у игрока остаются, после входа их нужно переслать ({@code updateInventory}).
 * Карта капчи (FILLED_MAP) не прячется.
 */
public final class PacketEventsInventoryHider implements AutoCloseable {
    private final AuthApi auth;
    private final PnLogger logger;
    private final PacketEventsAPI<?> packets;
    private final PacketListenerCommon listener;

    public PacketEventsInventoryHider(AuthApi auth, PnLogger logger) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.packets = PacketEvents.getAPI();
        if (this.packets == null || !this.packets.isLoaded()) {
            throw new IllegalStateException("PacketEvents must be initialized before PacketEventsInventoryHider");
        }
        this.listener = this.packets.getEventManager().registerListener(new Listener());
    }

    @Override
    public void close() {
        packets.getEventManager().unregisterListener(listener);
    }

    private boolean hiding(UUID playerId) {
        return playerId != null && auth.status(playerId) != AuthStatus.AUTHENTICATED;
    }

    private static boolean keep(ItemStack item) {
        return item == null || item.isEmpty() || item.getType() == ItemTypes.FILLED_MAP;
    }

    private final class Listener extends PacketListenerAbstract {
        @Override
        public void onPacketSend(PacketSendEvent event) {
            PacketTypeCommon type = event.getPacketType();
            if (type != PacketType.Play.Server.WINDOW_ITEMS && type != PacketType.Play.Server.SET_SLOT) {
                return;
            }
            if (event.getUser() == null || !hiding(event.getUser().getUUID())) {
                return;
            }
            try {
                if (type == PacketType.Play.Server.WINDOW_ITEMS) {
                    WrapperPlayServerWindowItems wrapper = new WrapperPlayServerWindowItems(event);
                    if (wrapper.getWindowId() != 0) {
                        return;
                    }
                    List<ItemStack> items = new ArrayList<>(wrapper.getItems());
                    items.replaceAll(item -> keep(item) ? item : ItemStack.EMPTY);
                    wrapper.setItems(items);
                    wrapper.getCarriedItem().ifPresent(item -> wrapper.setCarriedItem(ItemStack.EMPTY));
                } else {
                    WrapperPlayServerSetSlot wrapper = new WrapperPlayServerSetSlot(event);
                    if (wrapper.getWindowId() == 0 && !keep(wrapper.getItem())) {
                        wrapper.setItem(ItemStack.EMPTY);
                    }
                }
                event.markForReEncode(true);
            } catch (RuntimeException | LinkageError error) {
                logger.debug("[inventory] Не удалось спрятать предметы: " + error);
            }
        }
    }
}
