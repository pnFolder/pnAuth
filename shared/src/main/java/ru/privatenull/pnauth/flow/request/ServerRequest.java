package ru.privatenull.pnauth.flow.request;

import java.util.UUID;

/** Игрок переходит на сервер {@code serverName}. {@link #redirect} возвращает {@code false}, если платформа не знает такого сервера. */
public interface ServerRequest {
    UUID getUniqueId();

    String getServerName();

    boolean redirect(String serverName);

    void deny(String message);
}
