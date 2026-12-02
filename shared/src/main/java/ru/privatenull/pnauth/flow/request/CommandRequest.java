package ru.privatenull.pnauth.flow.request;

import java.util.UUID;

/** Игрок вводит команду. */
public interface CommandRequest {
    UUID getUniqueId();

    String getCommandLine();

    void deny(String message);
}
