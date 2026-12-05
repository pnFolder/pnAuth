package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.config.Config;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Один текст из классов файлов texts/: {@code Config.TEXTS.ADMIN.ADMIN.BACKUP.DISABLED.text()}.
 * Всегда отдаёт то, что действует сейчас, с правками администратора и после {@code /auth reload}.
 */
public final class Message {
    private volatile Object value;
    private volatile String key;

    private Message(Object value) {
        this.value = value;
    }

    /** Значение поля в классе файла: строка, список строк или число (скорость экрана). */
    public static Message of(Object value) {
        return new Message(value);
    }

    /** Ставит текст из {@code texts/*.yml}. */
    public void set(Object fromFile) {
        this.value = fromFile;
    }

    /** То, что действует сейчас: встроенный текст или правка администратора. */
    public Object value() {
        return value;
    }

    /** Ключ даёт {@code Texts} по именам полей. */
    public void bind(String path) {
        this.key = path;
    }

    /** Готовый текст сообщения. */
    public String text() {
        return Messages.current().text(key());
    }

    /** Готовый текст с подставленными {@code {именами}}. */
    public String text(Map<String, String> values) {
        return Messages.current().text(key(), values);
    }

    /** Сообщение из нескольких строк. */
    public List<String> lines() {
        return Messages.current().lines(key());
    }

    /** Выполняет действия из текста (звук, титул, команда); сам текст отправляет вызывающий. */
    public void play(UUID playerId, Map<String, String> values) {
        Messages.current().play(playerId, key(), values);
    }

    /** Карточка с фигурой в том виде, который выбрал игрок. */
    public String card(UUID playerId, GhastCard.Mood mood, Map<String, String> values) {
        return Messages.current().card(key(), playerId, mood, values);
    }

    /** Карточка привязки мессенджера. */
    public String linkCard(UUID playerId, GhastCard.Mood mood, Map<String, String> values, boolean figure) {
        return Messages.current().linkCard(key(), playerId, mood, values, figure);
    }

    /** Ключ в texts/, например {@code admin.backup.disabled}. */
    public String key() {
        if (key == null) {
            throw new IllegalStateException("Текст берётся из полей Texts, а не создаётся отдельно");
        }
        return key;
    }
}
