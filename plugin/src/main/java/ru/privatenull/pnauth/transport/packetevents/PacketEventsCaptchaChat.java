package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientChatMessage;

import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** Забирает сообщение чата, если оно оказалось ответом на капчу; дальше пакет не идёт. */
public final class PacketEventsCaptchaChat implements AutoCloseable {
    private final PacketListenerCommon listener;

    public PacketEventsCaptchaChat(BiPredicate<UUID, String> answer) {
        this(answer, id -> false);
    }

    /** @param muted кому чат запрещён: сообщение не уходит дальше (команды старых клиентов не трогаются) */
    public PacketEventsCaptchaChat(BiPredicate<UUID, String> answer, Predicate<UUID> muted) {
        this.listener = PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract() {
            @Override
            public void onPacketReceive(PacketReceiveEvent event) {
                if (event.getPacketType() != PacketType.Play.Client.CHAT_MESSAGE) {
                    return;
                }
                UUID playerId = event.getUser().getUUID();
                if (playerId == null) {
                    return;
                }
                String message = new WrapperPlayClientChatMessage(event).getMessage();
                if (answer.test(playerId, message) || !message.startsWith("/") && muted.test(playerId)) {
                    event.setCancelled(true);
                }
            }
        });
    }

    @Override
    public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(listener);
    }
}
