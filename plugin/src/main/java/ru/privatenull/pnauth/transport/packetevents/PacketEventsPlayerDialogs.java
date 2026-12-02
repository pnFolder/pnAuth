package ru.privatenull.pnauth.transport.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.nbt.NBT;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import com.github.retrooper.packetevents.protocol.nbt.NBTList;
import com.github.retrooper.packetevents.protocol.nbt.NBTNumber;
import com.github.retrooper.packetevents.protocol.nbt.NBTString;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCustomClickAction;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerClearDialog;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerShowDialog;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.dialog.CustomActionTransport;
import ru.privatenull.pnauth.dialog.DialogHandle;
import ru.privatenull.pnauth.dialog.DialogSubscription;
import ru.privatenull.pnauth.dialog.PlayerDialog;
import ru.privatenull.pnauth.dialog.PlayerDialogs;
import ru.privatenull.pnauth.dialog.model.DialogAction;
import ru.privatenull.pnauth.dialog.model.DialogButton;
import ru.privatenull.pnauth.dialog.model.DialogLayout;
import ru.privatenull.pnauth.dialog.model.DialogResponse;
import ru.privatenull.pnauth.dialog.model.DialogType;
import ru.privatenull.pnauth.platform.PlayerResourceKey;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/** Complete native dialog transport shared by BungeeCord, Velocity and Paper/Folia. */
public class PacketEventsPlayerDialogs implements PlayerDialogs, CustomActionTransport, AutoCloseable {
    private final Function<UUID, Object> nativePlayer;
    private final PnLogger logger;
    private final PacketEventsAPI<?> packets = PacketEvents.getAPI();
    private final ConcurrentMap<PlayerResourceKey, Handle> handles = new ConcurrentHashMap<>();
    private final ConcurrentMap<PlayerResourceKey, Handle> actions = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, BiConsumer<UUID, Map<String, Object>>> customActions = new ConcurrentHashMap<>();
    private final PacketListenerCommon listener;

    public PacketEventsPlayerDialogs(Function<UUID, Object> nativePlayer, PnLogger logger) {
        this.nativePlayer = nativePlayer;
        this.logger = logger;
        if (!packets.isLoaded() || packets.isTerminated()) {
            throw new IllegalStateException("PacketEvents must be loaded before creating dialog transport");
        }
        this.listener = packets.getEventManager().registerListener(new ResponseListener());
    }

    @Override
    public boolean supported(OnlinePlayer player) {
        Object nativeValue = nativePlayer.apply(player.getUniqueId());
        if (nativeValue == null) {
            return false;
        }
        return attached(nativeValue);
    }

    @Override
    public DialogHandle show(OnlinePlayer player, PlayerDialog dialog) {
        if (!supported(player)) {
            throw new UnsupportedOperationException("PacketEvents connection is not attached to the player yet");
        }
        PlayerResourceKey key = new PlayerResourceKey(player.getUniqueId(), dialog.id());
        return handles.compute(key, (ignored, current) -> {
            if (current == null || !current.active()) {
                return new Handle(key, dialog);
            }
            current.replace(dialog);
            return current;
        });
    }

    @Override
    public Optional<DialogHandle> find(UUID playerId, String dialogId) {
        return Optional.ofNullable(handles.get(new PlayerResourceKey(playerId, dialogId)));
    }

    @Override
    public boolean close(UUID playerId, String dialogId) {
        Handle handle = handles.get(new PlayerResourceKey(playerId, dialogId));
        if (handle == null) {
            return false;
        }
        handle.close();
        return true;
    }

    @Override
    public void closeAll(UUID playerId) {
        handles.entrySet().stream()
            .filter(entry -> entry.getKey().playerId().equals(playerId))
            .map(Map.Entry::getValue)
            .toList()
            .forEach(Handle::close);
    }

    @Override
    public void close() {
        handles.values().forEach(Handle::close);
        handles.clear();
        actions.clear();
        customActions.clear();
        if (!packets.isTerminated()) {
            packets.getEventManager().unregisterListener(listener);
        }
    }

