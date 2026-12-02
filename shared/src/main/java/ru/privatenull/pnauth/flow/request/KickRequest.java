package ru.privatenull.pnauth.flow.request;

import java.util.UUID;

/** Игрока выбросило с сервера {@code serverName}. */
public interface KickRequest {
    UUID getUniqueId();

    String getServerName();

    String getVirtualHost();

    boolean redirect(String serverName);

    /** Отключает игрока. Если на платформе уже есть своя причина кика, используется она, иначе {@code fallbackMessage}. */
    void disconnect(String fallbackMessage);
}
