package ru.privatenull.pnauth.event;

/**
 * Боту прислали сообщение или нажали кнопку. Отменённое событие pnAuth не обрабатывает: так аддон
 * добавляет боту свои команды и кнопки. Вызывается в потоке бота; токены сюда не попадают.
 */
public class BotInputEvent extends AuthEvent {
    public enum Kind {
        MESSAGE, BUTTON
    }

    private final String providerId;
    private final Kind kind;
    private final String chat;
    private final String content;
    private volatile boolean cancelled;

    public BotInputEvent(String providerId, Kind kind, String chat, String content) {
        this.providerId = providerId;
        this.kind = kind;
        this.chat = chat;
        this.content = content;
    }

    /** {@code telegram}, {@code vk} или {@code discord}. */
    public String providerId() {
        return providerId;
    }

    public Kind kind() {
        return kind;
    }

    /** ID чата или пользователя в мессенджере. */
    public String chat() {
        return chat;
    }

    /** Текст сообщения или данные кнопки. */
    public String content() {
        return content;
    }

    public boolean cancelled() {
        return cancelled;
    }

    public void cancel() {
        cancelled = true;
    }
}