    @Override
    public AutoCloseable onAction(String actionId, BiConsumer<UUID, Map<String, Object>> handler) {
        if (!actionId.startsWith("pnauth:")) {
            throw new IllegalArgumentException("pnAuth custom action IDs must use the pnauth namespace");
        }
        if (customActions.putIfAbsent(actionId, handler) != null) {
            throw new IllegalStateException("Custom action is already registered: " + actionId);
        }
        return () -> customActions.remove(actionId, handler);
    }

    private final class Handle implements DialogHandle {
        private final PlayerResourceKey key;
        private final CompletableFuture<DialogResponse> firstResponse = new CompletableFuture<>();
        private final CopyOnWriteArrayList<Consumer<DialogResponse>> listeners = new CopyOnWriteArrayList<>();

        private volatile PlayerDialog currentDialog;
        private volatile boolean isActive = true;

        private Handle(PlayerResourceKey key, PlayerDialog dialog) {
            this.key = key;
            this.currentDialog = dialog;
            replace(dialog);
        }

        @Override
        public UUID playerId() {
            return key.playerId();
        }

        @Override
        public String dialogId() {
            return key.resourceId();
        }

        @Override
        public boolean active() {
            return isActive;
        }

        @Override
        public CompletionStage<DialogResponse> response() {
            return firstResponse;
        }

        @Override
        public DialogSubscription onResponse(Consumer<DialogResponse> consumer) {
            listeners.add(consumer);
            return () -> listeners.remove(consumer);
        }

        @Override
        public synchronized void replace(PlayerDialog replacement) {
            if (!isActive) {
                throw new IllegalStateException("Dialog handle is closed");
            }
            unregisterActions();
            currentDialog = replacement;
            registerActions(replacement);
            Object player = nativePlayer.apply(key.playerId());
            if (player != null) {
                // Do not override PacketEvents' negotiated protocol. The Java implementation
                // sends this wrapper unchanged; forcing 1.21.4 makes modern clients reject it.
                sendSafely(player, new WrapperPlayServerShowDialog(PacketEventsDialogMapper.map(replacement)));
            }
        }

        @Override
        public synchronized void close() {
            if (!isActive) {
                return;
            }
            isActive = false;
            handles.remove(key, this);
            unregisterActions();
            Object player = nativePlayer.apply(key.playerId());
            if (player != null) {
                // Disconnect releases PacketEvents' user/channel first on some Bungee builds.
                // sendSafely absorbs that expected race instead of failing the disconnect event.
                sendSafely(player, new WrapperPlayServerClearDialog());
            }
            publish(new DialogResponse("", Map.of(), true));
        }

        private void accept(String action, Map<String, Object> values) {
            if (!isActive) {
                return;
            }
            if (currentDialog.layout().afterAction() == DialogLayout.AfterAction.CLOSE) {
                isActive = false;
                handles.remove(key, this);
                unregisterActions();
            }
            publish(new DialogResponse(action, values, false));
        }

        private void publish(DialogResponse response) {
            firstResponse.complete(response);
            for (Consumer<DialogResponse> consumer : listeners) {
                consumer.accept(response);
            }
        }

        private void registerActions(PlayerDialog value) {
            for (DialogButton button : buttons(value.type())) {
                DialogAction action = button.action();
                if (action instanceof DialogAction.DynamicCustom custom) {
                    actions.put(new PlayerResourceKey(key.playerId(), custom.id()), this);
                } else if (action instanceof DialogAction.Static fixed) {
                    if ("custom".equals(fixed.type().replace("minecraft:", ""))) {
                        actions.put(new PlayerResourceKey(key.playerId(), String.valueOf(fixed.payload().get("id"))), this);
                    }
                }
            }
        }

        private void unregisterActions() {
            actions.entrySet().removeIf(entry -> entry.getValue() == this);
        }
    }

    private void sendSafely(Object player, PacketWrapper<?> packet) {
        if (!attached(player)) {
            return;
        }
        try {
            packets.getPlayerManager().sendPacket(player, packet);
        } catch (RuntimeException ignored) {
            // Disconnect may release the PacketEvents channel between the check and send.
        }
    }

