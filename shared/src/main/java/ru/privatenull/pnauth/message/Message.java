package ru.privatenull.pnauth.message;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Один текст из {@link Messages}. Берётся прямо из поля: {@code Messages.ADMIN.BACKUP.DISABLED.text()}.
 * Всегда отдаёт то, что действует сейчас, с правками администратора и после {@code /auth reload}.
 */
public final class Message {
    private final String key;

    Message(String key) {
        this.key = key;
    }

    /** Готовый текст сообщения. */
    public String text() {
        return Messages.current().text(key);
    }

    /** Готовый текст с подставленными {@code {именами}}. */
    public String text(Map<String, String> values) {
        return Messages.current().text(key, values);
    }

    /** Сообщение из нескольких строк. */
    public List<String> lines() {
        return Messages.current().lines(key);
    }

    /** Выполняет действия из текста (звук, титул, команда); сам текст отправляет вызывающий. */
    public void play(UUID playerId, Map<String, String> values) {
        Messages.current().play(playerId, key, values);
    }

    /** Карточка с фигурой в том виде, который выбрал игрок. */
    public String card(UUID playerId, GhastCard.Mood mood, Map<String, String> values) {
        return Messages.current().card(key, playerId, mood, values);
    }

    /** Карточка привязки мессенджера. */
    public String linkCard(UUID playerId, GhastCard.Mood mood, Map<String, String> values, boolean figure) {
        return Messages.current().linkCard(key, playerId, mood, values, figure);
    }

    String key() {
        return key;
    }
}
