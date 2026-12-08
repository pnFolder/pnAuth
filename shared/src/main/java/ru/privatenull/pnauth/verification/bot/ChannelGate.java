package ru.privatenull.pnauth.verification.bot;

import java.util.concurrent.CompletableFuture;

/** Бот, который умеет проверить подписку на канал (пока только Telegram). */
public interface ChannelGate {
    /** Подписан ли чат на канал. Ошибка проверки — исключение: решает вызывающий. */
    CompletableFuture<Boolean> subscribed(String chat, String channel);
}