    private boolean attached(Object player) {
        if (packets.isTerminated()) {
            return false;
        }
        try {
            return packets.getPlayerManager().getUser(player) != null;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private final class ResponseListener extends PacketListenerAbstract {
        @Override
        public void onPacketReceive(PacketReceiveEvent event) {
            if (event.getPacketType() != PacketType.Play.Client.CUSTOM_CLICK_ACTION) {
                return;
            }
            String actionId;
            Map<String, Object> payload;
            try {
                WrapperPlayClientCustomClickAction packet = new WrapperPlayClientCustomClickAction(event);
                actionId = packet.getId().toString();
                if (!actionId.startsWith("pnauth:")) {
                    return;
                }
                payload = values(packet.getPayload());
            } catch (RuntimeException ignored) {
                // Only malformed client-controlled packet decoding is intentionally ignored.
                return;
            }
            try {
                UUID playerId = platformPlayerId(event.getPlayer());
                if (playerId == null) {
                    playerId = event.getUser().getUUID();
                }
                Handle handle = playerId == null ? null : actions.get(new PlayerResourceKey(playerId, actionId));
                if (handle == null) {
                    handle = actionForConnection(actionId, event);
                }
                if (handle == null) {
                    BiConsumer<UUID, Map<String, Object>> custom = customActions.get(actionId);
                    if (custom != null && playerId != null) {
                        event.setCancelled(true);
                        custom.accept(playerId, payload);
                        return;
                    }
                    logger.debug("[dialogs] Rejected an unmatched pnAuth action " + actionId);
                    return;
                }
                event.setCancelled(true);
                handle.accept(actionId, payload);
            } catch (RuntimeException ignored) {
                // DialogForm converts application callback failures into its configured error response.
            }
        }
    }

    private Handle actionForConnection(String actionId, PacketReceiveEvent event) {
        for (Map.Entry<PlayerResourceKey, Handle> entry : actions.entrySet()) {
            PlayerResourceKey key = entry.getKey();
            Handle handle = entry.getValue();
            if (!key.resourceId().equals(actionId)) {
                continue;
            }
            Object expectedPlayer = nativePlayer.apply(key.playerId());
            if (expectedPlayer == null) {
                continue;
            }
            if (expectedPlayer.equals(event.getPlayer())) {
                return handle;
            }
            try {
                if (Objects.equals(packets.getPlayerManager().getUser(expectedPlayer), event.getUser())) {
                    return handle;
                }
            } catch (RuntimeException ignored) {
                // The player may be between Bungee login states; UUID/direct identity checks remain available.
            }
        }
        return null;
    }

    private static UUID platformPlayerId(Object player) {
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

    private static Map<String, Object> values(NBT payload) {
        if (!(payload instanceof NBTCompound compound)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        compound.getTags().forEach((key, value) -> result.put(key, value(value)));
        return Map.copyOf(result);
    }

    private static Object value(NBT value) {
        if (value instanceof NBTString s) {
            return s.getValue();
        }
        if (value instanceof NBTNumber n) {
            return n.getAsNumber();
        }
        if (value instanceof NBTCompound c) {
            return values(c);
        }
        if (value instanceof NBTList<?> list) {
            List<Object> mapped = new ArrayList<>(list.getTags().size());
            for (Object element : list.getTags()) {
                mapped.add(value((NBT) element));
            }
            return List.copyOf(mapped);
        }
        return value.toString();
    }

    private static List<DialogButton> buttons(DialogType type) {
        if (type instanceof DialogType.Notice notice) {
            return List.of(notice.action());
        }
        if (type instanceof DialogType.Confirmation confirmation) {
            return List.of(confirmation.yes(), confirmation.no());
        }
        if (type instanceof DialogType.MultiAction multiAction) {
            List<DialogButton> result = new ArrayList<>(multiAction.actions());
            if (multiAction.exitAction() != null) {
                result.add(multiAction.exitAction());
            }
            return result;
        }
        if (type instanceof DialogType.ServerLinks serverLinks) {
            return serverLinks.exitAction() != null ? List.of(serverLinks.exitAction()) : List.of();
        }
        if (type instanceof DialogType.DialogList dialogList) {
            return dialogList.exitAction() != null ? List.of(dialogList.exitAction()) : List.of();
        }
        return List.of();
    }
}
