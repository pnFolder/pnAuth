package ru.privatenull.pnauth.flow.request;

import java.util.UUID;

/** Игрок выбирает стартовый сервер при входе. {@link #useServer} получает имя или {@code null}, если сервера нет. */
public interface InitialServerRequest {
    UUID getUniqueId();

    String getUsername();

    String getIp();

    String getVirtualHost();

    void useServer(String serverName);

    void disconnect(String message);
}
