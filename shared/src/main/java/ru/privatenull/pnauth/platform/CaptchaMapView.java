package ru.privatenull.pnauth.platform;

import java.util.UUID;

/** Показ картинки капчи на карте в руке игрока. */
public interface CaptchaMapView extends AutoCloseable {
    /** Возвращает false, если этому клиенту сейчас карту показать нельзя. */
    boolean show(UUID playerId, byte[] pixels);

    void hide(UUID playerId);

    /** Снять слушатели при выключении. */
    @Override
    default void close() {
    }
}
