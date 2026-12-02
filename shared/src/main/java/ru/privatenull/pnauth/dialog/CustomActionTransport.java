package ru.privatenull.pnauth.dialog;

import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Routes modern client custom click actions without exposing internal commands to the player. */
public interface CustomActionTransport {
    AutoCloseable onAction(String actionId, BiConsumer<UUID, Map<String, Object>> handler);
}
