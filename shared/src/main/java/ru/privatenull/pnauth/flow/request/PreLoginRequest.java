package ru.privatenull.pnauth.flow.request;

/**
 * Игрок, который сейчас входит на прокси. Платформа передаёт реализацию, а решение принимает общая логика.
 * Платформенная обёртка отвечает только за применение: отключить игрока с текстом или выставить режим.
 */
public interface PreLoginRequest {
    String getUsername();

    String getIp();

    int getOnlineFromIp();

    /** Отказать во входе с текстом, уже подготовленным для показа. */
    void deny(String message);

    /** Выбрать режим аутентификации: {@code true} для online, {@code false} для offline. */
    void setOnlineMode(boolean onlineMode);
}
