package ru.privatenull.pnauth.flow.request;

import java.util.UUID;

/** Игрок пишет в чат или вводит команду (в таком случае {@link #isCommand()} равен {@code true}). */
public interface ChatRequest {
    UUID getUniqueId();

    String getMessage();

    boolean isCommand();

    void deny(String message);
}
