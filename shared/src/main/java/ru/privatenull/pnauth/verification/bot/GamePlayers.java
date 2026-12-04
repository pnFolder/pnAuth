package ru.privatenull.pnauth.verification.bot;

import java.util.UUID;

/** Что боту нужно от игрового сервера: узнать, в игре ли игрок, написать ему и отключить его. */
public interface GamePlayers {
    boolean online(UUID playerId);

    /** Отправляет сообщение в формате сообщений pnAuth; {@code false}, если игрока нет. */
    boolean send(UUID playerId, String message);

    /** Отключает игрока с этим текстом; {@code false}, если игрока нет. */
    boolean kick(UUID playerId, String message);
}
