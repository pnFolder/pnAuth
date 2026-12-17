package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.nbt.NBTInt;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMapData;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCursorItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.platform.CaptchaMapView;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Кладёт в руку «ненастоящую» заполненную карту и присылает её картинку. Сервер о предмете не знает,
 * поэтому работает и на прокси с лимбо, и на Paper.
 * <p>
 * Раз карта есть только у клиента, сервер не может запретить её выбросить. Поэтому слушаем пакеты игрока:
 * выброс (Q, Ctrl+Q), клики и закрытие инвентаря, обмен с левой рукой (F), смену слота — и сразу
 * возвращаем карту в руку. Повторяем чуть позже: сервер (Paper или лимбо) может прислать свой инвентарь
 * после нас и снова затереть ячейку.
 */
public final class PacketEventsCaptchaMap implements CaptchaMapView {
    private static final int MAP_ID = 31_337;
    /** Первая ячейка хотбара в инвентаре игрока. */
    private static final int HOTBAR_SLOT = 36;
    /** Левая рука в инвентаре игрока. */
    private static final int OFFHAND_SLOT = 45;
    /** Когда ещё раз вернуть карту, мс: после ответа сервера на действие игрока. */
    private static final long[] RETRY_MS = {100, 300};
    /** Пакет карты не касается. */
    private static final int NOT_OURS = Integer.MIN_VALUE;
    /** Копии карты в другой ячейке нет. */
    private static final int NO_GHOST = -1;

    private final Function<UUID, Object> nativePlayer;
    private final boolean proxy;
    private final PnLogger logger;
    /** Кому сейчас показана карта и с какой картинкой. */
    private final Map<UUID, byte[]> shown = new ConcurrentHashMap<>();
    private volatile PacketListenerCommon listener;
    private volatile ScheduledExecutorService retries;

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
            listen();
            user.sendPacket(new WrapperPlayServerHeldItemChange(0));
            user.sendPacket(new WrapperPlayServerSetSlot(0, 0, HOTBAR_SLOT, map(version(user))));
            user.sendPacket(new WrapperPlayServerMapData(MAP_ID, (byte) 0, false, true, null, 128, 128, 0, 0, pixels));
            shown.put(playerId, pixels);
            return true;
        } catch (RuntimeException | LinkageError error) {
            logger.warning("Карту капчи показать не удалось, будет капча в чате: " + error);
            return false;
        }
    }

    @Override
    public void hide(UUID playerId) {
        shown.remove(playerId);
        try {
            User user = user(playerId);
            if (user != null) {
                user.sendPacket(new WrapperPlayServerSetSlot(0, 0, HOTBAR_SLOT, ItemStack.EMPTY));
            }
        } catch (RuntimeException | LinkageError error) {
            logger.debug("Не удалось убрать карту капчи: " + error);
        }
    }

    @Override
    public void close() {
        shown.clear();
        PacketListenerCommon current = listener;
        listener = null;
        if (current != null) {
            try {
                PacketEvents.getAPI().getEventManager().unregisterListener(current);
            } catch (RuntimeException | LinkageError ignored) {
                // PacketEvents уже выключен.
            }
        }
        ScheduledExecutorService executor = retries;
        retries = null;
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    /** Слушатель ставится при первом показе: к этому времени PacketEvents точно загружен. */
    private synchronized void listen() {
        if (listener != null) {
            return;
        }
        retries = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "pnAuth-captcha-map");
            thread.setDaemon(true);
            return thread;
        });
        listener = PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract() {
            @Override
            public void onPacketReceive(PacketReceiveEvent event) {
                User user = event.getUser();
                UUID playerId = user == null ? null : user.getUUID();
                if (playerId == null || !shown.containsKey(playerId)) {
                    return;
                }
                try {
                    int ghost = ghostSlot(event);
                    if (ghost != NOT_OURS) {
                        restore(user, playerId, ghost);
                    }
                } catch (RuntimeException | LinkageError error) {
                    logger.debug("Не удалось вернуть карту капчи: " + error);
                }
            }
        });
    }

    /**
     * Трогает ли пакет карту. Возвращает ячейку, куда клиент мог переложить копию карты
     * ({@link #NO_GHOST}, если некуда), или {@link #NOT_OURS}, если пакет карты не касается.
     */
    private static int ghostSlot(PacketReceiveEvent event) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Client.PLAYER_DIGGING) {
            DiggingAction action = new WrapperPlayClientPlayerDigging(event).getAction();
            if (action == DiggingAction.DROP_ITEM || action == DiggingAction.DROP_ITEM_STACK) {
                return NO_GHOST;
            }
            return action == DiggingAction.SWAP_ITEM_WITH_OFFHAND ? OFFHAND_SLOT : NOT_OURS;
        }
        if (type == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow click = new WrapperPlayClientClickWindow(event);
            int slot = click.getSlot();
            return click.getWindowId() == 0 && slot >= 0 && slot <= OFFHAND_SLOT && slot != HOTBAR_SLOT ? slot : NO_GHOST;
        }
        if (type == PacketType.Play.Client.CLOSE_WINDOW || type == PacketType.Play.Client.CREATIVE_INVENTORY_ACTION) {
            return NO_GHOST;
        }
        if (type == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            // Карта должна оставаться в руке, иначе картинку не видно.
            return new WrapperPlayClientHeldItemChange(event).getSlot() == 0 ? NOT_OURS : NO_GHOST;
        }
        return NOT_OURS;
    }

    /** Возвращает карту в руку сейчас и ещё раз чуть позже. */
    private void restore(User user, UUID playerId, int ghost) {
        resend(user, playerId, ghost);
        ScheduledExecutorService executor = retries;
        if (executor == null) {
            return;
        }
        for (long delay : RETRY_MS) {
            executor.schedule(() -> {
                User current = user(playerId);
                if (current != null) {
                    resend(current, playerId, NO_GHOST);
                }
            }, delay, TimeUnit.MILLISECONDS);
        }
    }

    private void resend(User user, UUID playerId, int ghost) {
        byte[] pixels = shown.get(playerId);
        if (pixels == null) {
            return;
        }
        try {
            // Карта могла остаться на курсоре.
            if (user.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_2)) {
                user.sendPacket(new WrapperPlayServerSetCursorItem(ItemStack.EMPTY));
            } else {
                user.sendPacket(new WrapperPlayServerSetSlot(-1, 0, -1, ItemStack.EMPTY));
            }
            // На прокси у игрока в лимбо своих вещей нет, копию карты в другой ячейке можно смело стереть.
            // На Paper там могут лежать настоящие вещи: ячейки поправит сам сервер.
            if (proxy && ghost != NO_GHOST) {
                user.sendPacket(new WrapperPlayServerSetSlot(0, 0, ghost, ItemStack.EMPTY));
            }
            user.sendPacket(new WrapperPlayServerHeldItemChange(0));
            user.sendPacket(new WrapperPlayServerSetSlot(0, 0, HOTBAR_SLOT, map(version(user))));
            user.sendPacket(new WrapperPlayServerMapData(MAP_ID, (byte) 0, false, true, null, 128, 128, 0, 0, pixels));
        } catch (RuntimeException | LinkageError error) {
            logger.debug("Не удалось вернуть карту капчи: " + error);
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
